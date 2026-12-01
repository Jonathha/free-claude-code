function removeDeletedSession(id, message) { "use strict";
  deleted.add(id);
  records.delete(id);
  visibleIds = visibleIds.filter((visibleId) => visibleId !== id);
  const replaced = replaceDeletedRoute(id);
  if (selected === id || replaced) {
    activate("/admin/code");
    notice = message;
  }
}

function navigate(id) { "use strict";
  const path = id ? `/admin/code/${id}` : "/admin/code";
  history.pushState({}, "", path);
  activate(path);
}

function activate(path) { "use strict";
  viewActive = true;
  if (path !== desiredPath) dismissDialog();
  desiredPath = path;
  if (!api) return;
  let id = /^\/admin\/code\/([0-9a-f-]+)$/.exec(path)?.[1] || null;
  const missing = id !== null && deleted.has(id);
  if (missing) {
    replaceDeletedRoute(id);
    desiredPath = "/admin/code";
    id = null;
  }
  if (id !== selected || !rendered) {
    selected = id;
    ++viewToken;
    rendered = null;
    settingsPending = false;
    providerDraft = null;
    notice = "";
    render();
    if (connected && epoch) {
      const reading = id ? detail(id) : refreshLibrary();
      const token = viewToken;
      void reading.catch((error) => {
        if (token === viewToken) restart(error.message);
      });
    }
  }
  if (missing) {
    notice = "This session was deleted.";
    render();
  }
  connect();
  render();
}