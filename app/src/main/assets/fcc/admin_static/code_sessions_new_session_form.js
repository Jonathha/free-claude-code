function buildNewSessionForm(form, context, id) {
  "use strict";
  const harness = element("select");
  harness.append(new Option("Codex", "codex"));
  const folder = element("input");
  folder.required = true;
  folder.autocomplete = "off";
  label(form, "Harness", harness);
  const field = element("div", undefined, "code-field");
  const caption = element("label", "Folder");
  folder.id = `code-folder-${id}`;
  caption.htmlFor = folder.id;
  const row = element("div", undefined, "code-folder-row");
  let selectedPath = null;
  const readFolder = () => selectedPath ?? folder.value;
  const lineBreakNotice = element("p", "", "code-notice");
  lineBreakNotice.id = `${folder.id}-notice`;
  folder.setAttribute("aria-describedby", lineBreakNotice.id);
  const manual = button("Enter path manually", () => {
    setFolder("");
    folder.focus();
  });
  manual.hidden = true;
  const setFolder = (path) => setNewSessionFolder(folder, manual, lineBreakNotice, path);
  const browse = button("Browse…", async () => {
    if (!context.isOpen() || context.isBusy()) return;
    const initial = readFolder();
    context.setBusy(true);
    context.message("");
    try {
      const result = await codeSessionsApi(`${base}/folder-picker`, {
        method: "POST",
        body: JSON.stringify({ initial_path: initial || null }),
        signal: context.signal,
      });
      if (context.isOpen()) {
        if (result.path !== null) setFolder(result.path);
        context.message("");
      }
    } catch (failure) {
      if (context.isOpen()) context.message(failure.message);
    } finally {
      if (context.isOpen()) {
        context.setBusy(false);
        folder.focus();
      }
    }
  });
  row.append(folder, browse);
  field.append(caption, row, lineBreakNotice, manual);
  form.append(field);
  form.append(
    element(
      "p",
      "Choose an existing folder on the computer running FCC. You can also enter its path manually.",
      "code-notice",
    ),
  );
  return readFolder;
}