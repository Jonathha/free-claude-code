Object.assign(window.FccApiKeyEditor.prototype, {
  editable() { return !this.field.locked && !this.element.closest("[inert]"); },
  payload() {
    return { revision: this.revision, entries: this.entries.map((entry) =>
      entry.value.trim() || entry.reference === undefined ? { value: entry.value.trim() } : { retain: entry.reference },
    ) };
  },
  changed() {
    this.clearResults();
    this.input.value = JSON.stringify(this.payload());
    this.onChange();
  },
  clearResults() {
    this.rows.querySelectorAll(".api-key-result").forEach((result) => { result.textContent = ""; result.hidden = true; });
    this.rows.querySelectorAll("input").forEach((input) => {
      input.removeAttribute("aria-invalid");
      input.removeAttribute("aria-describedby");
    });
  },
  showResult(index, message, rejected = false) {
    const row = this.rows.children[index];
    if (!row) return null;
    const result = row.querySelector(".api-key-result");
    const input = row.querySelector("input");
    result.textContent = message;
    result.hidden = false;
    result.className = `api-key-result ${rejected ? "field-error" : "field-warning"}`;
    input.setAttribute("aria-describedby", result.id);
    if (rejected) input.setAttribute("aria-invalid", "true");
    return input;
  },
  validate() {
    this.clearResults();
    let first = null;
    const seen = new Map();
    this.entries.forEach((entry, index) => {
      const value = entry.value.trim();
      if (!value && entry.reference === undefined) {
        const input = this.showResult(index, "Enter a key or remove this row.", true);
        first ||= input;
      } else if (value) {
        if (seen.has(value)) {
          const previous = seen.get(value);
          const input = this.showResult(previous, `Duplicates Key ${index + 1}.`, true);
          first ||= input;
          this.showResult(index, `Duplicates Key ${previous + 1}.`, true);
        } else seen.set(value, index);
      }
    });
    return first;
  },
  move(entry, destination) {
    const source = this.entries.indexOf(entry);
    if (source === destination || source < 0) return;
    this.entries.splice(source, 1);
    this.entries.splice(destination, 0, entry);
    this.changed();
    this.render();
    this.rows.children[destination].querySelector(".api-key-handle").focus();
    this.announcement.textContent = `Key moved to position ${destination + 1} of ${this.entries.length}.`;
  }
});