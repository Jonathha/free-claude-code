function prepareApply(providerId, customAction) {
  const values = changedValues(providerId ? byId("providerFields") : byId("adminViews"));
  const custom = providerId && state.customProvider;
  const action = customAction || (custom?.provider_id ? "update" : "create");
  if (!Object.keys(values).length && !(custom && action === "delete")) return null;
  if (providerId && action !== "delete") {
    let invalid = null;
    for (const editor of credentialEditors()) {
      const input = editor.validate();
      invalid ||= input;
      values[editor.field.key] = editor.payload();
    }
    if (invalid) {
      showMessage("Check the highlighted API key rows.", "error");
      invalid.focus();
      return null;
    }
  }
  let mutation = null;
  if (custom) {
    const selectedFormat = values.api_format || custom.api_format;
    if (selectedFormat !== "openai_chat") values.reasoning_history_format = "disabled";
    else if ("api_format" in values) values.reasoning_history_format = byId("field-reasoning_history_format").value;
    if ("model_ids" in values) values.model_ids = values.model_ids.split(/\r?\n/).map((id) => id.trim()).filter(Boolean);
    mutation = { action, values: action === "delete" ? {} : values };
    if (custom.provider_id) mutation.provider_id = custom.provider_id;
  }
  return { providerId, values, mutation, checkingKeys: credentialEditors().some((editor) => values[editor.field.key]?.entries.length), rejectedField: null, applied: false };
}