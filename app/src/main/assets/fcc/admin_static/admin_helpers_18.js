async function restoreSavedProvider(providerId, checks) {
  if (!connectedAccountDescriptor(providerId)) return;
  await openProviderDialog(providerId);
  showCredentialErrors(checks.map((check) => ({ ...check, message: `Key saved. ${check.message}` })));
  byId("providerMessage").textContent = "Saved. Some keys could not be verified.";
  byId("providerMessage").className = "message-area warn";
}

async function refreshLocalStatus(config) {
  const request = {
    providerIds: new Set(config.provider_status.filter((provider) =>
      provider.kind === "local" && provider.status === "configured",
    ).map((provider) => provider.provider_id)),
  };
  state.localStatusRequest = request;
  try {
    await Promise.all([...request.providerIds].map(async (providerId) => {
      try {
        const provider = await api(`/admin/api/providers/${providerId}/local-status`);
        if (state.localStatusRequest !== request || !request.providerIds.has(providerId)) return;
        if (provider.status === "missing_url") return;
        const diagnostics = [];
        if (provider.probe_path) diagnostics.push(`GET ${provider.probe_path}`);
        if (typeof provider.latency_ms === "number" && Number.isFinite(provider.latency_ms)) {
          diagnostics.push(`${provider.latency_ms} ms`);
        }
        const suffix = diagnostics.length ? ` (${diagnostics.join(", ")})` : "";
        if (provider.status === "reachable") {
          updateProviderCheckResult(providerId, "ok", `Reachable: ${provider.base_url}${suffix}`, "availability");
          return;
        }
        const detail = provider.message
          ? provider.message
          : provider.status_code
            ? `${provider.base_url} returned HTTP ${provider.status_code}`
            : "The local provider did not respond.";
        updateProviderCheckResult(providerId, "error", `Unavailable: ${detail}${suffix}`, "availability");
      } catch {
        if (state.localStatusRequest !== request || !request.providerIds.has(providerId)) return;
        updateProviderCheckResult(providerId, "error", "Availability check failed. Use Test to retry.", "availability");
      }
    }));
  } finally {
    if (state.localStatusRequest === request) state.localStatusRequest = null;
  }
}
