function insertEntry(parent, node, sequence) { "use strict";
  node.dataset.sequence = sequence;
  const next = [...parent.children].find(
    (child) => Number(child.dataset.sequence) > sequence,
  );
  parent.insertBefore(node, next || null);
}

function renderPrompt(parent, prompt, sequence) { "use strict";
  let node = parent.querySelector(`[data-id="${CSS.escape(prompt.id)}"]`);
  if (!node) {
    node = element("form", undefined, "code-prompt");
    node.dataset.id = prompt.id;
    node.append(
      element("h3", prompt.form.title),
      element("pre", prompt.form.detail || ""),
    );
    buildPrompt(node, prompt);
    node.append(element("p", "", "code-prompt-state"));
    insertEntry(parent, node, sequence);
  }
  node.querySelector(".code-prompt-state").textContent =
    prompt.error ||
    (!records.get(selected)?.activePrompts.get(prompt.id)?.active &&
    ["pending", "answering"].includes(prompt.status)
      ? "No longer active"
      : "") ||
    {
      answering: "Answer sent…",
      resolved: "Resolved",
      expired: "No longer active",
    }[prompt.status] ||
    "";
}

function deactivate() { "use strict";
  viewActive = false;
  clearActivity();
  dismissDialog();
}

function pauseCatalog() { "use strict";
  clearTimeout(catalogRetryTimer);
  catalogRetryTimer = null;
  catalogAgain = false;
  ++catalogRequest;
  catalogController?.abort();
}