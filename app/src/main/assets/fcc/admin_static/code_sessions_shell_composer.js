function buildSessionComposer(id) {
  "use strict";
const composer = UI.composer(
    "code",
    saved(id).draft || "",
    "Ask Codex to work on this folder…",
    (value) => {
      save(id, { ...saved(id), draft: value });
      renderControls();
    },
    submit,
    () => {
      void stop();
    },
  );
  const contextUsage = element("span", "", "code-context-usage");
  contextUsage.id = "codeContextUsage";
  contextUsage.setAttribute("role", "status");
  contextUsage.hidden = true;
  composer.querySelector(".session-composer-actions").prepend(contextUsage);
  return composer;
}