async function executeApply(context) {
  const { providerId, values, mutation, checkingKeys } = context;
  setApplying(true);
  showMessage(checkingKeys ? "Checking API keys…" : "Applying…");
  try {
    const result = await api("/admin/api/config/apply", {
      method: "POST",
      body: JSON.stringify(mutation ? { custom_provider: mutation } : { values }),
    });
    await handleApplySuccess(context, result);
  } catch (error) {
    if (providerId && (context.applied || error.status === 409 || !error.status || error.status >= 500)) state.configRefreshRequired = true;
    showMessage(context.applied ? `Applied, but could not reload settings: ${error.message}` : `Could not apply settings: ${error.message}`, "error");
    if (providerId && state.configRefreshRequired) byId("providerMessage").append(" Close and reopen this modal to load saved settings before saving again.");
  } finally {
    setApplying(false);
    restoreApplyFocus(context);
  }
}