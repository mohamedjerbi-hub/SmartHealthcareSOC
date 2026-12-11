// Espace Patient — Données via REST (/api/rest)

let restPatients = [];
let activePatient = null;

function initPatientSpace() {
  const selectPatient = document.getElementById("patient-select");
  const formProfil = document.getElementById("form-profil-patient");
  const formCreneaux = document.getElementById("form-creneaux");
  const formRdv = document.getElementById("form-rdv");
  const btnNewRdv = document.getElementById("btn-new-rdv");
  const btnCancelRdv = document.getElementById("btn-cancel-rdv");

  // Date par défaut : demain
  const tomorrow = new Date(Date.now() + 86400000).toISOString().slice(0, 10);
  document.getElementById("creneau-date").value = tomorrow;

  selectPatient.addEventListener("change", () => {
    const id = Number(selectPatient.value);
    activePatient = restPatients.find((p) => p.id === id) || null;
    remplirProfilPatient();
    loadPatientRdv();
    loadPatientOrdonnances();
  });

  formProfil.addEventListener("submit", savePatientProfil);
  formCreneaux.addEventListener("submit", (e) => {
    e.preventDefault();
    loadCreneauxLibres();
  });

  btnNewRdv.addEventListener("click", () => {
    document.getElementById("rdv-id").value = "";
    document.getElementById("rdv-medecin").value = "Dr. Smith";
    document.getElementById("rdv-dateheure").value = `${tomorrow}T10:00`;
    document.getElementById("rdv-motif").value = "";
    document.getElementById("rdv-statut").value = "PLANIFIE";
    document.getElementById("rdv-feedback").textContent = "";
    formRdv.classList.remove("hidden");
  });

  btnCancelRdv.addEventListener("click", () => formRdv.classList.add("hidden"));
  formRdv.addEventListener("submit", saveRdv);

  initRestFormatPreview();
  loadRestPatients();
}

async function loadRestPatients() {
  const select = document.getElementById("patient-select");
  try {
    restPatients = await restRequest("/api/rest/patients");
    select.innerHTML = restPatients
      .map((p) => `<option value="${p.id}">#${p.id} — ${escapeHtml(p.prenom)} ${escapeHtml(p.nom)}</option>`)
      .join("");
    if (restPatients.length > 0) {
      activePatient = restPatients[0];
      select.value = String(activePatient.id);
      remplirProfilPatient();
      loadPatientRdv();
      loadPatientOrdonnances();
      loadCreneauxLibres();
    }
  } catch (err) {
    select.innerHTML = `<option>Erreur : ${escapeHtml(err.message)}</option>`;
  }
}

function remplirProfilPatient() {
  if (!activePatient) return;
  document.getElementById("prof-nom").value = activePatient.nom || "";
  document.getElementById("prof-prenom").value = activePatient.prenom || "";
  document.getElementById("prof-cnam").value = activePatient.identifiantCnam || "";
  document.getElementById("prof-dob").value = activePatient.dateNaissance || "";
  document.getElementById("prof-tel").value = activePatient.telephone || "";
  document.getElementById("prof-email").value = activePatient.email || "";
  document.getElementById("prof-adresse").value = activePatient.adresse || "";
  document.getElementById("profil-feedback").textContent = "";
}

async function savePatientProfil(e) {
  e.preventDefault();
  if (!activePatient) return;
  const feedback = document.getElementById("profil-feedback");

  const updated = {
    ...activePatient,
    nom: document.getElementById("prof-nom").value.trim(),
    prenom: document.getElementById("prof-prenom").value.trim(),
    dateNaissance: document.getElementById("prof-dob").value || null,
    telephone: document.getElementById("prof-tel").value.trim(),
    email: document.getElementById("prof-email").value.trim(),
    adresse: document.getElementById("prof-adresse").value.trim()
  };

  try {
    const saved = await restRequest(`/api/rest/patients/${activePatient.id}`, {
      method: "PUT",
      body: JSON.stringify(updated)
    });
    activePatient = saved;
    const idx = restPatients.findIndex((p) => p.id === saved.id);
    if (idx !== -1) restPatients[idx] = saved;
    feedback.textContent = "Profil mis à jour.";
    feedback.style.color = "var(--success)";
  } catch (err) {
    feedback.textContent = `Erreur : ${err.message}`;
    feedback.style.color = "var(--danger)";
  }
}

