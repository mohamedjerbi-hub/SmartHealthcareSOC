// Espace Médecin — Données via GraphQL (/api/graphql)

function initMedecinSpace() {
  const formFiltres = document.getElementById("form-filtres-medecin");
  const btnReset = document.getElementById("btn-reset-filtres");
  const btnRefresh = document.getElementById("btn-refresh-medecin");
  const btnCloseDetail = document.getElementById("btn-close-detail");

  formFiltres.addEventListener("submit", (e) => {
    e.preventDefault();
    loadMedecinPatients();
  });

  btnReset.addEventListener("click", () => {
    document.getElementById("filter-service").value = "";
    document.getElementById("filter-pathologie").value = "";
    document.getElementById("filter-risque").value = "";
    loadMedecinPatients();
  });

  btnRefresh.addEventListener("click", loadMedecinDashboard);
  btnCloseDetail.addEventListener("click", () => {
    document.getElementById("medecin-patient-detail").classList.add("hidden");
  });

  loadMedecinDashboard();
  initGraphqlExplorer();
}

function loadMedecinDashboard() {
  loadMedecinPatients();
  loadFichesInterventions();
}

async function loadMedecinPatients() {
  const tbody = document.getElementById("medecin-patients-tbody");
  const service = document.getElementById("filter-service").value || null;
  const pathologie = document.getElementById("filter-pathologie").value.trim() || null;
  const risque = document.getElementById("filter-risque").value || null;

  const query = `
    query($serviceHospitalier: String, $pathologie: String, $niveauRisque: NiveauRisque) {
      patients(serviceHospitalier: $serviceHospitalier, pathologie: $pathologie, niveauRisque: $niveauRisque) {
        id
        identifiantCnam
        nom
        prenom
        serviceHospitalier
        pathologie
        niveauRisque
      }
    }
  `;

  try {
    const data = await graphqlRequest(query, {
      serviceHospitalier: service,
      pathologie: pathologie,
      niveauRisque: risque
    });
    const patients = data.patients || [];
    if (patients.length === 0) {
      tbody.innerHTML = `<tr><td colspan="7" class="muted">Aucun patient ne correspond aux filtres.</td></tr>`;
      return;
    }

    tbody.innerHTML = patients
      .map(
        (p) => `
        <tr>
          <td>${escapeHtml(p.id)}</td>
          <td>${escapeHtml(p.identifiantCnam)}</td>
          <td><strong>${escapeHtml(p.prenom)} ${escapeHtml(p.nom)}</strong></td>
          <td>${escapeHtml(p.serviceHospitalier)}</td>
          <td>${escapeHtml(p.pathologie)}</td>
          <td><span class="badge ${badgeClass(p.niveauRisque)}">${escapeHtml(p.niveauRisque)}</span></td>
          <td><button class="btn btn-secondary btn-sm" onclick="loadPatientDetail(${Number(p.id)})">Détails</button></td>
        </tr>`
      )
      .join("");
  } catch (err) {
    tbody.innerHTML = `<tr><td colspan="7" class="muted">Erreur GraphQL : ${escapeHtml(err.message)}</td></tr>`;
  }
}

const GQL_PRESETS = {
  dossier: `query {
  patient(id: 1) {
    id
    identifiantCnam
    nom
    prenom
    serviceHospitalier
    pathologie
    niveauRisque
    constantesRecentes {
      frequenceCardiaque
      spo2
      temperature
      chute
      horodatage
    }
    alertes {
      type
      niveau
      message
      horodatage
    }
    traitementEnCours {
      description
      medecin
      medicaments
    }
    historiqueSoins {
      codeActe
      libelle
      date
      medecin
    }
  }
}`,
  risque: `query {
  patients(niveauRisque: ELEVE) {
    id
    identifiantCnam
    nom
    prenom
    serviceHospitalier
    pathologie
    niveauRisque
  }
}`,
  service: `query {
  patients(serviceHospitalier: "Cardiologie") {
    id
    nom
    prenom
    pathologie
    niveauRisque
    traitementEnCours {
      description
      medicaments
    }
  }
}`,
  interventions: `query {
  fichesInterventions {
    id
    typeAlerte
    messageAlerte
    couvertureCnam
    tauxRemboursement
    rdvUrgenceId
    statut
    horodatage
    patient {
      id
      nom
      prenom
    }
  }
}`
};

