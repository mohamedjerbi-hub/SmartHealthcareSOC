// Point d'entrée principal : navigation et initialisation des espaces

function openTab(viewName) {
  const tabs = document.querySelectorAll(".tab-btn");
  const views = document.querySelectorAll(".view");

  tabs.forEach((t) => t.classList.toggle("active", t.dataset.view === viewName));
  views.forEach((v) => v.classList.toggle("active", v.id === `view-${viewName}`));

  if (viewName === "accueil" && typeof checkServicesStatus === "function") {
    checkServicesStatus();
  }
  if (viewName === "medecin") loadMedecinDashboard();
  if (viewName === "patient") {
    loadPatientRdv();
    loadPatientOrdonnances();
    if (typeof loadRestFormatPreview === "function") {
      loadRestFormatPreview(typeof restPreviewFormat !== "undefined" ? restPreviewFormat : "json");
    }
  }
  if (viewName === "workflow") loadWorkflowLogs();
  if (viewName === "contrats" && typeof initContratsSpace === "function") {
    initContratsSpace();
  }
}

document.addEventListener("DOMContentLoaded", () => {
  document.getElementById("gateway-label").textContent = API_BASE;

  document.querySelectorAll(".tab-btn").forEach((btn) => {
    btn.addEventListener("click", () => openTab(btn.dataset.view));
  });

  if (typeof initAccueilSpace === "function") initAccueilSpace();
  initLiveAlerts();
  initMedecinSpace();
  initPatientSpace();
  initAssuranceSpace();
  initWorkflowSpace();
  if (typeof initContratsSpace === "function") initContratsSpace();
});
