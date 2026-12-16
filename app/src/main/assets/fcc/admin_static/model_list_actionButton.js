ModelListEditor.prototype.actionButton = function(text, label, action = null) {
  const button = document.createElement("button");
  button.type = "button";
  button.className = "ghost-button model-list-action";
  button.textContent = text;
  button.setAttribute("aria-label", label);
  button.title = label;
  button.disabled = this.field.locked;
  if (action) button.addEventListener("click", action);
  return button;
};
