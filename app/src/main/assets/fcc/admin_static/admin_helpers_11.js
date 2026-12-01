function connectedAccountDescriptor(providerId) {
  return state.config.provider_status.find(
    (provider) => provider.provider_id === providerId,
  );
}

async function copyDeviceCode(code) {
  try {
    await navigator.clipboard.writeText(code);
    showMessage("Device code copied.");
  } catch {
    showMessage(`Copy this device code: ${code}`);
  }
}

function modelCountMessage(count) {
  return `${count} model${count === 1 ? "" : "s"} available`;
}

function providerCheckResult(providerId) {
  const check = state.providerChecks.get(providerId);
  // An explicit check takes precedence over background discovery and reachability.
  if (check?.source === "manual") return check;
  const discovery = state.startup?.startup?.providers?.[providerId];
  let result;
  if (discovery === "starting") {
    result = { status: "checking", message: "Checking models…" };
  } else if (discovery === "failed") {
    result = { status: "error", message: state.startup.startup.provider_errors?.[providerId] || "Could not load models. Check the provider's settings and retry." };
  } else if (discovery === "ready") {
    result = { status: "ok", message: modelCountMessage(state.startup.cached_models[providerId]?.length || 0) };
  } else if (discovery === "unavailable") {
    return {
      status: "",
      message: "Local server unavailable",
      availability: check ? { ...check, status: "" } : undefined,
    };
  }
  // Model discovery and endpoint reachability are separate observations.
  return result ? { ...result, availability: check } : check;
}

function updateProviderCheckResult(providerId, status, message, source = "manual") {
  state.providerChecks.set(providerId, { status, message, source });
  renderProviderCheckResult(providerId);
}

function renderProviderCheckMessage(element, check) {
  for (const status of ["ok", "error", "checking"]) {
    element.classList.toggle(status, check?.status === status);
  }
  element.textContent = check?.message || "";
  element.hidden = !check?.message;
}
