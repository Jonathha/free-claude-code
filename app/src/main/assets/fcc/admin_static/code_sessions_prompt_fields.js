function buildToolFields(form, prompt) {
  "use strict";
  const readers = [];
  for (const field of prompt.form.fields || []) {
      const input = element(field.options?.length ? "select" : "input");
      if (field.options?.length) {
        input.multiple = field.type === "array";
        if (!input.multiple) input.append(new Option("Choose…", ""));
        field.options.forEach((option, index) =>
          input.append(new Option(option.label, String(index))),
        );
      } else
        input.type =
          field.type === "boolean"
            ? "checkbox"
            : ["integer", "number"].includes(field.type)
              ? "number"
              : "text";
      if (input.type === "number")
        input.step = field.type === "integer" ? "1" : "any";
      for (const [source, target] of [
        ["minimum", "min"],
        ["maximum", "max"],
        ["minLength", "minLength"],
        ["maxLength", "maxLength"],
      ])
        if (field[source] != null) input[target] = field[source];
      input.required = field.required && field.type !== "boolean";
      input.autocomplete = "off";
      if (field.default != null && !field.options?.length) {
        if (input.type === "checkbox") input.checked = field.default;
        else input.value = field.default;
      }
      label(form, field.label, input, field.description);
      readers.push(() => {
        if (input.type === "checkbox") return [field.id, input.checked];
        if (!input.value && !field.required) return null;
        if (field.options?.length)
          return [
            field.id,
            input.multiple
              ? [...input.selectedOptions].map(
                  (option) => field.options[Number(option.value)].value,
                )
              : field.options[Number(input.value)].value,
          ];
        return [
          field.id,
          input.type === "number" ? Number(input.value) : input.value,
        ];
      });
    }
  return readers;
}