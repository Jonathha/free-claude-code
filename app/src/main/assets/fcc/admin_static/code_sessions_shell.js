function shell() {
  "use strict";
  clearActivity();
  dismissDialog();
  root.replaceChildren();
  modelComboboxes.clear();
  modelControl = reasoningControl = providerControl = harnessControl = modeControl = null;
  const message = element("div", "", "session-notice");
  message.id = "codeNotice";
  message.setAttribute("role", "status");
  if (selected) {
    const id = selected;
    const record = get(id);
    const controls = element("div", undefined, "session-controls code-session-controls");
    buildSessionProviderModelControls(id, record);
    buildSessionEffortControls(record, controls);
    appendSessionControlMessages(controls);
    const header = buildSessionHeader(id, record, controls);
    const transcript = buildSessionTranscript(id);
    const composer = buildSessionComposer(id);
    root.append(UI.shell(header, message, transcript, composer));
    UI.resizeComposer(composer.querySelector("textarea"));
  } else {
    buildLibraryShell(message);
  }
  rendered = selected || "library";
}