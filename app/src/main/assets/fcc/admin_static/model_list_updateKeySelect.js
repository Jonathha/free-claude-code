ModelListEditor.prototype.updateKeySelect = function(select, model, value) {
  const count = this.keyCount(model);
  select.replaceChildren();
  if (count === null) {
    select.appendChild(option(1, this.providerId(model) ? "Default authentication" : "Key 1"));
  } else {
    for (let number = 1; number <= Math.max(1, count); number++) select.appendChild(option(number, `Key ${number}`));
  }
  if (value > Math.max(1, count ?? 1)) {
    const unavailable = option(value, `Key ${value} (unavailable)`);
    unavailable.disabled = true;
    select.appendChild(unavailable);
  }
  select.value = String(value);
  select.disabled = this.field.locked || count === null || (count === 0 && value === 1);
};
