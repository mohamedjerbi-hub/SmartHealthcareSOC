// Page Contrats : affichage des contrats WSDL/XSD, OpenAPI, GraphQL et Protobuf

let contratsLoaded = false;

const CONTRACT_FILES = [
  { id: "code-wsdl", path: "./contrats/dossierPatient.wsdl" },
  { id: "code-xsd", path: "./contrats/dossier.xsd" },
  { id: "code-openapi", path: "./contrats/openapi.yaml" },
  { id: "code-graphql", path: "./contrats/schema.graphqls" },
  { id: "code-proto", path: "./contrats/telemetrie.proto" }
];

function openContractSubtab(contractName) {
  document.querySelectorAll(".contract-tab-btn").forEach((b) => {
    b.classList.toggle("active", b.dataset.contract === contractName);
  });
  document.querySelectorAll(".contract-pane").forEach((p) => {
    p.classList.toggle("active", p.id === `contract-pane-${contractName}`);
  });
}

async function loadContractFiles() {
  if (contratsLoaded) return;
  await Promise.all(
    CONTRACT_FILES.map(async ({ id, path }) => {
      const el = document.getElementById(id);
      if (!el) return;
      try {
        const resp = await fetch(path);
        if (!resp.ok) throw new Error(`HTTP ${resp.status}`);
        el.textContent = await resp.text();
      } catch (err) {
        el.textContent = `Impossible de charger ${path} (${err.message})`;
      }
    })
  );
  contratsLoaded = true;
}

function initContratsSpace() {
  document.querySelectorAll(".contract-tab-btn").forEach((btn) => {
    if (!btn.dataset.bound) {
      btn.dataset.bound = "1";
      btn.addEventListener("click", () => openContractSubtab(btn.dataset.contract));
    }
  });

  document.querySelectorAll(".btn-copy-contract").forEach((btn) => {
    if (!btn.dataset.bound) {
      btn.dataset.bound = "1";
      btn.addEventListener("click", async () => {
        const target = document.getElementById(btn.dataset.target);
        if (!target) return;
        try {
          await navigator.clipboard.writeText(target.textContent);
          const old = btn.textContent;
          btn.textContent = "Copié !";
          setTimeout(() => { btn.textContent = old; }, 1500);
        } catch {
          btn.textContent = "Erreur copie";
        }
      });
    }
  });

  loadContractFiles();
}
