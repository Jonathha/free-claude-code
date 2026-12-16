function renderLibrary() {
  "use strict";
const library = root.querySelector("#codeLibrary");
  for (const child of [...library.children])
    if (!child.dataset.id || !visibleIds.includes(child.dataset.id))
      child.remove();
  for (const record of visibleIds
    .map((id) => records.get(id))
    .filter((record) => record?.session)
    .sort(
      (a, b) =>
        b.session.updated_at - a.session.updated_at ||
        b.id.localeCompare(a.id),
    )) {
    let card = library.querySelector(
      `[data-id="${CSS.escape(record.id)}"]`,
    );
    if (!card) {
      card = UI.card("", "", "", () => navigate(record.id));
      card.dataset.id = record.id;
    }
    card.children[0].textContent = record.session.title;
    card.children[1].textContent = record.session.cwd;
    card.children[2].textContent = busy(record)
      ? "Running"
      : record.session.error || record.session.model;
    library.append(card);
  }
  if (!library.children.length)
    library.append(
      element(
        "div",
        synchronized
          ? query
            ? "No matching sessions."
            : "Start your first code session."
          : "Loading sessions…",
        "session-empty",
      ),
    );
  root.querySelector("#codeNew").disabled = !synchronized;
  const more = root.querySelector("#codeMore");
  more.hidden = !nextCursor;
  more.disabled = !synchronized || libraryLoading;
  return;
}