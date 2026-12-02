async function refreshClaudeIntegration(retry = false, { background = false } = {}) {
  if (!background) integrationMessage("claudeIntegrationMessage", "");
  const request = beginIntegrationCheck(claudeIntegration);
  if (!request) return;
  renderClaudeIntegration();
  try {
    if (retry) await api(`${claudeIntegrationPath}/refresh`, { method: "POST" });
    const result = await api(claudeIntegrationPath);
    if (!currentIntegrationCheck(claudeIntegration, request)) return;
    claudeIntegration.connected = result.connected;
    claudeIntegration.paths = result.paths;
    claudeIntegration.update = result.update;
    if (result.update?.state === "failed") integrationMessage("claudeIntegrationMessage", result.update.message, true);
    else if (byId("claudeIntegrationMessage").classList.contains("error")) integrationMessage("claudeIntegrationMessage", "");
  } catch (error) {
    if (!currentIntegrationCheck(claudeIntegration, request)) return;
    claudeIntegration.connected = null;
    claudeIntegration.update = null;
    integrationMessage("claudeIntegrationMessage", error.message, true);
  } finally {
    finishIntegrationCheck(claudeIntegration, request, renderClaudeIntegration);
  }
}
