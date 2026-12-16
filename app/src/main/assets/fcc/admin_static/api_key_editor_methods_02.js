Object.assign(window.FccApiKeyEditor.prototype, {
  keyboard(event, entry) {
    if (!this.editable()) return;
    const index = this.entries.indexOf(entry);
    if (event.key === " " || event.key === "Enter") {
      event.preventDefault();
      if (this.picked) {
        this.picked = null;
        this.announcement.textContent = `Key dropped at position ${index + 1}.`;
      } else {
        this.picked = { entry, order: [...this.entries] };
        this.announcement.textContent = `Picked up Key ${index + 1}. Use arrow keys to move, Space to drop, or Escape to cancel.`;
      }
    } else if (this.picked?.entry === entry && ["ArrowUp", "ArrowDown", "Escape"].includes(event.key)) {
      event.preventDefault();
      event.stopPropagation();
      if (event.key === "Escape") {
        this.entries = this.picked.order;
        this.picked = null;
        this.changed();
        this.render();
        this.rows.children[this.entries.indexOf(entry)].querySelector(".api-key-handle").focus();
        this.announcement.textContent = "Move cancelled.";
      } else this.move(entry, Math.max(0, Math.min(this.entries.length - 1, index + (event.key === "ArrowUp" ? -1 : 1))));
    }
  },
  button(text, label, action) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "ghost-button";
    button.textContent = text;
    button.setAttribute("aria-label", label);
    button.disabled = !!this.field.locked;
    if (action) button.addEventListener("click", action);
    return button;
  }
});