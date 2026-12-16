ModelListEditor.prototype.effortSelect = function(value, label) {
  const select = window.FccFormControls.configure(document.createElement("select"));
  this.field.options.forEach((item) => select.appendChild(option(item.value, item.label)));
  select.value = value;
  select.disabled = this.field.locked;
  select.setAttribute("aria-label", label);
  return select;
};
