Object.assign(window.FccApiKeyEditor.prototype, {
  render() {
    this.rows.replaceChildren();
    this.empty.hidden = !!this.entries.length;
    this.entries.forEach((entry, index) => {
      const row = document.createElement("div");
      row.className = "api-key-row";
      const number = document.createElement("span");
      number.className = "api-key-number";
      number.textContent = index + 1;
      const handle = this.button("", `Move Key ${index + 1}`);
      handle.classList.add("api-key-handle");
      handle.innerHTML = '<svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><circle cx="8" cy="6" r="1.5"/><circle cx="16" cy="6" r="1.5"/><circle cx="8" cy="12" r="1.5"/><circle cx="16" cy="12" r="1.5"/><circle cx="8" cy="18" r="1.5"/><circle cx="16" cy="18" r="1.5"/></svg>';
      handle.draggable = !this.field.locked;
      handle.addEventListener("keydown", (event) => this.keyboard(event, entry));
      handle.addEventListener("dragstart", (event) => {
        if (!this.editable()) { event.preventDefault(); return; }
        this.dragged = entry;
        this.picked = null;
        event.dataTransfer.effectAllowed = "move";
        event.dataTransfer.setData("text/plain", "api-key-row");
        row.classList.add("dragging");
      });
      handle.addEventListener("dragend", () => { this.dragged = null; row.classList.remove("dragging"); });
      const input = window.FccFormControls.configure(document.createElement("input"));
      input.id = `field-${this.field.key}-${index + 1}`;
      input.type = "password";
      input.autocomplete = "off";
      input.setAttribute("autocapitalize", "none");
      input.setAttribute("autocorrect", "off");
      input.spellcheck = false;
      input.disabled = !!this.field.locked;
      input.setAttribute("aria-label", `Key ${index + 1}`);
      input.placeholder = entry.reference === undefined ? "Enter API key" : "Configured - enter a new key to replace";
      input.value = entry.value;
      input.addEventListener("input", () => { entry.value = input.value; this.changed(); });
      const remove = this.button("Remove", `Remove Key ${index + 1}`, () => {
        if (!this.editable()) return;
        this.picked = null;
        this.entries.splice(this.entries.indexOf(entry), 1);
        this.changed();
        this.render();
      });
      remove.className = "danger-button api-key-remove";
      const result = document.createElement("div");
      result.id = `${input.id}-result`;
      result.className = "api-key-result";
      result.hidden = true;
      row.append(handle, number, input, remove, result);
      this.rows.appendChild(row);
    });
  }
});