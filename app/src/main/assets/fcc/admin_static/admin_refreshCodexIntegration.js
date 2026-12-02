async function refreshCodexIntegration(retry = false, { background = false } = {}) {
  if (!background) integrationMessage("codexIntegrationMessage", "");
  const request = beginIntegrationCheck(codexIntegration);
  if (!request) return;
  renderCodexIntegration();
  try {
    if (retry) await api(`${codexIntegrationPath}/refresh`, { method: "POST" });
    const result = await api(codexIntegrationPath);
    if (!currentIntegrationCheck(codexIntegration, request)) return;
    codexIntegration.connected = result.connected;
    codexIntegration.paths = result.paths;
    codexIntegration.update = result.update;
    if (result.update?.state === "failed") integrationMessage("codexIntegrationMessage", result.update.message, true);
    else if (byId("codexIntegrationMessage").classList.contains("error")) integrationMessage("codexIntegrationMessage", "");
  } catch (error) {
    if (!currentIntegrationCheck(codexIntegration, request)) return;
    codexIntegration.connected = null;
    codexIntegration.update = null;
    integrationMessage("codexIntegrationMessage", error.message, true);
  } finally {
    finishIntegrationCheck(codexIntegration, request, renderCodexIntegration);
  }
}
