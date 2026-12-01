function element(tag, text, className) { "use strict";
  const node = document.createElement(tag);
  if (text !== undefined) node.textContent = text;
  if (className) node.className = className;
  return window.FccFormControls.configure(node);
}

function button(text, action, className = "secondary-button") { "use strict";
  const node = element("button", text, className);
  node.type = "button";
  node.addEventListener("click", action);
  return node;
}

function saved(id) { "use strict";
  try {
    return JSON.parse(sessionStorage.getItem(`fcc.code.${id}`)) || {};
  } catch {
    return {};
  }
}

function save(id, value) { "use strict";
  try {
    sessionStorage.setItem(`fcc.code.${id}`, JSON.stringify(value));
  } catch {
    /* This tab still works when browser storage is unavailable. */
  }
}

function get(id) { "use strict";
  if (!records.has(id))
    records.set(id, {
      id,
      session: null,
      run: null,
      version: -1,
      cursor: -1,
      items: new Map(),
      prompts: new Map(),
      activeReviewIds: new Set(),
      activePrompts: new Map(),
      runs: new Map(),
      loaded: false,
      nextBefore: null,
    });
  return records.get(id);
}

function busy(record) { "use strict";
  return activeStatuses.has(record?.run?.status);
}

function pending(record) { "use strict";
  return [...(record?.activePrompts.values() || [])].some(
    (entry) => entry.active,
  );
}

function ready(record) { "use strict";
  return synchronized && record?.loaded && record.session?.status === "ready";
}