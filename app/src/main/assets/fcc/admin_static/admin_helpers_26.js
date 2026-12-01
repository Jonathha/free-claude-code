async function refreshClaudeDesktopIntegration(retry = false, { background = false }

function applyDshDesktopStatus(result) {
  dshDesktopIntegration.connected = result.connected;
  dshDesktopIntegration.paths = result.paths ?? dshDesktopIntegration.paths;
  dshDesktopIntegration.update = result.update ?? null;
}

function renderDshDesktopIntegration() {
  const { connected, paths } = dshDesktopIntegration;
  const updating = integrationUpdating(dshDesktopIntegration, "dsh-desktop");
  const busy = dshDesktopIntegration.busy || (updating && !connected);
  byId("retryDshDesktopIntegration").hidden = dshDesktopIntegration.update?.state !== "failed";
  byId("retryDshDesktopIntegration").disabled = busy || updating;
  const action = connected === null ? "Retry" : connected ? "Disconnect" : "Connect";
  byId("openDshDesktopIntegration").textContent = busy ? "Loading…" : action;
  byId("openDshDesktopIntegration").disabled = busy;
  byId("openDshDesktopIntegration").setAttribute("aria-busy", String(busy));
  byId("confirmDshDesktopIntegration").textContent = busy ? "Saving…" : action;
  byId("confirmDshDesktopIntegration").disabled = busy || connected === null;
  byId("openDshDesktopIntegration").className = connected && !busy ? "danger-button" : "primary-button";
  byId("confirmDshDesktopIntegration").className = connected ? "danger-button" : "primary-button";
  byId("dshDesktopIntegrationDescription").textContent = connected
    ? "Remove FCC's Desktop connection. Existing FCC sessions need another model selected to continue."
    : "Install and open DSH Desktop once, then connect FCC as the default for new sessions.";
  const files = byId("dshDesktopIntegrationFiles");
  files.replaceChildren();
  if (paths) {
    const targets = Object.values(paths);
    targets.forEach((path) => {
      const item = document.createElement("li");
      const code = document.createElement("code");
      code.textContent = path;
      item.appendChild(code);
      files.appendChild(item);
    });
  }
}

async function refreshDshDesktopIntegration(retry = false, { background = false }
