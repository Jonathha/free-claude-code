function renderJetBrainsIntegration() {
  const { connected, paths } = jetBrainsIntegration;
  const busy = jetBrainsIntegration.busy || integrationUpdating(jetBrainsIntegration, "jetbrains-acp");
  const action = connected ? "Disconnect" : "Connect";
  byId("openJetBrainsIntegration").textContent = busy ? "Loading…" : connected === null ? "Retry" : action;
  byId("openJetBrainsIntegration").disabled = busy;
  byId("openJetBrainsIntegration").setAttribute("aria-busy", String(busy));
  byId("confirmJetBrainsIntegration").textContent = busy ? "Saving…" : action;
  byId("confirmJetBrainsIntegration").disabled = busy || connected === null;
  byId("openJetBrainsIntegration").className = connected && !busy ? "danger-button" : "primary-button";
  byId("confirmJetBrainsIntegration").className = connected ? "danger-button" : "primary-button";
  byId("jetBrainsIntegrationDescription").textContent = connected
    ? "Remove the Claude Code (FCC) agent, including its custom settings. Finish any configuration edits first."
    : "Add Claude Code (FCC) using JetBrains' installed Claude Agent. Start that agent once before connecting, and finish any configuration edits.";
  const files = byId("jetBrainsIntegrationFiles");
  files.replaceChildren();
  if (paths) {
    const targets = [paths.acp_config];
    targets.forEach((path) => {
      const item = document.createElement("li");
      const code = document.createElement("code");
      code.textContent = path;
      item.appendChild(code);
      files.appendChild(item);
    });
  }
}

async function refreshJetBrainsIntegration(retry = false, { background = false }

function renderClaudeDesktopIntegration() {
  const { connected, paths, disconnectPending } = claudeDesktopIntegration;
  const busy = claudeDesktopIntegration.busy || integrationUpdating(claudeDesktopIntegration, "claude-desktop");
  const disconnect = disconnectPending || connected;
  const action = disconnectPending ? "Retry disconnect" : connected ? "Disconnect" : "Connect";
  byId("openClaudeDesktopIntegration").textContent = busy ? "Loading…" : connected === null && !disconnectPending ? "Retry" : action;
  byId("openClaudeDesktopIntegration").disabled = busy;
  byId("openClaudeDesktopIntegration").setAttribute("aria-busy", String(busy));
  byId("confirmClaudeDesktopIntegration").textContent = busy ? "Saving…" : action;
  byId("confirmClaudeDesktopIntegration").disabled = busy || (connected === null && !disconnectPending);
  byId("openClaudeDesktopIntegration").className = disconnect && !busy ? "danger-button" : "primary-button";
  byId("confirmClaudeDesktopIntegration").className = disconnect ? "danger-button" : "primary-button";
  byId("claudeDesktopIntegrationDescription").textContent = disconnectPending
    ? "Finish removing FCC's configuration. Fully quit Claude Desktop before retrying, then reopen it."
    : connected
    ? "Remove FCC's configuration and return to normal Claude sign-in. Fully quit Claude Desktop first, then reopen it."
    : "Set FCC as Claude Desktop's gateway. Fully quit Claude Desktop before connecting, then reopen it.";
  const files = byId("claudeDesktopIntegrationFiles");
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
