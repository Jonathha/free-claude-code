ModelListEditor.prototype.dropInsertion = function(event) {
  const index = Array.from(this.rows.children).findIndex((row) => {
    const bounds = row.getBoundingClientRect();
    return event.clientY < bounds.top + bounds.height / 2;
  });
  return index === -1 ? this.values.length : index;
};
