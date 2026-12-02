ModelListEditor.prototype.keyCount = function(model) {
  const providerId = this.providerId(model);
  const custom = state.config.custom_providers.find((provider) => provider.provider_id === providerId);
  if (custom) return custom.api_keys.entries.length;
  const provider = state.config.provider_status.find((item) => item.provider_id === providerId);
  const credential = provider?.settings_keys.map((key) => state.fields.get(key)).find((field) => field?.type === "api_key_list");
  return credential ? credential.value.entries.length : null;
};
