ModelListEditor.prototype.providerId = function(model) {
  return model.includes("/") ? model.trim().split("/", 1)[0] : "";
};
