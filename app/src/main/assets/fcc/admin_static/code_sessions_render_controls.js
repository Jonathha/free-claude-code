function renderControls() {
  "use strict";
  if (!selected || !root?.querySelector("#codeComposer")) return;
  const record = records.get(selected);
  const isBusy = busy(record);
  const input = root.querySelector("#codeComposer");
  renderContextUsage(record);
  if (providerDraft && (providerDraft.id !== selected || providerDraft.revision !== record?.session?.revision || isBusy || pending(record))) {
    providerDraft = null;
    modelControl.combobox.close();
  }
  const sessionDisabled = renderSessionActions(record, isBusy, input);
  renderSessionSelectors(record, sessionDisabled);
  renderPromptStates(record);
  UI.resizeComposer(input);
}