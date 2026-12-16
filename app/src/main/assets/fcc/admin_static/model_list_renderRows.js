ModelListEditor.prototype.renderRows = function() {
  this.rowComboboxes.forEach((combobox) => {
    combobox.close();
    state.modelComboboxes.delete(combobox);
  });
  this.rowComboboxes = [];
  this.rowKeys = [];
  this.rows.replaceChildren();
  this.values.forEach((entry, index) => {
    const row = document.createElement("div");
    row.className = "model-list-row";
    const combobox = this.modelCombobox(entry.model, `row-${index}`, `Fallback model ${index + 1}`);
    this.rowComboboxes.push(combobox);
    const effort = this.effortSelect(entry.reasoning, `Reasoning effort for ${entry.model}`);
    effort.addEventListener("change", () => {
      entry.reasoning = effort.value;
      this.sync();
    });
    const key = this.keySelect(entry.model, entry.api_key_number ?? 1, `API key for ${entry.model}`);
    this.rowKeys.push({ entry, select: key });
    key.addEventListener("change", () => {
      entry.api_key_number = Number(key.value);
      this.sync();
    });
    const handle = this.actionButton("⠿", `Move ${entry.model}`);
    handle.classList.add("model-list-drag");
    handle.draggable = !this.field.locked;
    handle.title = "Drag to reorder, or use the up and down arrow keys.";
    handle.addEventListener("keydown", (event) => {
      if (event.key !== "ArrowUp" && event.key !== "ArrowDown") return;
      event.preventDefault();
      this.move(entry, this.values.indexOf(entry) + (event.key === "ArrowUp" ? -1 : 1));
      this.rows.children[this.values.indexOf(entry)].querySelector(".model-list-drag").focus();
    });
    handle.addEventListener("dragstart", (event) => {
      this.draggedEntry = entry;
      event.dataTransfer.effectAllowed = "move";
      event.dataTransfer.setData("text/plain", entry.model);
      row.classList.add("dragging");
    });
    handle.addEventListener("dragend", () => this.clearDrag());
    const remove = this.actionButton("", `Remove ${entry.model}`, () => this.remove(index));
    remove.className = "danger-button model-list-action";
    remove.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" aria-hidden="true"><path d="M3 6h18M9 6V4h6v2M5 6l1 14h12l1-14M10 10v6M14 10v6" stroke-linecap="round" stroke-linejoin="round"/></svg>';
    const updateModel = () => {
      const previousProvider = this.providerId(entry.model);
      entry.model = combobox.input.value.trim();
      if (this.providerId(entry.model) !== previousProvider) entry.api_key_number = 1;
      this.updateKeySelect(key, entry.model, entry.api_key_number ?? 1);
      key.setAttribute("aria-label", `API key for ${entry.model}`);
      effort.setAttribute("aria-label", `Reasoning effort for ${entry.model}`);
      handle.setAttribute("aria-label", `Move ${entry.model}`);
      remove.setAttribute("aria-label", `Remove ${entry.model}`);
      this.sync();
    };
    combobox.input.addEventListener("input", updateModel);
    combobox.input.addEventListener("change", updateModel);
    row.append(handle, combobox.element, effort, key, remove);
    this.rows.appendChild(row);
  });
};
