function buildToolPrompt(form, prompt, answer, choice, actions) {
  "use strict";
  let readers = [];
  if (prompt.kind === "url") {
    try {
      const url = new URL(prompt.form.url);
      if (["https:", "http:"].includes(url.protocol)) {
        const link = element("a", "Open tool request");
        link.href = url.href;
        link.target = "_blank";
        link.rel = "noopener noreferrer";
        form.append(link);
      } else throw new Error();
    } catch {
      form.append(element("p", "This tool supplied an unsupported link."));
    }
  } else if (prompt.form.unsupported) {
    form.append(element("p", "This tool's form cannot be displayed. Decline or cancel this request."));
  } else readers = buildToolFields(form, prompt);
  if (!prompt.form.unsupported) actions.append(button("Submit", () => {
    if (form.reportValidity()) void answer({ action: "accept", values: Object.fromEntries(readers.map((read) => read()).filter(Boolean)) });
  }, "primary-button"));
  choice("Decline", { action: "decline" });
  choice("Cancel request", { action: "cancel" });
}