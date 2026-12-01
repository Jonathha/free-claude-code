function renderSessionSelectors(record, sessionDisabled) {
  "use strict";
const disabled = sessionDisabled || !catalogLoaded || !catalog.length;
    const provider =
  providerDraft?.provider || record?.session?.provider_id || "";
    if (modelControl.group.dataset.provider !== provider) {
  modelControl.combobox.close();
  modelControl.group.dataset.provider = provider;
    }
    const providers = [...new Set(catalog.map((model) => model.provider_id))];
    if (provider && !providers.includes(provider)) providers.push(provider);
    providerControl.update(
  providers.map((value) => [value, providerNames.get(value) || value]),
  provider,
    );
    providerControl.select.disabled = disabled;
    modelControl.update(
  providerDraft ? "" : record?.session?.model_name || "",
  disabled,
    );
    modelControl.input.placeholder = "Choose a model";
    harnessControl.update(
  harnesses.map((harness) => [harness.id, harness.name]),
  record?.session?.harness || "codex",
    );
    harnessControl.select.disabled = true;
    modeControl.select.value = record?.session?.mode || "config";
    modeControl.select.disabled = sessionDisabled;
    const model = catalog.find((model) => model.id === record?.session?.model),
  effort =
    record?.session?.reasoning_effort ||
    model?.default_reasoning_effort ||
    "off";
    const options = ["off", "low", "medium", "high", "xhigh", "max"].map(
  (value) => [value, value],
    );
    reasoningControl.update(options, effort);
    for (const option of reasoningControl.select.options)
  option.disabled = !model?.reasoning_efforts.includes(option.value);
    reasoningControl.select.disabled = disabled || !model;
}