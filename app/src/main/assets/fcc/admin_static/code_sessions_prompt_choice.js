function appendPromptChoice(actions, answer, text, value) {
  "use strict";
  actions.append(button(text, () => { void answer(value); }));
}