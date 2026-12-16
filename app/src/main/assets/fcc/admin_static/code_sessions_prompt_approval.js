function buildApprovalPrompt(prompt, choice) {
  "use strict";
  for (const item of prompt.form.choices) choice(item.label, { choice: item.id });
}