async function openCustomProviderDialog(providerId = null) {
  if (!await refreshProviderConfig()) return;
  const provider = state.config.custom_providers.find((item) => item.provider_id === providerId) || {
    display_name: "", base_url: "", api_keys: { revision: null, entries: [] }, api_format: "openai_chat", reasoning_format: "provider_default", reasoning_history_format: "reasoning_content", model_ids: [],
  };
  state.providerId = providerId || "__custom_new__";
  state.customProvider = provider;
  byId("providerDialogTitle").textContent = providerId ? provider.display_name : "Add provider";
  byId("providerMessage").textContent = "";
  byId("providerDialogCheck").hidden = true;
  renderProviderCheckMessage(byId("providerDialogAvailability"), null);
  const fields = byId("providerFields");
  fields.replaceChildren();
  const formats = (state.config.custom_reasoning_formats || {})[provider.api_format] || ["provider_default"];
  const definitions = [
    ["display_name", "Name", "string", [], ""],
    ["base_url", "Base URL", "string", [], "Include the API path, for example https://gateway.example/v1."],
    ["api_keys", "API keys", "api_key_list", [], "Key 1 is used. Leave the list empty for endpoints that do not require a key."],
    ["api_format", "API format", "select", [["openai_chat", "Chat Completions"], ["openai_responses", "Responses"], ["anthropic_messages", "Anthropic Messages"]], "Select the API exposed by your endpoint."],
    ["reasoning_format", "Reasoning format", "select", formats.map((value) => [value, CUSTOM_LABELS[value]]), "How FCC sends reasoning controls. Provider default leaves computation to the upstream."],
    ["reasoning_history_format", "Reasoning history format", "select", [["reasoning_content", "reasoning_content"], ["reasoning", "reasoning"]], "How previous reasoning is sent to a Chat Completions endpoint."],
    ["model_ids", "Model IDs", "textarea", [], "Optional, one upstream model ID per line. Leave empty to discover models automatically."],
  ];
  for (const [key, label, type, options, description] of definitions) {
    fields.appendChild(renderField({ key, label, type, options: options.map(([value, label]) => ({value, label})), description,
      value: key === "model_ids" ? provider.model_ids.join("\n") : key === "reasoning_history_format" && provider.api_format !== "openai_chat" ? "reasoning_content" : provider[key], nullable: key === "api_keys", secret: key === "api_keys",
      configured: key === "api_keys" && !!provider.api_keys?.entries.length, locked: !!state.config.custom_providers_locked, source: state.config.custom_providers_locked ? "process" : "managed_env" }));
  }
  const format = byId("field-api_format");
  const reasoning = byId("field-reasoning_format");
  const history = byId("field-reasoning_history_format");
  history.closest(".field").hidden = format.value !== "openai_chat";
  format.addEventListener("change", () => {
    const allowed = state.config.custom_reasoning_formats[format.value];
    const previous = reasoning.value;
    reasoning.replaceChildren(...allowed.map((value) => option(value, CUSTOM_LABELS[value])));
    reasoning.value = allowed.includes(previous) ? previous : "provider_default";
    history.closest(".field").hidden = format.value !== "openai_chat";
    updateDirtyState();
  });
  const actions = byId("providerDialogActions");
  actions.replaceChildren();
  if (providerId && !state.config.custom_providers_locked) {
    if (!provider.model_ids.length) actions.appendChild(authButton("Refresh models", (button) => testProvider(providerId, button), "secondary-button"));
    actions.appendChild(authButton("Remove provider", () => apply(providerId, "delete"), "danger-button"));
    const modelConfig = document.createElement("a");
    modelConfig.href = "/admin/model_config";
    modelConfig.textContent = "Model Config";
    modelConfig.addEventListener("click", (event) => { event.preventDefault(); byId("providerDialog").close(); navigateToView("model_config"); });
    actions.appendChild(modelConfig);
  }
  byId("saveProvider").hidden = false;
  updateDirtyState();
  if (!byId("providerDialog").open) byId("providerDialog").showModal();
  byId("field-display_name").focus();
}
