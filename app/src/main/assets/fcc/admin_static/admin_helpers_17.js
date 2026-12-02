async function reconnectAfterRestart() {
  clearTimeout(state.startupTimer);
  state.startupTimer = null;
  state.startupRequest?.controller.abort();
  state.startupRequest = null;
  state.startupAgain = false;
  const { restart, warnings, providersOnly, providerId, checks } = state.restart;
  const target = new URL(restart.admin_url || "/admin", window.location.href);
  setApplying(true);
  showMessage(["Applied. Reconnecting to the server…", ...warnings].join("\n"), warnings.length ? "warn" : "ok");
  try {
    await waitForRestart(restart, target);
    if (target.origin !== window.location.origin) {
      // Carry only the safe warning text across an address change, never edits.
      target.hash = new URLSearchParams({ "fcc-applied": JSON.stringify(warnings), ...(providerId ? { "fcc-provider": providerId, "fcc-checks": JSON.stringify(checks) } : {}) }).toString();
      window.location.replace(target.href);
      return;
    }
    await load({ providersOnly });
    state.restart = null;
    void refreshStartup();
    showMessage(["Applied", ...warnings].join("\n"), warnings.length ? "warn" : "ok");
    if (providerId) await restoreSavedProvider(providerId, checks);
  } catch (error) {
    state.configRefreshRequired = true;
    showMessage([`Settings were saved. ${error.message} Use Reconnect to try again.`, ...warnings].join("\n"), "warn");
    appendAdminLink(target);
  } finally {
    setApplying(false);
  }
}

async function showRestartNotice() {
  const url = new URL(window.location.href);
  const fragment = new URLSearchParams(url.hash.slice(1));
  const notice = fragment.get("fcc-applied");
  if (notice === null) return;
  fragment.delete("fcc-applied");
  const providerId = fragment.get("fcc-provider");
  const checks = fragment.get("fcc-checks");
  fragment.delete("fcc-provider");
  fragment.delete("fcc-checks");
  url.hash = fragment.toString();
  window.history.replaceState(window.history.state, "", url);
  try {
    const warnings = JSON.parse(notice);
    if (Array.isArray(warnings) && warnings.every((warning) => typeof warning === "string")) {
      showMessage(["Applied", ...warnings].join("\n"), warnings.length ? "warn" : "ok");
      if (providerId && checks) {
        const parsed = JSON.parse(checks);
        if (Array.isArray(parsed) && parsed.every((check) => check && typeof check.key === "string" && Number.isInteger(check.index) && typeof check.message === "string" && check.status === "unverified")) await restoreSavedProvider(providerId, parsed);
      }
    }
  } catch {
    // A malformed navigation notice must not prevent normal Admin use.
  }
}
