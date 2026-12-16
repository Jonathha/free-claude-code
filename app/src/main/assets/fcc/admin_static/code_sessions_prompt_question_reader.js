function buildQuestionReader(form, question) {
  "use strict";
  const field = element("fieldset");
  field.append(element("legend", question.label));
  form.append(field);
  if (question.options?.length) {
    const name = `question-${crypto.randomUUID()}`,
      radios = [];
    for (const option of question.options) {
      const radio = element("input");
      radio.type = "radio";
      radio.name = name;
      radio.value = option.label;
      radio.required = true;
      const optionLabel = element("label", undefined, "code-choice");
      optionLabel.append(
        radio,
        document.createTextNode(
          option.label +
            (option.description ? ` — ${option.description}` : ""),
        ),
      );
      field.append(optionLabel);
      radios.push(radio);
    }
    let other;
    if (question.allow_other) {
      const radio = element("input");
      radio.type = "radio";
      radio.name = name;
      radio.value = "__other__";
      radios.push(radio);
      const otherLabel = element("label", undefined, "code-choice");
      otherLabel.append(radio, document.createTextNode("Other"));
      field.append(otherLabel);
      other = element("input");
      other.type = question.secret ? "password" : "text";
      other.autocomplete = "off";
      label(field, "Your answer", other);
      other.addEventListener("input", () => {
        radio.checked = true;
      });
    }
    return () => [
      question.id,
      [
        radios.find((radio) => radio.checked)?.value === "__other__"
          ? other.value
          : radios.find((radio) => radio.checked)?.value || "",
      ],
    ];
  }
  const input = element("input");
  input.type = question.secret ? "password" : "text";
  input.required = true;
  input.autocomplete = "off";
  label(field, question.header || "Your answer", input);
  return () => [question.id, [input.value]];
}