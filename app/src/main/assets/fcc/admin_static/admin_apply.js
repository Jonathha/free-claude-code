async function apply(providerId = null, customAction = null) {
  if (state.applying) return;
  if (state.restart) {
    await reconnectAfterRestart();
    return;
  }
  if (providerId && state.configRefreshRequired) return;
  const context = prepareApply(providerId, customAction);
  if (context) await executeApply(context);
}