function initGraphqlExplorer() {
  const textarea = document.getElementById("gql-query-input");
  const btnRun = document.getElementById("btn-run-gql-explorer");
  const btnContract = document.getElementById("btn-goto-graphql-contract");
  if (!textarea || !btnRun) return;

  textarea.value = GQL_PRESETS.dossier;

  document.querySelectorAll(".gql-preset").forEach((btn) => {
    btn.addEventListener("click", () => {
      const key = btn.dataset.preset;
      if (GQL_PRESETS[key]) {
        textarea.value = GQL_PRESETS[key];
      }
    });
  });

  if (btnContract) {
    btnContract.addEventListener("click", () => {
      if (typeof openTab === "function") openTab("contrats");
      if (typeof openContractSubtab === "function") openContractSubtab("graphql");
    });
  }

  btnRun.addEventListener("click", runGraphqlExplorer);
}

async function runGraphqlExplorer() {
  const textarea = document.getElementById("gql-query-input");
  const resultEl = document.getElementById("gql-explorer-result");
  const errorsBox = document.getElementById("gql-errors-box");
  const countEl = document.getElementById("gql-metric-count");
  const sizeEl = document.getElementById("gql-metric-size");
  const timeEl = document.getElementById("gql-metric-time");

  const query = textarea.value.trim();
  if (!query) return;

  errorsBox.classList.add("hidden");
  errorsBox.textContent = "";
  resultEl.textContent = "Exécution en cours...";

  const start = performance.now();
  try {
    const resp = await fetch(`${API_BASE}/api/graphql`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ query })
    });
    const rawText = await resp.text();
    const ms = Math.round(performance.now() - start);
    const bytes = new Blob([rawText]).size;

    countEl.textContent = "1";
    sizeEl.textContent = `${bytes} octets`;
    timeEl.textContent = `${ms} ms`;

    let parsed = null;
    try {
      parsed = JSON.parse(rawText);
    } catch {
      resultEl.textContent = rawText;
      return;
    }

    if (Array.isArray(parsed.errors) && parsed.errors.length > 0) {
      errorsBox.textContent = parsed.errors
        .map((e, i) => `Erreur ${i + 1} : ${e.message || JSON.stringify(e)}`)
        .join("\n");
      errorsBox.classList.remove("hidden");
    }

    resultEl.textContent = JSON.stringify(parsed, null, 2);
  } catch (err) {
    const ms = Math.round(performance.now() - start);
    countEl.textContent = "1";
    sizeEl.textContent = "0 octets";
    timeEl.textContent = `${ms} ms`;
    errorsBox.textContent = `Erreur réseau : ${err.message}`;
    errorsBox.classList.remove("hidden");
    resultEl.textContent = "";
  }
}

