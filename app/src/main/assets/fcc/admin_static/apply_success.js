async function handleApplySuccess(context, result) {
  const { providerId, mutation } = context;
  const checks = result.credential_checks || [];
  if (!result.applied) {
    context.rejectedField = showCredentialErrors(checks, result.credential_row_errors || []);
    showMessage(context.rejectedField ? "Not applied. Check the highlighted API keys." : (result.errors || []).join("; "), "error");
    return;
  }
  context.applied = true;
  const warningChecks = checks.filter((check) => check.status === "unverified");
  const warnings = warningChecks.map((check) =>
    `${state.fields.get(check.key)?.label || "API keys"}, Key ${check.index + 1}: Key saved. ${check.message}`
  );
  const savedProviderId = warnings.length && providerId && mutation?.action !== "delete" ? result.custom_provider_id || providerId : null;
  if (providerId && !savedProviderId) byId("providerDialog").close();
  const restart = result.restart || {};
  if (restart.required && restart.automatic) {
    if (providerId) byId("providerDialog").close();
    state.restart = { restart, warnings, providersOnly: !!providerId, providerId: savedProviderId, checks: warningChecks };
    await reconnectAfterRestart();
    return;
  }
  const pending = restart.required ? restart.fields || [] : result.pending_fields || [];
  await load({ providersOnly: !!providerId });
  if (savedProviderId) await restoreSavedProvider(savedProviderId, warningChecks);
  const message = pending.length ? `Applied. Restart fcc-server to use: ${pending.join(", ")}` : "Applied";
  showMessage([message, ...warnings].join("\n"), warnings.length ? "warn" : "ok");
  if (savedProviderId) {
    byId("providerMessage").textContent = `Saved${pending.length ? ". Restart required" : ""}. Some keys could not be verified.`;
    byId("providerMessage").className = "message-area warn";
  }
}