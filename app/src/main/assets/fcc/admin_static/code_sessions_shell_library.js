function buildLibraryShell(message) {
  "use strict";
const create = button("New code session", newSession, "primary-button");
  create.id = "codeNew";
  const header = UI.libraryHeader(
    "Code sessions",
    "Work with Codex in a project folder.",
    create,
  );
  const search = UI.search("Search titles and folders", query, (value) => {
    query = value;
    visibleIds = [];
    nextCursor = null;
    ++libraryToken;
    render();
    void refreshLibrary();
  });
  const more = button(
    "Load more sessions",
    async () => {
      libraryLoading = true;
      render();
      try {
        await list(nextCursor);
      } catch (error) {
        restart(error.message);
      }
      libraryLoading = false;
      render();
    },
    "secondary-button session-load-more",
  );
  more.id = "codeMore";
  const library = element("div", undefined, "session-list");
  library.id = "codeLibrary";
  const wrapper = element("div", undefined, "session-library");
  wrapper.append(header, search, message, library, more);
  root.append(wrapper);
    }
}