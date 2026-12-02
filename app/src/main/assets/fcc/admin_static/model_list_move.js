ModelListEditor.prototype.move = function(entry, destination) {
  const index = this.values.indexOf(entry);
  if (this.field.locked || destination < 0 || destination >= this.values.length || index === destination) return;
  this.values.splice(index, 1);
  this.values.splice(destination, 0, entry);
  this.sync();
  this.renderRows();
};
