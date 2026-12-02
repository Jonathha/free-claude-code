ModelListEditor.prototype.remove = function(index) {
  this.values.splice(index, 1);
  this.sync();
  this.renderRows();
};
