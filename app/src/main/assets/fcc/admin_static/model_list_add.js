ModelListEditor.prototype.add = function() {
  const value = this.addInput.value.trim();
  if (!value) {
    showMessage("Enter a full provider/model fallback.", "error");
    return;
  }
  const apiKeyNumber = Number(this.addKey.value);
  if (this.values.some((entry) => entry.model === value && (entry.api_key_number ?? 1) === apiKeyNumber)) {
    showMessage("That model and API key are already in the fallback list.", "error");
    return;
  }
  this.values.push({ model: value, reasoning: this.addEffort.value, api_key_number: apiKeyNumber });
  this.addInput.value = "";
  this.addEffort.value = "inherit";
  this.addProviderId = "";
  this.updateKeySelect(this.addKey, "", 1);
  showMessage("");
  this.sync();
  this.renderRows();
};
