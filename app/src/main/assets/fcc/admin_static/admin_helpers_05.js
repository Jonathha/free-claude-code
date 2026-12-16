async function openProviderDialog(providerId) {
  if (!await refreshProviderConfig()) return;
  if (connectedAccountDescriptor(providerId)?.kind === "custom") return openCustomProviderDialog(providerId);
  state.customProvider = null;
  state.providerId = providerId;
  const provider = connectedAccountDescriptor(providerId);
  byId("providerDialogTitle").textContent = connectedAccountName(provider);
  byId("providerMessage").textContent = "";
  const fields = byId("providerFields");
  fields.replaceChildren();
  (provider.settings_keys || []).forEach((key) => {
    const field = state.fields.get(key);
    const wrapper = renderField(field);
    const shared = state.config.provider_status.filter((other) =>
      other.provider_id !== providerId && other.settings_keys?.includes(key),
    );
    if (shared.length) {
      const note = document.createElement("div");
      note.className = "field-description";
      note.textContent = `Shared with ${shared.map(connectedAccountName).join(", ")}.`;
      wrapper.appendChild(note);
    }
    fields.appendChild(wrapper);
  });
  renderProviderDialogActions(provider);
  updateDirtyState();
  if (!byId("providerDialog").open) byId("providerDialog").showModal();
  const missing = provider.missing_configuration_keys?.[0];
  const target = missing ? byId(`field-${missing}`) : null;
  const first = target?.dataset.fieldType === "api_key_list"
    ? target.closest(".api-key-editor").querySelector("input:not([type=hidden]):not(:disabled), button:not(:disabled)")
    : target || fields.querySelector("input:not([type=hidden]):not(:disabled), select:not(:disabled), textarea:not(:disabled), button:not(:disabled)");
  first?.focus();
}
