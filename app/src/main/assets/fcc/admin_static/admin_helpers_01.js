async function api(path, options = {}

function startupButton(button, loading) {
  if (button.dataset.operationBusy) return;
  button.disabled = loading;
  button.classList.toggle("startup-busy", loading);
  button.setAttribute("aria-busy", String(loading));
}

function renderStartup() {
  const startup = state.startup?.startup;
  const message = byId("startupMessage");
  if (message) {
    const messaging = startup?.messaging;
    const visible = state.activeView === "messaging" && (["starting", "failed"].includes(messaging?.state) || Boolean(messaging?.warning));
    message.hidden = !visible;
    message.classList.toggle("startup-spinner", visible && messaging.state === "starting");
    message.classList.toggle("error", messaging?.state === "failed");
    message.textContent = messaging?.state === "failed" ? messaging.message || "Messaging could not start." : messaging?.warning || "";
    message.setAttribute("aria-label", messaging?.state === "starting" ? "Messaging is starting" : "Messaging status");
  }
  if (!startup) return;
  document.querySelectorAll("[data-startup-provider]").forEach((button) => {
    startupButton(button, startup.providers?.[button.dataset.startupProvider] === "starting");
  });
  document.querySelectorAll("[data-startup-catalog]").forEach((button) => {
    startupButton(button, Object.values(startup.providers || {}).includes("starting"));
  });
  state.config.provider_status.forEach((provider) => {
    renderProviderCheckResult(provider.provider_id);
  });
  renderClaudeIntegration();
  renderVSCodeChatIntegration();
  renderJetBrainsIntegration();
  renderCodexIntegration();
  renderClaudeDesktopIntegration();
  renderDshDesktopIntegration();
}
