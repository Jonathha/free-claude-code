function renderField(field) {
  const wrapper = document.createElement("div");
  wrapper.className = `field${field.advanced ? " advanced-field" : ""}`;
  wrapper.dataset.key = field.key;
  const label = createFieldLabel(field);
  if (field.type === "api_key_list") return renderApiKeyListField(field, wrapper, label);
  const input = configureFieldInput(field);
  const control = createFieldControl(field, input, label);
  wrapper.append(label, control);
  appendFieldExtras(field, wrapper, input);
  return wrapper;
}