async function loadCreneauxLibres() {
  const container = document.getElementById("creneaux-list");
  const date = document.getElementById("creneau-date").value;
  const medecin = document.getElementById("creneau-medecin").value.trim();
  if (!date) return;

  const params = new URLSearchParams({ date });
  if (medecin) params.append("medecin", medecin);

  try {
    const slots = await restRequest(`/api/rest/creneaux?${params.toString()}`);
    if (!slots || slots.length === 0) {
      container.innerHTML = `<span class="muted">Aucun créneau libre à cette date.</span>`;
      return;
    }
    container.innerHTML = slots
      .map((s) => {
        const heure = s.slice(11, 16);
        return `<button type="button" class="slot-chip" onclick="choisirCreneau('${escapeHtml(s)}')">${escapeHtml(heure)}</button>`;
      })
      .join("");
  } catch (err) {
    container.innerHTML = `<span class="muted">Erreur : ${escapeHtml(err.message)}</span>`;
  }
}

function formatXml(xml) {
  const reg = /(>)(<)(\/*)/g;
  const formatted = xml.replace(reg, "$1\n$2$3");
  let indent = 0;
  return formatted
    .split("\n")
    .map((line) => {
      if (line.match(/^<\/\w/)) indent = Math.max(0, indent - 1);
      const pad = "  ".repeat(indent);
      if (line.match(/^<\w[^>]*[^/]>.*$/) && !line.includes("</")) indent++;
      return pad + line;
    })
    .join("\n");
}

let restPreviewFormat = "json";

function initRestFormatPreview() {
  const btnJson = document.getElementById("btn-rest-json");
  const btnXml = document.getElementById("btn-rest-xml");
  const resSelect = document.getElementById("rest-preview-resource");
  if (btnJson) btnJson.addEventListener("click", () => loadRestFormatPreview("json"));
  if (btnXml) btnXml.addEventListener("click", () => loadRestFormatPreview("xml"));
  if (resSelect) resSelect.addEventListener("change", () => loadRestFormatPreview(restPreviewFormat));
  loadRestFormatPreview("json");
}

async function loadRestFormatPreview(format) {
  restPreviewFormat = format === "xml" ? "xml" : "json";
  const resourceEl = document.getElementById("rest-preview-resource");
  const metaEl = document.getElementById("rest-preview-meta");
  const outEl = document.getElementById("rest-preview-output");
  const btnJson = document.getElementById("btn-rest-json");
  const btnXml = document.getElementById("btn-rest-xml");

  const patientId = activePatient ? activePatient.id : 1;
  const resource = resourceEl ? resourceEl.value : "profil";
  const path =
    resource === "rendezvous"
      ? `/api/rest/patients/${patientId}/rendezvous`
      : resource === "ordonnances"
        ? `/api/rest/patients/${patientId}/ordonnances`
        : `/api/rest/patients/${patientId}`;

  const accept = format === "xml" ? "application/xml" : "application/json";
  if (btnJson) btnJson.className = `btn btn-sm ${format === "json" ? "btn-primary" : "btn-secondary"}`;
  if (btnXml) btnXml.className = `btn btn-sm ${format === "xml" ? "btn-primary" : "btn-secondary"}`;

  metaEl.textContent = `Appel GET ${path} avec Accept: ${accept}...`;
  outEl.textContent = "Chargement...";

  try {
    const resp = await fetch(`${API_BASE}${path}`, { headers: { Accept: accept } });
    const raw = await resp.text();
    const contentType = resp.headers.get("Content-Type") || accept;
    metaEl.innerHTML = `<strong>GET ${escapeHtml(path)}</strong> — HTTP ${resp.status} · <code>Content-Type: ${escapeHtml(contentType)}</code> · ${new Blob([raw]).size} octets`;

    if (format === "json") {
      try {
        outEl.textContent = JSON.stringify(JSON.parse(raw), null, 2);
      } catch {
        outEl.textContent = raw;
      }
    } else {
      outEl.textContent = formatXml(raw);
    }
  } catch (err) {
    metaEl.textContent = `Erreur lors de l'appel ${path}`;
    outEl.textContent = err.message;
  }
}

function choisirCreneau(isoDateTime) {
  const formRdv = document.getElementById("form-rdv");
  formRdv.classList.remove("hidden");
  document.getElementById("rdv-dateheure").value = isoDateTime.slice(0, 16);
  const med = document.getElementById("creneau-medecin").value.trim();
  if (med) document.getElementById("rdv-medecin").value = med;
}

async function loadPatientRdv() {
  if (!activePatient) return;
  const tbody = document.getElementById("patient-rdv-tbody");
  try {
    const rdvs = await restRequest(`/api/rest/patients/${activePatient.id}/rendezvous`);
    if (!rdvs || rdvs.length === 0) {
      tbody.innerHTML = `<tr><td colspan="7" class="muted">Aucun rendez-vous pour ce patient.</td></tr>`;
      return;
    }
    tbody.innerHTML = rdvs
      .map(
        (r) => `
        <tr>
          <td>${escapeHtml(r.id)}</td>
          <td>${escapeHtml(r.patient?.prenom)} ${escapeHtml(r.patient?.nom)}</td>
          <td>${escapeHtml(r.medecin)}</td>
          <td>${formatDateTime(r.dateHeure)}</td>
          <td>${escapeHtml(r.motif)}</td>
          <td><span class="badge ${badgeClass(r.statut)}">${escapeHtml(r.statut)}</span></td>
          <td>
            <button class="btn btn-secondary btn-sm" onclick="editRdv(${r.id})">Modifier</button>
            <button class="btn btn-danger btn-sm" onclick="deleteRdv(${r.id})">Supprimer</button>
          </td>
        </tr>`
      )
      .join("");
  } catch (err) {
    tbody.innerHTML = `<tr><td colspan="7" class="muted">Erreur : ${escapeHtml(err.message)}</td></tr>`;
  }
}

async function editRdv(rdvId) {
  try {
    const r = await restRequest(`/api/rest/rendezvous/${rdvId}`);
    document.getElementById("rdv-id").value = r.id;
    document.getElementById("rdv-medecin").value = r.medecin || "";
    document.getElementById("rdv-dateheure").value = (r.dateHeure || "").slice(0, 16);
    document.getElementById("rdv-motif").value = r.motif || "";
    document.getElementById("rdv-statut").value = r.statut || "PLANIFIE";
    document.getElementById("rdv-feedback").textContent = "";
    document.getElementById("form-rdv").classList.remove("hidden");
  } catch (err) {
    alert("Erreur chargement RDV : " + err.message);
  }
}

async function saveRdv(e) {
  e.preventDefault();
  if (!activePatient) return;

  const rdvId = document.getElementById("rdv-id").value;
  const dateVal = document.getElementById("rdv-dateheure").value;
  const isoDate = dateVal.length === 16 ? `${dateVal}:00` : dateVal;
  const feedback = document.getElementById("rdv-feedback");

  const payload = {
    patient: { id: activePatient.id },
    medecin: document.getElementById("rdv-medecin").value.trim(),
    dateHeure: isoDate,
    motif: document.getElementById("rdv-motif").value.trim(),
    statut: document.getElementById("rdv-statut").value
  };

  try {
    if (rdvId) {
      await restRequest(`/api/rest/rendezvous/${rdvId}`, {
        method: "PUT",
        body: JSON.stringify(payload)
      });
    } else {
      await restRequest("/api/rest/rendezvous", {
        method: "POST",
        body: JSON.stringify(payload)
      });
    }
    document.getElementById("form-rdv").classList.add("hidden");
    loadPatientRdv();
    loadCreneauxLibres();
  } catch (err) {
    feedback.textContent = `Erreur : ${err.message}`;
    feedback.style.color = "var(--danger)";
  }
}

async function deleteRdv(rdvId) {
  if (!confirm(`Supprimer le rendez-vous #${rdvId} ?`)) return;
  try {
    await restRequest(`/api/rest/rendezvous/${rdvId}`, { method: "DELETE" });
    loadPatientRdv();
    loadCreneauxLibres();
  } catch (err) {
    alert("Erreur suppression : " + err.message);
  }
}

async function loadPatientOrdonnances() {
  if (!activePatient) return;
  const container = document.getElementById("ordonnances-list");
  try {
    const ords = await restRequest(`/api/rest/patients/${activePatient.id}/ordonnances`);
    if (!ords || ords.length === 0) {
      container.innerHTML = `<span class="muted">Aucune ordonnance pour ce patient.</span>`;
      return;
    }
    container.innerHTML = ords
      .map(
        (o) => `
        <div class="detail-box" style="margin-bottom:0.5rem;">
          <div><strong>Ordonnance #${escapeHtml(o.id)}</strong> — ${escapeHtml(o.medecin)} (${escapeHtml(o.date)})</div>
          <ul>${(o.medicaments || []).map((m) => `<li>${escapeHtml(m)}</li>`).join("")}</ul>
        </div>`
      )
      .join("");
  } catch (err) {
    container.innerHTML = `<span class="muted">Erreur : ${escapeHtml(err.message)}</span>`;
  }
}

function formatXml(xml) {
  const reg = /(>)(<)(\/*)/g;
  const formatted = xml.replace(reg, "$1\n$2$3");
  let indent = 0;
  return formatted
    .split("\n")
    .map((line) => {
      if (line.match(/^<\/\w/)) indent = Math.max(0, indent - 1);
      const pad = "  ".repeat(indent);
      if (line.match(/^<\w[^>]*[^/]>.*$/) && !line.includes("</")) indent++;
      return pad + line;
    })
    .join("\n");
}

let restPreviewFormat = "json";

function initRestFormatPreview() {
  const btnJson = document.getElementById("btn-rest-json");
  const btnXml = document.getElementById("btn-rest-xml");
  const resSelect = document.getElementById("rest-preview-resource");
  if (btnJson) btnJson.addEventListener("click", () => loadRestFormatPreview("json"));
  if (btnXml) btnXml.addEventListener("click", () => loadRestFormatPreview("xml"));
  if (resSelect) resSelect.addEventListener("change", () => loadRestFormatPreview(restPreviewFormat));
  loadRestFormatPreview("json");
}

async function loadRestFormatPreview(format) {
  restPreviewFormat = format === "xml" ? "xml" : "json";
  const resourceEl = document.getElementById("rest-preview-resource");
  const metaEl = document.getElementById("rest-preview-meta");
  const outEl = document.getElementById("rest-preview-output");
  const btnJson = document.getElementById("btn-rest-json");
  const btnXml = document.getElementById("btn-rest-xml");

  const patientId = activePatient ? activePatient.id : 1;
  const resource = resourceEl ? resourceEl.value : "profil";
  const path =
    resource === "rendezvous"
      ? `/api/rest/patients/${patientId}/rendezvous`
      : resource === "ordonnances"
        ? `/api/rest/patients/${patientId}/ordonnances`
        : `/api/rest/patients/${patientId}`;

  const accept = format === "xml" ? "application/xml" : "application/json";
  if (btnJson) btnJson.className = `btn btn-sm ${format === "json" ? "btn-primary" : "btn-secondary"}`;
  if (btnXml) btnXml.className = `btn btn-sm ${format === "xml" ? "btn-primary" : "btn-secondary"}`;

  metaEl.textContent = `Appel GET ${path} avec Accept: ${accept}...`;
  outEl.textContent = "Chargement...";

  try {
    const resp = await fetch(`${API_BASE}${path}`, { headers: { Accept: accept } });
    const raw = await resp.text();
    const contentType = resp.headers.get("Content-Type") || accept;
    metaEl.innerHTML = `<strong>GET ${escapeHtml(path)}</strong> — HTTP ${resp.status} · <code>Content-Type: ${escapeHtml(contentType)}</code> · ${new Blob([raw]).size} octets`;

    if (format === "json") {
      try {
        outEl.textContent = JSON.stringify(JSON.parse(raw), null, 2);
      } catch {
        outEl.textContent = raw;
      }
    } else {
      outEl.textContent = formatXml(raw);
    }
  } catch (err) {
    metaEl.textContent = `Erreur lors de l'appel ${path}`;
    outEl.textContent = err.message;
  }
}
