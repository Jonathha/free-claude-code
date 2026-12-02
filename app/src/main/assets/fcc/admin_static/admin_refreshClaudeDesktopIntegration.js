async function refreshClaudeDesktopIntegration(retry = false, { background = false } = {}) {
  if (!background) integrationMessage("claudeDesktopIntegrationMessage", "");
  const request = beginIntegrationCheck(claudeDesktopIntegration);
  if (!request) return;
  renderClaudeDesktopIntegration();
  try {
    if (retry) await api(`${claudeDesktopIntegrationPath}/refresh`, { method: "POST" });
    const result = await api(claudeDesktopIntegrationPath);
    if (!currentIntegrationCheck(claudeDesktopIntegration, request)) return;
    claudeDesktopIntegration.connected = result.connected;
    claudeDesktopIntegration.disconnectPending = result.disconnect_pending;
    claudeDesktopIntegration.paths = result.paths;
    claudeDesktopIntegration.update = result.update;
    if (result.update?.state === "failed") integrationMessage("claudeDesktopIntegrationMessage", result.update.message, true);
    else if (byId("claudeDesktopIntegrationMessage").classList.contains("error")) integrationMessage("claudeDesktopIntegrationMessage", "");
  } catch (error) {
    if (!currentIntegrationCheck(claudeDesktopIntegration, request)) return;
    claudeDesktopIntegration.connected = null;
    claudeDesktopIntegration.disconnectPending = false;
    claudeDesktopIntegration.update = null;
    integrationMessage("claudeDesktopIntegrationMessage", error.message, true);
  } finally {
    finishIntegrationCheck(claudeDesktopIntegration, request, renderClaudeDesktopIntegration);
  }
}
