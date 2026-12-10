// Page Accueil / Architecture : vérification en direct de l'état des services via la Gateway

let accueilIntervalId = null;

async function pingEndpoint(url, options = {}) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 4000);
  const start = performance.now();
  try {
    const resp = await fetch(url, { ...options, signal: controller.signal });
    const ms = Math.round(performance.now() - start);
    return { ok: resp.ok, status: resp.status, ms };
  } catch (err) {
    return { ok: false, status: 0, ms: Math.round(performance.now() - start), error: err.message };
  } finally {
    clearTimeout(timer);
  }
}

function renderStatusPill(label, protoClass, protoName, ok, detail) {
  const stateClass = ok ? "status-ok" : "status-ko";
  const stateText = ok ? "EN LIGNE" : "HORS LIGNE";
  return `
    <div class="status-pill ${stateClass}">
      <span class="status-dot ${ok ? "dot-ok" : "dot-ko"}"></span>
      <div>
        <div><strong>${escapeHtml(label)}</strong> <span class="proto-badge ${protoClass}">${protoName}</span></div>
        <div class="muted" style="font-size:0.78rem;">${stateText} — ${escapeHtml(detail)}</div>
      </div>
    </div>
  `;
}

async function checkServicesStatus() {
  const grid = document.getElementById("services-status-grid");
  if (!grid) return;

  const [restRes, soapRes, gqlRes, orchRes] = await Promise.all([
    pingEndpoint(`${API_BASE}/api/rest/patients`),
    pingEndpoint(`${API_BASE}/api/soap/dossierPatient.wsdl`),
    pingEndpoint(`${API_BASE}/api/graphql`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ query: "{ patients { id } }" })
    }),
    pingEndpoint(`${API_BASE}/api/orchestrator/interventions`)
  ]);

  const grpcOk = orchRes.ok;
  const grpcDetail = grpcOk
    ? "Déduit actif (orchestrateur connecté)"
    : "Indisponible (orchestrateur hors ligne)";

  grid.innerHTML = [
    renderStatusPill("rest-service", "proto-rest", "REST", restRes.ok, restRes.ok ? `HTTP ${restRes.status} (${restRes.ms} ms)` : "Injoignable"),
    renderStatusPill("soap-service", "proto-soap", "SOAP", soapRes.ok, soapRes.ok ? `WSDL HTTP ${soapRes.status} (${soapRes.ms} ms)` : "Injoignable"),
    renderStatusPill("graphql-service", "proto-graphql", "GraphQL", gqlRes.ok, gqlRes.ok ? `HTTP ${gqlRes.status} (${gqlRes.ms} ms)` : "Injoignable"),
    renderStatusPill("orchestrator", "proto-orch", "Orch.", orchRes.ok, orchRes.ok ? `HTTP ${orchRes.status} (${orchRes.ms} ms)` : "Injoignable"),
    renderStatusPill("grpc-service", "proto-grpc", "gRPC", grpcOk, grpcDetail)
  ].join("");
}

function initAccueilSpace() {
  const btn = document.getElementById("btn-refresh-status");
  if (btn && !btn.dataset.bound) {
    btn.dataset.bound = "1";
    btn.addEventListener("click", checkServicesStatus);
  }
  checkServicesStatus();
  if (!accueilIntervalId) {
    accueilIntervalId = setInterval(checkServicesStatus, 10000);
  }
}
