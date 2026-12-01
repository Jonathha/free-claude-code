function newSession() {
  "use strict";
  const id = crypto.randomUUID();
  dialog(
    "New code session",
    (form, context) => buildNewSessionForm(form, context, id),
    "Create session",
    async (readFolder, context) => createNewSession(id, readFolder, context),
  );
}