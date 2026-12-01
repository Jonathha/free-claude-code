ModelListEditor.prototype.refreshKeyOptions = function() {
  this.updateKeySelect(this.addKey, this.addInput.value, Number(this.addKey.value));
  this.rowKeys.forEach(({ entry, select }) => this.updateKeySelect(select, entry.model, entry.api_key_number ?? 1));
};
