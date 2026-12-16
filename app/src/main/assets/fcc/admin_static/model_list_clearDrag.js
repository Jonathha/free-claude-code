ModelListEditor.prototype.clearDrag = function() {
  this.draggedEntry = null;
  this.clearDropIndicators();
  this.rows.querySelectorAll(".dragging").forEach((row) => row.classList.remove("dragging"));
};
