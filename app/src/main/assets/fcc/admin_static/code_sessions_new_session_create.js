async function createNewSession(id, readFolder, context) {
  "use strict";
  await codeSessionsApi(`${base}/sessions`, {
    method: "POST",
    body: JSON.stringify({
      session_id: id,
      harness: "codex",
      cwd: readFolder(),
    }),
  });
  if (context.isOpen()) navigate(id);
}