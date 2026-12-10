// URL unique de la passerelle API Gateway (modifiable pour un autre environnement)
const API_BASE = "http://localhost:8888";

function escapeHtml(value) {
  if (value === null || value === undefined) return "";
  return String(value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function formatDateTime(value) {
  if (!value) return "—";
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return escapeHtml(value);
  return d.toLocaleString("fr-FR");
}

function badgeClass(value) {
  if (!value) return "badge-neutral";
  const v = String(value).toLowerCase();
  if (["eleve", "erreur", "urgence", "critique"].includes(v)) return "badge-eleve";
  if (["moyen", "partielle"].includes(v)) return "badge-moyen";
  if (["faible", "ok", "complete", "planifie"].includes(v)) return "badge-faible";
  return "badge-neutral";
}

// Appel REST JSON via la gateway
async function restRequest(path, options = {}) {
  const headers = {
    Accept: "application/json",
    ...(options.body ? { "Content-Type": "application/json" } : {}),
    ...(options.headers || {})
  };
  const resp = await fetch(`${API_BASE}${path}`, { ...options, headers });
  if (!resp.ok) {
    const errText = await resp.text();
    throw new Error(`HTTP ${resp.status} : ${errText || resp.statusText}`);
  }
  if (resp.status === 204) return null;
  return resp.json();
}

// Appel GraphQL via /api/graphql
async function graphqlRequest(query, variables = {}) {
  const resp = await fetch(`${API_BASE}/api/graphql`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "application/json"
    },
    body: JSON.stringify({ query, variables })
  });
  if (!resp.ok) {
    throw new Error(`HTTP ${resp.status} sur /api/graphql`);
  }
  const payload = await resp.json();
  if (payload.errors && payload.errors.length > 0) {
    throw new Error(payload.errors.map((e) => e.message).join(" | "));
  }
  return payload.data;
}

// Appel SOAP XML via /api/soap
async function soapRequest(xmlEnvelope) {
  const resp = await fetch(`${API_BASE}/api/soap`, {
    method: "POST",
    headers: {
      "Content-Type": "text/xml; charset=utf-8"
    },
    body: xmlEnvelope
  });
  const text = await resp.text();
  if (!resp.ok) {
    throw new Error(`HTTP ${resp.status} : ${text}`);
  }
  return text;
}
