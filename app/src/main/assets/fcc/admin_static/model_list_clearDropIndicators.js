ModelListEditor.prototype.clearDropIndicators = function() {
  this.rows.querySelectorAll("[data-drop-position]").forEach((row) => delete row.dataset.dropPosition);
};
