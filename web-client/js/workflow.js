// Page Workflow — Frise 4 étapes, simulation ciblée et journal d'exécution (/api/orchestrator/workflow/log)

let wfPollInterval = null;
let wfPollStopTimer = null;

function initWorkflowSpace() {
  const btnRefresh = document.getElementById("btn-refresh-workflow");
  if (btnRefresh && !btnRefresh.dataset.bound) {
    btnRefresh.dataset.bound = "1";
    btnRefresh.addEventListener("click", loadWorkflowLogs);
  }

  const btnSim = document.getElementById("btn-wf-simulate");
  if (btnSim && !btnSim.dataset.bound) {
    btnSim.dataset.bound = "1";
    btnSim.addEventListener("click", triggerWorkflowSimulation);
  }

  loadWorkflowLogs();
}

async function triggerWorkflowSimulation() {
  const select = document.getElementById("wf-patient-select");
  const statusEl = document.getElementById("wf-simulate-status");
  const btnSim = document.getElementById("btn-wf-simulate");
  const patientId = select ? select.value : "1";

  btnSim.disabled = true;
  statusEl.textContent = `Envoi de 3 constantes critiques via gRPC pour le patient #${patientId}...`;
  try {
    const res = await restRequest(`/api/orchestrator/simulate/${patientId}`, { method: "POST" });
    statusEl.textContent = `Crise déclenchée (${res.alertesDetectees} alerte(s) détectée(s)) — suivi automatique pendant 30 s.`;

    if (wfPollInterval) clearInterval(wfPollInterval);
    if (wfPollStopTimer) clearTimeout(wfPollStopTimer);

    setTimeout(() => {
      loadWorkflowLogs();
      if (typeof pollLiveInterventions === "function") pollLiveInterventions();
    }, 600);

    wfPollInterval = setInterval(() => {
      loadWorkflowLogs();
      if (typeof pollLiveInterventions === "function") pollLiveInterventions();
    }, 3000);

    wfPollStopTimer = setTimeout(() => {
      if (wfPollInterval) clearInterval(wfPollInterval);
      wfPollInterval = null;
      statusEl.textContent = "Suivi automatique terminé (30 s).";
    }, 30000);
  } catch (err) {
    statusEl.textContent = `Erreur lors de la simulation : ${err.message}`;
  } finally {
    btnSim.disabled = false;
  }
}

function renderWorkflowTimeline(logs) {
  const titleEl = document.getElementById("wf-timeline-title");
  const container = document.getElementById("wf-timeline");
  if (!container) return;

  if (!Array.isArray(logs) || logs.length === 0) {
    if (titleEl) titleEl.textContent = "Frise de la dernière exécution";
    return;
  }

  // Les logs sont triés du plus récent au plus ancien : le premier donne la dernière intervention
  const latestId = logs[0].interventionId;
  const patientId = logs[0].patientId;
  const runLogs = logs.filter((l) => l.interventionId === latestId);

  if (titleEl) {
    titleEl.textContent = `Frise de la dernière exécution — Intervention #${latestId} (Patient #${patientId})`;
  }

  const soapEntries = runLogs.filter((l) => (l.etape || "").startsWith("1"));
  const restEntry = runLogs.find((l) => (l.etape || "").startsWith("2."));
  const gqlEntry = runLogs.find((l) => (l.etape || "").startsWith("3."));

  const soapOk = soapEntries.length > 0 && soapEntries.every((e) => e.statut === "OK");
  const soapErr = soapEntries.some((e) => e.statut && e.statut !== "OK");
  const soapDuration = soapEntries.reduce((acc, e) => acc + (Number(e.dureeMs) || 0), 0);

  const steps = [
    {
      protoClass: "proto-grpc",
      proto: "gRPC",
      title: "1. Alerte",
      state: "ok",
      text: "OK · Reçue via SuivreAlertes"
    },
    {
      protoClass: "proto-soap",
      proto: "SOAP",
      title: "2. Dossier et droits",
      state: soapEntries.length === 0 ? "wait" : soapErr ? "err" : soapOk ? "ok" : "wait",
      text: soapEntries.length === 0
        ? "En attente"
        : `${soapErr ? "ERREUR" : "OK"} · ${soapDuration} ms`
    },
    {
      protoClass: "proto-rest",
      proto: "REST",
      title: "3. RDV d'urgence",
      state: !restEntry ? "wait" : restEntry.statut === "OK" ? "ok" : "err",
      text: !restEntry ? "En attente" : `${restEntry.statut} · ${restEntry.dureeMs} ms`
    },
    {
      protoClass: "proto-graphql",
      proto: "GraphQL",
      title: "4. Fiche consolidée",
      state: !gqlEntry ? "wait" : gqlEntry.statut === "OK" ? "ok" : "err",
      text: !gqlEntry ? "En attente" : `${gqlEntry.statut} · ${gqlEntry.dureeMs} ms`
    }
  ];

  container.innerHTML = steps
    .map((s, idx) => {
      const cls = s.state === "ok" ? "step-ok" : s.state === "err" ? "step-err" : "step-wait";
      const arrow = idx < steps.length - 1 ? `<div class="timeline-arrow">→</div>` : "";
      return `
        <div class="timeline-step ${cls}">
          <span class="proto-badge ${s.protoClass}">${s.proto}</span>
          <strong>${s.title}</strong>
          <span class="muted">${escapeHtml(s.text)}</span>
        </div>
        ${arrow}
      `;
    })
    .join("");
}

async function loadWorkflowLogs() {
  const tbody = document.getElementById("workflow-log-tbody");
  try {
    const logs = await restRequest("/api/orchestrator/workflow/log");
    renderWorkflowTimeline(logs);

    if (!Array.isArray(logs) || logs.length === 0) {
      tbody.innerHTML = `<tr><td colspan="8" class="muted">Aucune exécution enregistrée. Déclenchez une alerte pour voir le workflow.</td></tr>`;
      return;
    }

    tbody.innerHTML = logs
      .map(
        (entry) => `
        <tr>
          <td>${escapeHtml(entry.id)}</td>
          <td>#${escapeHtml(entry.interventionId)}</td>
          <td>Patient #${escapeHtml(entry.patientId)}</td>
          <td><strong>${escapeHtml(entry.etape)}</strong></td>
          <td><span class="badge ${badgeClass(entry.statut)}">${escapeHtml(entry.statut)}</span></td>
          <td>${escapeHtml(entry.dureeMs)} ms</td>
          <td>${escapeHtml(entry.details)}</td>
          <td>${formatDateTime(entry.horodatage)}</td>
        </tr>`
      )
      .join("");
  } catch (err) {
    tbody.innerHTML = `<tr><td colspan="8" class="muted">Erreur : ${escapeHtml(err.message)}</td></tr>`;
  }
}
