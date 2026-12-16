function renderPromptStates(record) {
  "use strict";
const selectionMessage = root.querySelector("#codeSelectionError"),
  deletionMessage = root.querySelector("#codeDeletionError");
    selectionMessage.textContent = selectionError(record);
    selectionMessage.hidden = !selectionMessage.textContent;
    deletionMessage.textContent = record?.session?.error || "";
    deletionMessage.hidden = !deletionMessage.textContent;
    for (const node of root.querySelectorAll(".code-prompt")) {
  const prompt = record?.prompts.get(node.dataset.id)?.value;
  for (const control of node.querySelectorAll("input, select, button"))
    control.disabled =
      !ready(record) ||
      !record.activePrompts.get(node.dataset.id)?.active ||
      prompt?.status !== "pending" ||
      node.dataset.claiming === "true";
    }
}