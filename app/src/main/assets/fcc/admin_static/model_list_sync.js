ModelListEditor.prototype.sync = function() {
  this.input.value = this.values.length ? JSON.stringify(this.values) : "";
  this.input.dataset.remove = "false";
  this.input.dispatchEvent(new Event("input", { bubbles: true }));
};
