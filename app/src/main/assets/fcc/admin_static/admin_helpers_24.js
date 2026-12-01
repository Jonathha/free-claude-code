function renderCodexIntegration() {
  const { connected, paths } = codexIntegration;
  const initializing = connected === false && state.startup?.startup?.catalog_file === "starting";
  const unavailable = connected === false && state.startup?.startup?.catalog_file === "failed";
  const busy = codexIntegration.busy || initializing || integrationUpdating(codexIntegration, "codex");
  const catalogError = "Could not prepare the Codex model catalog. Refresh models to retry.";
  if (unavailable) integrationMessage("codexIntegrationMessage", catalogError, true);
  else if (byId("codexIntegrationMessage").textContent === catalogError) integrationMessage("codexIntegrationMessage", "");
  const action = connected ? "Disconnect" : "Connect";
  byId("openCodexIntegration").textContent = busy ? "Loading…" : connected === null ? "Retry" : action;
  byId("openCodexIntegration").disabled = busy;
  byId("openCodexIntegration").setAttribute("aria-busy", String(busy));
  byId("confirmCodexIntegration").textContent = busy ? "Saving…" : action;
  byId("confirmCodexIntegration").disabled = busy || connected === null || unavailable;
  byId("openCodexIntegration").className = connected && !busy ? "danger-button" : "primary-button";
  byId("confirmCodexIntegration").className = connected ? "danger-button" : "primary-button";
  byId("codexIntegrationDescription").textContent = connected
    ? "Remove FCC's Codex configuration. Other settings stay unchanged."
    : "Configure Codex to use FCC. Your selected model stays unchanged.";
  const files = byId("codexIntegrationFiles");
  files.replaceChildren();
  if (paths) {
    const targets = [paths.codex_config];
    targets.forEach((path) => {
      const item = document.createElement("li");
      const code = document.createElement("code");
      code.textContent = path;
      item.appendChild(code);
      files.appendChild(item);
    });
  }
}

async function refreshCodexIntegration(retry = false, { background = false }
