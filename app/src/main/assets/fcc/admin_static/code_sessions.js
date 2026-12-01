"use strict";
window.addEventListener("pagehide", deactivate);
function pauseCatalog() {
  clearTimeout(catalogRetryTimer);
  catalogRetryTimer = null;
  catalogAgain = false;
  ++catalogRequest;
  catalogController?.abort();
}
window.addEventListener("pagehide", pauseCatalog);
document.addEventListener("visibilitychange", () => {
  if (document.hidden) pauseCatalog();
  else void bootstrap();
});
window.CodeSessions = {
  setProviderNames(providers) {
    providerNames = new Map(providers.map((provider) => [provider.provider_id, provider.display_name]));
  },
  initialize(client) {
    api = client;
    root = document.getElementById("codeRoot");
    if (desiredPath) activate(desiredPath);
  },
  activate,
  deactivate,
  async refresh(status) {
    if (!api) return false;
    if (status?.startup) {
      if (catalogInstance !== status.instance_id) {
        catalogTarget = null;
        catalogVersion = null;
        ++catalogRequest;
      }
      catalogInstance = status.instance_id;
      if (!olderCatalog(status.startup)) catalogTarget = status.startup;
    }
    return bootstrap();
  },
};
document.addEventListener("pointerdown", (event) => {
  for (const combobox of modelComboboxes)
    if (combobox.isOpen && !combobox.element.contains(event.target))
      combobox.close();
});
