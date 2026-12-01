ModelListEditor.prototype.keySelect = function(model, value, label) {
  const select = window.FccFormControls.configure(document.createElement("select"));
  select.setAttribute("aria-label", label);
  this.updateKeySelect(select, model, value);
  return select;
};
