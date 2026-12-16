function appendSessionControlMessages(controls) {
  "use strict";
const selectionMessage = element(
    "div",
    "",
    "code-control-error code-selection-error",
  );
  selectionMessage.id = "codeSelectionError";
  selectionMessage.setAttribute("role", "status");
  selectionMessage.hidden = true;
  controls.append(selectionMessage);
  for (const control of [
    providerControl.select,
    modelControl.input,
    reasoningControl.select,
  ])
    control.setAttribute("aria-describedby", selectionMessage.id);
}