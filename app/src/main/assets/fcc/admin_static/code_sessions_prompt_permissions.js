function buildPermissionsPrompt(form, prompt, answer, choice, actions) {
  "use strict";
const checks = prompt.form.choices.map((item) => {
    const input = element("input");
    input.type = "checkbox";
    input.value = item.id;
    const label = element("label", undefined, "code-choice");
    label.append(input, document.createTextNode(item.label));
    form.append(label);
    return input;
  });
  const scope = element("select");
  scope.append(
    new Option("This turn", "turn"),
    new Option("This session", "session"),
  );
  label(form, "Allow for", scope);
  actions.append(
    button("Allow selected", () => {
      void answer({
        selected: checks
          .filter((input) => input.checked)
          .map((input) => input.value),
        scope: scope.value,
      });
    }),
  );
  choice("Decline", { selected: [], scope: "turn" });
}