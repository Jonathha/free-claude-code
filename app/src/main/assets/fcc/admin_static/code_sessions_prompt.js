function buildPrompt(form, prompt) {
  "use strict";
  const sessionId = selected;
  const actions = element("div", undefined, "code-actions");
  const answer = createPromptAnswer(form, prompt, sessionId);
  form.addEventListener("submit", (event) => event.preventDefault());
  const choice = (text, value) => appendPromptChoice(actions, answer, text, value);
  if (prompt.kind === "approval") buildApprovalPrompt(prompt, choice);
  else if (prompt.kind === "permissions") buildPermissionsPrompt(form, prompt, answer, choice, actions);
  else if (prompt.kind === "questions") buildQuestionsPrompt(form, prompt, answer, actions);
  else buildToolPrompt(form, prompt, answer, choice, actions);
  form.append(actions);
}