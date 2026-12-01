ModelListEditor.prototype.modelCombobox = function(value, suffix, label) {
  const input = window.FccFormControls.configure(document.createElement("input"));
  input.id = `field-${this.field.key}-${suffix}`;
  input.type = "text";
  input.autocomplete = "off";
  input.placeholder = "provider/model";
  input.disabled = this.field.locked;
  input.value = value;
  input.setAttribute("aria-label", label);
  return createModelCombobox(input, { ...this.field, key: `${this.field.key}-${suffix}`, label, type: "model" });
};
