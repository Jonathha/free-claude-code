function buildSessionProviderModelControls(id, record) {
  "use strict";
providerControl = UI.selectControl(
    "codeProvider",
    "Provider",
    [],
    "",
    (provider) => {
      const current = records.get(selected);
      modelControl.combobox.close();
      providerDraft =
        provider === current.session.provider_id
          ? null
          : {
              id: selected,
              revision: current.session.revision,
              provider,
            };
      renderControls();
    },
  );
  modelControl = UI.modelControl(
    "codeModel",
    record.session?.model_name || "",
    () =>
      catalog
        .filter(
          (model) =>
            model.provider_id ===
            (providerDraft?.provider ||
              records.get(selected)?.session?.provider_id),
        )
        .map((model) => model.model_name),
    modelComboboxes,
    (name) => {
      const provider =
        providerDraft?.provider ||
        records.get(selected)?.session?.provider_id;
      const model = catalog.find(
        (model) =>
          model.provider_id === provider && model.model_name === name,
      );
      if (model) void updateSettings({ model: model.id });
    },
  );
}