function createFieldLabel(field) {
  const label = document.createElement("label");
  label.htmlFor = `field-${field.key}`;
  const labelText = document.createElement("span");
  labelText.textContent = field.label;
  label.appendChild(labelText);
  const source = sourceText(field);
  if (source) {
    const sourceEl = document.createElement("span");
    sourceEl.className = "field-source";
    sourceEl.textContent = source;
    label.appendChild(sourceEl);
  }
  return label;
}

function renderApiKeyListField(field, wrapper, label) {
  label.id = `field-${field.key}-label`;
  label.removeAttribute("for");
  const editor = new window.FccApiKeyEditor(field, updateDirtyState);
  wrapper.append(label, editor.element);
  if (field.description) {
    const description = document.createElement("div");
    description.className = "field-description";
    description.textContent = field.description;
    wrapper.appendChild(description);
  }
  return wrapper;
}
