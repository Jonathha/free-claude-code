async function refreshJetBrainsIntegration(retry = false, { background = false } = {}) {
  if (!background) integrationMessage("jetBrainsIntegrationMessage", "");
  const request = beginIntegrationCheck(jetBrainsIntegration);
  if (!request) return;
  renderJetBrainsIntegration();
  try {
    if (retry) await api(`${jetBrainsIntegrationPath}/refresh`, { method: "POST" });
    const result = await api(jetBrainsIntegrationPath);
    if (!currentIntegrationCheck(jetBrainsIntegration, request)) return;
    jetBrainsIntegration.connected = result.connected;
    jetBrainsIntegration.paths = result.paths;
    jetBrainsIntegration.update = result.update;
    if (result.update?.state === "failed") integrationMessage("jetBrainsIntegrationMessage", result.update.message, true);
    else if (byId("jetBrainsIntegrationMessage").classList.contains("error")) integrationMessage("jetBrainsIntegrationMessage", "");
  } catch (error) {
    if (!currentIntegrationCheck(jetBrainsIntegration, request)) return;
    jetBrainsIntegration.connected = null;
    jetBrainsIntegration.update = null;
    integrationMessage("jetBrainsIntegrationMessage", error.message, true);
  } finally {
    finishIntegrationCheck(jetBrainsIntegration, request, renderJetBrainsIntegration);
  }
}
