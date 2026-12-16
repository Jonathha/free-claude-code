function buildSessionHeader(id, record, controls) {
  "use strict";
const deletion = button("Delete", remove, "danger-button");
  deletion.id = "codeDelete";
  const deletionMessage = element("div", "", "code-control-error");
  deletionMessage.id = "codeDeletionError";
  deletionMessage.setAttribute("role", "status");
  deletionMessage.hidden = true;
  deletion.setAttribute("aria-describedby", deletionMessage.id);
  const deletionGroup = element("div");
  deletionGroup.append(deletion, deletionMessage);
  const header = UI.header(
    "← Code sessions",
    () => navigate(null),
    record.session?.title || "Code session",
    "Code title",
    (title) => {
      if (
        selected === id &&
        title.value !== records.get(id)?.session?.title
      )
        void updateSettings({ title: title.value });
    },
    [deletionGroup],
    controls,
  );
  header.append(element("p", "", "code-folder"));
  return header;
}