"use strict";
function render(outputChanged = false) {
  if (!root) return;
  if (rendered !== (selected || "library")) shell();
  const message = root.querySelector("#codeNotice");
  message.textContent = notice || availabilityNotice || syncNotice || (!connected ? "Connecting…" : !synchronized ? "Synchronizing…" : "");
  message.hidden = !message.textContent;
  if (!selected) return renderLibrary();
  renderSelectedSession(outputChanged);
}