async function loadPatientDetail(patientId) {
  const card = document.getElementById("medecin-patient-detail");
  const title = document.getElementById("detail-patient-title");
  const body = document.getElementById("detail-patient-body");

  const query = `
    query($id: ID!) {
      patient(id: $id) {
        id
        identifiantCnam
        nom
        prenom
        serviceHospitalier
        pathologie
        niveauRisque
        constantesRecentes {
          frequenceCardiaque
          spo2
          temperature
          chute
          horodatage
        }
        alertes {
          type
          niveau
          message
          horodatage
        }
        traitementEnCours {
          description
          medecin
          dateDebut
          medicaments
        }
        historiqueSoins {
          codeActe
          libelle
          date
          medecin
        }
      }
    }
  `;

  try {
    const data = await graphqlRequest(query, { id: patientId });
    const p = data.patient;
    if (!p) return;

    title.textContent = `Dossier Médical — ${p.prenom} ${p.nom} (${p.identifiantCnam})`;

    const constantesHtml = (p.constantesRecentes || []).length
      ? `<ul>${p.constantesRecentes
          .map(
            (c) =>
              `<li>FC: <b>${escapeHtml(c.frequenceCardiaque)}</b> bpm | SpO2: <b>${escapeHtml(c.spo2)}%</b> | Temp: <b>${escapeHtml(c.temperature)}°C</b> ${c.chute ? "⚠️ CHUTE" : ""} <span class="muted">(${formatDateTime(c.horodatage)})</span></li>`
          )
          .join("")}</ul>`
      : `<p class="muted">Aucune constante enregistrée.</p>`;

    const alertesHtml = (p.alertes || []).length
      ? `<ul>${p.alertes
          .map(
            (a) =>
              `<li><span class="badge badge-eleve">${escapeHtml(a.type)}</span> ${escapeHtml(a.message)} <span class="muted">(${formatDateTime(a.horodatage)})</span></li>`
          )
          .join("")}</ul>`
      : `<p class="muted">Aucune alerte.</p>`;

    const tr = p.traitementEnCours;
    const traitementHtml = tr
      ? `<p><b>${escapeHtml(tr.description)}</b> (${escapeHtml(tr.medecin || "—")})</p>
         <ul>${(tr.medicaments || []).map((m) => `<li>${escapeHtml(m)}</li>`).join("")}</ul>`
      : `<p class="muted">Aucun traitement en cours.</p>`;

    const soinsHtml = (p.historiqueSoins || []).length
      ? `<ul>${p.historiqueSoins
          .map((s) => `<li>[${escapeHtml(s.codeActe)}] ${escapeHtml(s.libelle || "Acte")} — ${escapeHtml(s.date)} (${escapeHtml(s.medecin || "—")})</li>`)
          .join("")}</ul>`
      : `<p class="muted">Aucun acte enregistré.</p>`;

    body.innerHTML = `
      <div class="detail-box"><h4>Constantes récentes</h4>${constantesHtml}</div>
      <div class="detail-box"><h4>Alertes</h4>${alertesHtml}</div>
      <div class="detail-box"><h4>Traitement en cours</h4>${traitementHtml}</div>
      <div class="detail-box"><h4>Historique de soins</h4>${soinsHtml}</div>
    `;
    card.classList.remove("hidden");
  } catch (err) {
    body.innerHTML = `<p class="muted">Erreur : ${escapeHtml(err.message)}</p>`;
    card.classList.remove("hidden");
  }
}

async function loadFichesInterventions() {
  const tbody = document.getElementById("medecin-interventions-tbody");
  const query = `
    query {
      fichesInterventions {
        id
        typeAlerte
        messageAlerte
        couvertureCnam
        tauxRemboursement
        rdvUrgenceId
        statut
        horodatage
        patient {
          id
          nom
          prenom
        }
      }
    }
  `;

  try {
    const data = await graphqlRequest(query);
    const fiches = data.fichesInterventions || [];
    if (fiches.length === 0) {
      tbody.innerHTML = `<tr><td colspan="7" class="muted">Aucune fiche d'intervention enregistrée.</td></tr>`;
      return;
    }
    tbody.innerHTML = fiches
      .map(
        (f) => `
        <tr>
          <td>#${escapeHtml(f.id)}</td>
          <td>${escapeHtml(f.patient?.prenom)} ${escapeHtml(f.patient?.nom)}</td>
          <td><span class="badge badge-eleve">${escapeHtml(f.typeAlerte || "—")}</span> ${escapeHtml(f.messageAlerte || "")}</td>
          <td>${escapeHtml(f.couvertureCnam || "—")} (${escapeHtml(f.tauxRemboursement ?? "—")}%)</td>
          <td>${f.rdvUrgenceId ? "RDV #" + escapeHtml(f.rdvUrgenceId) : "—"}</td>
          <td><span class="badge ${badgeClass(f.statut)}">${escapeHtml(f.statut || "—")}</span></td>
          <td>${formatDateTime(f.horodatage)}</td>
        </tr>`
      )
      .join("");
  } catch (err) {
    tbody.innerHTML = `<tr><td colspan="7" class="muted">Erreur GraphQL : ${escapeHtml(err.message)}</td></tr>`;
  }
}

