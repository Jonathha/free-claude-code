async function updateSettings(changes) { "use strict";
  const id = selected,
    record = records.get(id);
  if (!ready(record) || settingsPending) return;
  const revision = providerDraft?.revision ?? record.session.revision;
  providerDraft = null;
  settingsPending = true;
  notice = "";
  renderControls();
  try {
    const session = await codeSessionsApi(`${base}/sessions/${id}`, {
      method: "PATCH",
      body: JSON.stringify({
        expected_revision: revision,
        ...changes,
      }),
    });
    if (
      !deleted.has(id) &&
      session.revision > (records.get(id)?.session?.revision || 0)
    )
      get(id).session = session;
  } catch (error) {
    if (selected === id) {
      notice = error.message;
      try {
        await detail(id);
      } catch (failure) {
        restart(failure.message);
      }
    }
  } finally {
    if (selected === id) {
      settingsPending = false;
      render();
    }
  }
}

function selectionError(record) { "use strict";
  if (!record?.session) return "";
  if (providerDraft) return "Choose a model for the selected provider.";
  if (!catalogLoaded) return catalogPhase === "starting" ? "Models are loading…" : "Model list unavailable.";
  const model = catalog.find((model) => model.id === record.session.model);
  if (!model) return catalogProviders[record.session.provider_id] === "starting"
    ? "Models for the selected provider are loading…"
    : "Selected model is unavailable. Choose another model.";
  if (
    record.session.reasoning_effort &&
    !model.reasoning_efforts.includes(record.session.reasoning_effort)
  )
    return "Selected effort is unavailable. Choose another effort.";
  return "";
}

function selectionLoading(record) { "use strict";
  if (!catalogLoaded) return catalogPhase === "starting";
  return !!record?.session && !catalog.some((model) => model.id === record.session.model) &&
    catalogProviders[record.session.provider_id] === "starting";
}