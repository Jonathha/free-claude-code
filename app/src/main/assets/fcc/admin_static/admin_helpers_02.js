async function refreshStartup() {
  if (!state.config || document.hidden || state.restart) return;
  if (state.startupRequest) { state.startupAgain = true; return; }
  clearTimeout(state.startupTimer);
  state.startupTimer = null;
  const request = { controller: new AbortController(), config: state.config };
  state.startupRequest = request;
  let pending = false;
  try {
    const result = await api("/admin/api/status", { signal: request.controller.signal });
    if (state.startupRequest !== request || state.config !== request.config) return;
    const previous = state.startup;
    const current = result.startup;
    if (!current) return;
    if (previous?.instance_id === result.instance_id && (
      current.generation_id < previous.startup.generation_id ||
      (current.generation_id === previous.startup.generation_id &&
       current.catalog_revision < previous.startup.catalog_revision)
    )) return;
    state.startup = result;
    renderStartup();
    refreshIntegrationUpdates(
      previous?.instance_id === result.instance_id ? previous.startup.integrations : null,
      current.integrations,
    );
    const changed = !previous || previous.instance_id !== result.instance_id ||
      JSON.stringify(previous.startup) !== JSON.stringify(current);
    if (changed) void hydrateModelOptions();
    if (changed) void window.CodeSessions?.refresh(result);
    pending = current.catalog === "starting" || current.catalog_file === "starting" ||
      current.code?.state === "starting" || current.messaging?.state === "starting" ||
      Object.values(current.integrations || {}).some((update) => update.state === "starting") ||
      Object.values(current.providers || {}).includes("starting");
  } catch (error) {
    if (error.name !== "AbortError") pending = true;
  } finally {
    if (state.startupRequest === request) {
      state.startupRequest = null;
      if ((pending || state.startupAgain) && !document.hidden) state.startupTimer = setTimeout(refreshStartup, 500);
      state.startupAgain = false;
    }
  }
}

async function load({ providersOnly = false }
