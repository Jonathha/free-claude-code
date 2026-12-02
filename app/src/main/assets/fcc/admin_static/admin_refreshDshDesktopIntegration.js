async function refreshDshDesktopIntegration(retry = false, { background = false } = {}) {
  if (!background) integrationMessage("dshDesktopIntegrationMessage", "");
  const request = beginIntegrationCheck(dshDesktopIntegration);
  if (!request) return;
  renderDshDesktopIntegration();
  try {
    if (retry) await api(`${dshDesktopIntegrationPath}/refresh`, { method: "POST" });
    const result = await api(dshDesktopIntegrationPath);
    if (!currentIntegrationCheck(dshDesktopIntegration, request)) return;
    applyDshDesktopStatus(result);
    if (result.update?.state === "failed") integrationMessage("dshDesktopIntegrationMessage", result.update.message, true);
    else if (byId("dshDesktopIntegrationMessage").classList.contains("error")) integrationMessage("dshDesktopIntegrationMessage", "");
  } catch (error) {
    if (!currentIntegrationCheck(dshDesktopIntegration, request)) return;
    integrationMessage("dshDesktopIntegrationMessage", error.message, true);
  } finally {
    finishIntegrationCheck(dshDesktopIntegration, request, renderDshDesktopIntegration);
  }
}
