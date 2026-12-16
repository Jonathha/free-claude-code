Object.assign(window.FccModelCombobox.prototype, {
    open(query = this.input.value) {
      if (this.input.disabled) return;
      this.registry.forEach((combobox) => {
        if (combobox !== this && combobox.isOpen) combobox.close();
      });
      this.render(query);
      this.element.classList.add("open");
      this.listbox.hidden = false;
      this.setExpanded(true);
    },
    close() {
      if (!this.isOpen) return;
      this.element.classList.remove("open");
      this.listbox.hidden = true;
      this.activeIndex = -1;
      this.input.removeAttribute("aria-activedescendant");
      this.setExpanded(false);
      if (this.onClose) this.onClose();
    },
    setExpanded(expanded) {
      for (const control of [this.input, this.toggle]) {
        control.setAttribute("aria-expanded", String(expanded));
      }
    },
    render(query) {
      this.query = query;
      const normalizedQuery = query.trim().toLocaleLowerCase();
      const allValues = this.getValues();
      const values = normalizedQuery
        ? allValues.filter((value) =>
            (value + " " + this.displayValue(value)).toLocaleLowerCase().includes(normalizedQuery),
          )
        : allValues;
      this.listbox.replaceChildren();

      if (values.length === 0) {
        const empty = document.createElement("div");
        empty.className = "model-combobox-empty";
        empty.textContent = this.getEmptyMessage();
        this.listbox.appendChild(empty);
        this.activeIndex = -1;
        this.input.removeAttribute("aria-activedescendant");
        return;
      }

      values.forEach((value, index) => {
        const optionEl = document.createElement("div");
        optionEl.className = "model-combobox-option";
        optionEl.id = `${this.listbox.id}-option-${index}`;
        optionEl.dataset.value = value;
        optionEl.setAttribute("role", "option");
        optionEl.textContent = this.displayValue(value);
        this.listbox.appendChild(optionEl);
      });
      const selectedIndex = values.indexOf(this.input.value);
      this.setActive(selectedIndex >= 0 ? selectedIndex : 0, false);
    }
});