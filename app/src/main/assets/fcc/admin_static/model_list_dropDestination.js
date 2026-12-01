ModelListEditor.prototype.dropDestination = function(insertion) {
  const source = this.values.indexOf(this.draggedEntry);
  return insertion - (source < insertion ? 1 : 0);
};
