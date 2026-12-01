function finishIntegrationCheck(integration, request, render) {
  if (integration.checkRequest !== request) return;
  integration.checkRequest = null;
  integration.busy = false;
  render();
  if (request.config === state.config && integration.update?.state === "starting") void refreshStartup();
}

function refreshIntegrationUpdates(previous, current) {
  if (state.activeView !== "integrations") return;
  for (const [id, integration, refresh, messageId, message] of [
    ["vscode-chat", vscodeChatIntegration, refreshVSCodeChatIntegration, "vscodeChatIntegrationMessage", "Models updated in VS Code."],
    ["claude-vscode", claudeIntegration, refreshClaudeIntegration, "claudeIntegrationMessage", "Settings updated. Reload VS Code."],
    ["jetbrains-acp", jetBrainsIntegration, refreshJetBrainsIntegration, "jetBrainsIntegrationMessage", "Settings updated. Reopen JetBrains and start a new chat."],
    ["codex", codexIntegration, refreshCodexIntegration, "codexIntegrationMessage", "Settings updated. Restart Codex."],
    ["claude-desktop", claudeDesktopIntegration, refreshClaudeDesktopIntegration, "claudeDesktopIntegrationMessage", "Settings updated. Reopen Claude Desktop."],
    ["dsh-desktop", dshDesktopIntegration, refreshDshDesktopIntegration, "dshDesktopIntegrationMessage", "DSH Desktop configuration updated."],
  ]) {
    const phase = current?.[id]?.state;
    // Successful actions clear update metadata, not the last observed state.
    const observedPhase = integration.update?.state ?? previous?.[id]?.state;
    // Polling can miss a short update. Reconcile state independently of notices.
    if (phase && phase !== "starting" && (
      previous?.[id]?.state === "starting" || observedPhase !== phase
    )) {
      if (integration.busy) state.startupAgain = true;
      else void refresh(false, { background: true });
    }
    if (previous?.[id]?.state === "starting" && phase === "ready" && current[id].changed === true) {
      integrationMessage(messageId, message);
    }
  }
}

function renderClaudeIntegration() {
  const { connected, paths } = claudeIntegration;
  const busy = claudeIntegration.busy || integrationUpdating(claudeIntegration, "claude-vscode");
  const action = connected ? "Disconnect" : "Connect";
  byId("openClaudeIntegration").textContent = busy ? "Loading…" : connected === null ? "Retry" : action;
  byId("openClaudeIntegration").disabled = busy;
  byId("openClaudeIntegration").setAttribute("aria-busy", String(busy));
  byId("confirmClaudeIntegration").textContent = busy ? "Saving…" : action;
  byId("confirmClaudeIntegration").disabled = busy || connected === null;
  byId("openClaudeIntegration").className = connected && !busy ? "danger-button" : "primary-button";
  byId("confirmClaudeIntegration").className = connected ? "danger-button" : "primary-button";
  byId("claudeIntegrationDescription").textContent = connected
    ? "Remove FCC's VS Code settings."
    : "Will set FCC's URL and token, enable model discovery, skip VS Code login, and complete Claude onboarding.";
  const files = byId("claudeIntegrationFiles");
  files.replaceChildren();
  if (paths) {
    const targets = connected ? [paths.vscode_settings] : [paths.vscode_settings, paths.claude_state];
    targets.forEach((path) => {
      const item = document.createElement("li");
      const code = document.createElement("code");
      code.textContent = path;
      item.appendChild(code);
      files.appendChild(item);
    });
  }
}
