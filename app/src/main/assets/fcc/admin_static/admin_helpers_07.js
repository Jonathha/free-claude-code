function renderProviderDialogActions(provider) {
  if (state.customProvider) return;
  if (state.providerId !== provider.provider_id) return;
  const actions = byId("providerDialogActions");
  actions.replaceChildren();
  const oauth = provider.kind === "connected_account";
  if (!oauth && !provider.missing_configuration_keys.length) {
    const button = authButton(provider.kind === "local" ? "Test" : "Refresh models", (target) => testProvider(provider.provider_id, target), "secondary-button");
    button.dataset.startupProvider = provider.provider_id;
    if (state.providerChecks.get(provider.provider_id)?.status === "checking") {
      button.dataset.operationBusy = "true";
      button.disabled = true;
      button.textContent = "Checking...";
    }
    actions.appendChild(button);
  }
  const check = oauth ? null : providerCheckResult(provider.provider_id);
  renderProviderCheckMessage(byId("providerDialogCheck"), check);
  renderProviderCheckMessage(byId("providerDialogAvailability"), check?.availability);
  byId("saveProvider").hidden = !provider.settings_keys?.length;
  renderStartup();
}

function connectedAccountName(provider) {
  return provider.display_name || provider.provider_id;
}

function connectedAccountMeta(provider, status) {
  if (!status) return "Checking account status…";
  const providerName = connectedAccountName(provider);
  if (status.state === "connecting") {
    if (status.mode === "device" && status.user_code && status.verification_url) {
      return `Enter code ${status.user_code} at ${status.verification_url}`;
    }
    return status.message || "Finish signing in, then return to this page.";
  }
  if (status.connected) {
    return providerCheckResult(provider.provider_id)?.message || "Checking models…";
  }
  return status.message || `Connect your ${providerName} account to discover models.`;
}
