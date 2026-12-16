Object.defineProperties(window.FccModelCombobox.prototype, {
isOpen: { get() {
      return this.element.classList.contains("open");
    } },
visibleOptions: { get() {
      return Array.from(this.listbox.querySelectorAll('[role="option"]'));
    } }
});