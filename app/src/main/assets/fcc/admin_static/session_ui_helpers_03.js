  function sessionUiModelControl(id, value, values, registry, onSelect) {
    const group = sessionUiNode("div", "session-control session-model-control"),
      label = sessionUiNode("label", "", "Model");
    label.htmlFor = id;
    const input = sessionUiNode("input", "session-model-input");
    input.id = id;
    input.type = "text";
    input.autocomplete = "off";
    input.value = value;
    input.setAttribute("aria-label", "Selected model");
    let committed = value,
      optionsSignature = JSON.stringify(values());
    const combobox = new window.FccModelCombobox(input, {
      listboxId: `${id}-options`,
      label: "model",
      values,
      registry,
      emptyMessage: () =>
        values().length ? "No matching models." : "No models available.",
      onSelect: (model) => {
        committed = model;
        onSelect(model);
      },
      onClose: () => {
        input.value = committed;
      },
    });
    group.append(label, combobox.element);
    return {
      group,
      input,
      combobox,
      update(model, disabled) {
        committed = model;
        if (!combobox.isOpen) input.value = model;
        input.disabled = disabled;
        combobox.toggle.disabled = disabled;
        if (disabled) combobox.close();
        const signature = JSON.stringify(values());
        if (combobox.isOpen && signature !== optionsSignature) {
          const active = combobox.visibleOptions[combobox.activeIndex]?.dataset.value;
          combobox.render(combobox.query);
          const index = combobox.visibleOptions.findIndex((option) => option.dataset.value === active);
          if (index >= 0) combobox.setActive(index, false);
        }
        optionsSignature = signature;
      },
    };
  }