function buildQuestionsPrompt(form, prompt, answer, actions) {
  "use strict";
  const readers = prompt.form.questions.map((question) => buildQuestionReader(form, question));
  actions.append(button("Submit answers", () => {
    if (form.reportValidity()) void answer({ answers: Object.fromEntries(readers.map((read) => read())) });
  }, "primary-button"));
}