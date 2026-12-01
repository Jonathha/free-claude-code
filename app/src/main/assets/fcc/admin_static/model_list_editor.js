function ModelListEditor(input, field) {
  this.input = input;
  this.field = field;
  this.values = input.value ? JSON.parse(input.value) : [];
  this.inputId = `field-${field.key}-add`;
  this.rowComboboxes = [];
  this.rowKeys = [];
  this.draggedEntry = null;
  this.element = document.createElement("div");
  this.element.className = "model-list-editor";
  this.element.modelListEditor = this;
  const addRow = document.createElement("div");
  addRow.className = "model-list-add";
  const addCombobox = this.modelCombobox("", "add", "New fallback model");
  this.addInput = addCombobox.input;
  this.addEffort = this.effortSelect("inherit", "Fallback reasoning effort");
  this.addEffort.id = `field-${field.key}-effort`;
  this.addKey = this.keySelect("", 1, "Fallback API key");
  this.addProviderId = "";
  const updateAddModel = () => {
    const providerId = this.providerId(this.addInput.value);
    this.updateKeySelect(this.addKey, this.addInput.value, providerId === this.addProviderId ? Number(this.addKey.value) : 1);
    this.addProviderId = providerId;
  };
  this.addInput.addEventListener("input", updateAddModel);
  this.addInput.addEventListener("change", updateAddModel);
  this.addButton = this.actionButton("", "Add fallback", () => this.add());
  this.addButton.className = "secondary-button model-list-action";
  this.addButton.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" aria-hidden="true"><path d="M12 6v12M6 12h12" stroke-linecap="round"/></svg>';
  addRow.append(addCombobox.element, this.addEffort, this.addKey, this.addButton);
  this.rows = document.createElement("div");
  this.rows.className = "model-list-rows";
  this.rows.addEventListener("dragover", (event) => {
    if (!this.draggedEntry || this.field.locked) return;
    event.preventDefault();
    this.clearDropIndicators();
    const insertion = this.dropInsertion(event);
    if (this.dropDestination(insertion) === this.values.indexOf(this.draggedEntry)) {
      event.dataTransfer.dropEffect = "none";
      return;
    }
    event.dataTransfer.dropEffect = "move";
    const next = this.rows.children[insertion];
    const marker = next || this.rows.lastElementChild;
    marker.dataset.dropPosition = next ? "before" : "after";
  });
  this.rows.addEventListener("dragleave", (event) => {
    if (!this.rows.contains(event.relatedTarget)) this.clearDropIndicators();
  });
  this.rows.addEventListener("drop", (event) => {
    if (!this.draggedEntry || this.field.locked) return;
    event.preventDefault();
    const moved = this.draggedEntry;
    const destination = this.dropDestination(this.dropInsertion(event));
    this.clearDrag();
    this.move(moved, destination);
  });
  this.element.append(input, this.rows, addRow);
  this.renderRows();
}
