function createPromptAnswer(form, prompt, sessionId) {
  "use strict";
  let responseId = null, submitting = false;
  return async (value) => {
  if (
    submitting ||
    !ready(records.get(sessionId)) ||
    !records.get(sessionId).activePrompts.get(prompt.id)?.active
  )
    return;
  responseId ||= crypto.randomUUID();
  submitting = true;
  form.dataset.claiming = "true";
  renderControls();
  try {
    await codeSessionsApi(
      `${base}/sessions/${sessionId}/prompts/${prompt.id}/responses`,
      {
        method: "POST",
        body: JSON.stringify({ response_id: responseId, answer: value }),
      },
    );
  } catch (error) {
    form.querySelector(".code-prompt-state").textContent = error.message;
  } finally {
    submitting = false;
    form.dataset.claiming = "false";
    renderControls();
  }
  };
}