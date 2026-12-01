/* Ordered masked credentials. Saved references travel with rows, never positions. */
window.FccApiKeyEditor = class {
  constructor(field, onChange) {
    this.field = field;
    this.onChange = onChange;
    this.revision = field.value?.revision ?? null;
    this.entries = (field.value?.entries || []).map((entry) => ({ reference: entry.reference, value: "" }));
    this.dragged = null;
    this.picked = null;
    this.element = document.createElement("div");
    this.element.className = "api-key-editor";
    this.element.setAttribute("role", "group");
    this.element.setAttribute("aria-labelledby", `field-${field.key}-label`);
    this.element.apiKeyEditor = this;
    this.input = document.createElement("input");
    this.input.type = "hidden";
    this.input.id = `field-${field.key}`;
    this.input.dataset.key = field.key;
    this.input.dataset.fieldType = "api_key_list";
    this.input.disabled = field.locked;
    this.input.value = JSON.stringify(this.payload());
    this.input.dataset.original = this.input.value;
    this.rows = document.createElement("div");
    this.rows.className = "api-key-rows";
    this.rows.addEventListener("dragover", (event) => {
      if (!this.dragged || !this.editable()) return;
      event.preventDefault();
      event.dataTransfer.dropEffect = "move";
    });
    this.rows.addEventListener("drop", (event) => {
      if (!this.dragged || !this.editable()) return;
      event.preventDefault();
      const insertion = [...this.rows.children].findIndex((row) => {
        const bounds = row.getBoundingClientRect();
        return event.clientY < bounds.top + bounds.height / 2;
      });
      const source = this.entries.indexOf(this.dragged);
      const destination = insertion < 0 ? this.entries.length : insertion;
      this.move(this.dragged, destination - (source < destination ? 1 : 0));
      this.dragged = null;
    });
    this.empty = document.createElement("div");
    this.empty.className = "field-description";
    this.empty.textContent = "No keys configured.";
    this.add = this.button("Add key", "Add key", () => {
      if (!this.editable()) return;
      this.picked = null;
      this.entries.push({ value: "" });
      this.changed();
      this.render();
      this.rows.lastElementChild.querySelector("input").focus();
    });
    this.add.className = "secondary-button api-key-add";
    this.announcement = document.createElement("div");
    this.announcement.className = "sr-only";
    this.announcement.setAttribute("aria-live", "polite");
    this.element.append(this.input, this.rows, this.empty, this.add, this.announcement);
    this.render();
  }
};