const GQL_PRESETS = {
  dossier: `query {
  patient(id: 1) {
    id
    identifiantCnam
    nom
    prenom
    serviceHospitalier
    pathologie
    niveauRisque
    constantesRecentes {
      frequenceCardiaque
      spo2
      temperature
      chute
      horodatage
    }
    alertes {
      type
      niveau
      message
      horodatage
    }
    traitementEnCours {
      description
      medecin
      medicaments
    }
    historiqueSoins {
      codeActe
      libelle
      date
      medecin
    }
  }
}`,
  risque: `query {
  patients(niveauRisque: ELEVE) {
    id
    identifiantCnam
    nom
    prenom
    serviceHospitalier
    pathologie
    niveauRisque
  }
}`,
  service: `query {
  patients(serviceHospitalier: "Cardiologie") {
    id
    nom
    prenom
    pathologie
    niveauRisque
    traitementEnCours {
      description
      medicaments
    }
  }
}`,
  interventions: `query {
  fichesInterventions {
    id
    typeAlerte
    messageAlerte
    couvertureCnam
    tauxRemboursement
    rdvUrgenceId
    statut
    horodatage
    patient {
      id
      nom
      prenom
    }
  }
}`
};

function initGraphqlExplorer() {
  const textarea = document.getElementById("gql-query-input");
  const btnRun = document.getElementById("btn-run-gql-explorer");
  const btnContract = document.getElementById("btn-goto-graphql-contract");
  if (!textarea || !btnRun) return;

  textarea.value = GQL_PRESETS.dossier;

  document.querySelectorAll(".gql-preset").forEach((btn) => {
    btn.addEventListener("click", () => {
      const key = btn.dataset.preset;
      if (GQL_PRESETS[key]) {
        textarea.value = GQL_PRESETS[key];
      }
    });
  });

  if (btnContract) {
    btnContract.addEventListener("click", () => {
      if (typeof openTab === "function") openTab("contrats");
      if (typeof openContractSubtab === "function") openContractSubtab("graphql");
    });
  }

  btnRun.addEventListener("click", runGraphqlExplorer);
}

async function runGraphqlExplorer() {
  const textarea = document.getElementById("gql-query-input");
  const resultEl = document.getElementById("gql-explorer-result");
  const errorsBox = document.getElementById("gql-errors-box");
  const countEl = document.getElementById("gql-metric-count");
  const sizeEl = document.getElementById("gql-metric-size");
  const timeEl = document.getElementById("gql-metric-time");

  const query = textarea.value.trim();
  if (!query) return;

  errorsBox.classList.add("hidden");
  errorsBox.textContent = "";
  resultEl.textContent = "Exécution en cours...";

  const start = performance.now();
  try {
    const resp = await fetch(`${API_BASE}/api/graphql`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ query })
    });
    const rawText = await resp.text();
    const ms = Math.round(performance.now() - start);
    const bytes = new Blob([rawText]).size;

    countEl.textContent = "1";
    sizeEl.textContent = `${bytes} octets`;
    timeEl.textContent = `${ms} ms`;

    let parsed = null;
    try {
      parsed = JSON.parse(rawText);
    } catch {
      resultEl.textContent = rawText;
      return;
    }

    if (Array.isArray(parsed.errors) && parsed.errors.length > 0) {
      errorsBox.textContent = parsed.errors
        .map((e, i) => `Erreur ${i + 1} : ${e.message || JSON.stringify(e)}`)
        .join("\n");
      errorsBox.classList.remove("hidden");
    }

    resultEl.textContent = JSON.stringify(parsed, null, 2);
  } catch (err) {
    const ms = Math.round(performance.now() - start);
    countEl.textContent = "1";
    sizeEl.textContent = "0 octets";
    timeEl.textContent = `${ms} ms`;
    errorsBox.textContent = `Erreur réseau : ${err.message}`;
    errorsBox.classList.remove("hidden");
    resultEl.textContent = "";
  }
}
