// Panneau "Alertes en direct" présent sur toutes les pages
const seenInterventionIds = new Set();
let initialLoadDone = false;

function extractSeuilBadge(typeAlerte, messageAlerte) {
  const msg = messageAlerte || "";
  const fcMatch = msg.match(/(\d+)\s*bpm/i);
  if (typeAlerte === "TACHYCARDIE") {
    return fcMatch ? `FC ${fcMatch[1]} > 140` : "FC > 140";
  }
  if (typeAlerte === "BRADYCARDIE") {
    return fcMatch ? `FC ${fcMatch[1]} < 40` : "FC < 40";
  }
  if (typeAlerte === "DETRESSE_RESPIRATOIRE") {
    const spoMatch = msg.match(/(\d+)\s*%/);
    return spoMatch ? `SpO2 ${spoMatch[1]}% < 90%` : "SpO2 < 90%";
  }
  if (typeAlerte === "FIEVRE") {
    const tempMatch = msg.match(/([0-9]+(?:[.,][0-9]+)?)\s*°C/i);
    return tempMatch ? `Temp ${tempMatch[1]} > 39.5°C` : "Temp > 39.5°C";
  }
  if (typeAlerte === "CHUTE") {
    return "Chute = true";
  }
  return typeAlerte || "SEUIL";
}

function initLiveAlerts() {
  const banner = document.getElementById("live-alert-banner");
  const bannerTitle = document.getElementById("banner-title");
  const bannerMsg = document.getElementById("banner-message");
  const btnClose = document.getElementById("banner-close");
  const btnSimulate = document.getElementById("btn-simulate-crise");
  const simStatus = document.getElementById("simulate-status");

  btnClose.addEventListener("click", () => banner.classList.add("hidden"));

  btnSimulate.addEventListener("click", async () => {
    btnSimulate.disabled = true;
    simStatus.textContent = "Envoi de la simulation de crise cardiaque (patient 1)...";
    try {
      const res = await restRequest("/api/orchestrator/simulate/1", { method: "POST" });
      simStatus.textContent = `Simulation envoyée : ${res.alertesDetectees} alerte(s) détectée(s).`;
      setTimeout(pollLiveInterventions, 700);
    } catch (err) {
      simStatus.textContent = `Erreur simulation : ${err.message}`;
    } finally {
      btnSimulate.disabled = false;
    }
  });

  pollLiveInterventions();
  setInterval(pollLiveInterventions, 3000);
}

async function pollLiveInterventions() {
  const listEl = document.getElementById("live-alerts-list");
  const banner = document.getElementById("live-alert-banner");
  const bannerTitle = document.getElementById("banner-title");
  const bannerMsg = document.getElementById("banner-message");

  try {
    const interventions = await restRequest("/api/orchestrator/interventions");
    if (!Array.isArray(interventions) || interventions.length === 0) {
      listEl.innerHTML = `<p class="muted">Aucune alerte orchestrée pour l'instant.</p>`;
      initialLoadDone = true;
      return;
    }

    let nouvelleAlerte = null;
    for (const item of interventions) {
      if (!seenInterventionIds.has(item.id)) {
        seenInterventionIds.add(item.id);
        if (initialLoadDone && !nouvelleAlerte) {
          nouvelleAlerte = item;
        }
      }
    }
    initialLoadDone = true;

    if (nouvelleAlerte) {
      bannerTitle.textContent = `ALERTE CRITIQUE : ${nouvelleAlerte.typeAlerte || "URGENCE"}`;
      bannerMsg.textContent =
        `Patient #${nouvelleAlerte.patientId} (${nouvelleAlerte.nomPatient || "N/A"}) — ` +
        `${nouvelleAlerte.messageAlerte || ""} | RDV #${nouvelleAlerte.rdvUrgenceId || "?"}`;
      banner.classList.remove("hidden");

      // Rafraîchit les vues Médecin / Workflow si la fonction existe
      if (typeof loadMedecinDashboard === "function") loadMedecinDashboard();
      if (typeof loadWorkflowLogs === "function") loadWorkflowLogs();
    }

    listEl.innerHTML = interventions
      .slice(0, 10)
      .map(
        (i) => `
        <div class="live-alert-item">
          <div>
            <strong>#${escapeHtml(i.id)} — ${escapeHtml(i.typeAlerte || "ALERTE")}</strong>
            <span class="seuil-tag">${escapeHtml(extractSeuilBadge(i.typeAlerte, i.messageAlerte))}</span>
            <span class="badge ${badgeClass(i.statut)}">${escapeHtml(i.statut)}</span>
          </div>
          <div>Patient #${escapeHtml(i.patientId)} : ${escapeHtml(i.nomPatient || "Inconnu")}</div>
          <div class="muted">${escapeHtml(i.messageAlerte || "")}</div>
          <div class="muted">CNAM: ${escapeHtml(i.identifiantCnam || "—")} (${escapeHtml(i.tauxRemboursement ?? "—")}%) | RDV: #${escapeHtml(i.rdvUrgenceId ?? "—")}</div>
          <div class="muted">${formatDateTime(i.horodatage)}</div>
        </div>`
      )
      .join("");
  } catch (err) {
    listEl.innerHTML = `<p class="muted">Orchestrateur indisponible (${escapeHtml(err.message)}).</p>`;
  }
}
