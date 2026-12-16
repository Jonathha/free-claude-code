function renderItem(parent, item, run) { "use strict";
  if (item.kind === "prompt") {
    const prompt = records.get(selected).prompts.get(item.id)?.value;
    if (prompt) renderPrompt(parent, prompt, item.sequence);
    return;
  }
  let node = parent.querySelector(`[data-id="${CSS.escape(item.id)}"]`);
  if (!node) {
    node = UI.message(
      item.kind === "user" ? "user" : "assistant",
      item.kind === "user" ? "You" : "Codex",
    );
    node.classList.add("code-item");
    node.dataset.id = item.id;
    node.dataset.kind = item.kind;
    let content = node;
    if (item.kind === "reasoning") {
      content = UI.thinking();
      node.append(content);
    } else if (!["text", "user"].includes(item.kind)) {
      content = element("details", undefined, "code-tool");
      content.append(element("summary", item.title || "Tool"));
      node.append(content);
    }
    content.append(
      element(
        "div",
        "",
        `code-prose ${item.kind === "user" ? "session-message-plain" : "session-markdown"}`,
      ),
      element("pre", "", "code-item-detail"),
    );
    insertEntry(parent, node, item.sequence);
  }
  const summary = node.querySelector(".code-tool > summary");
  if (summary) {
    const childReview = item.kind === "subagent_auto_review";
    const active = childReview
      ? records.get(selected).activeReviewIds.has(item.id)
      : activeStatuses.has(run.status);
    summary.textContent =
      (childReview || item.kind === "auto_review") &&
      !item.complete &&
      !active
        ? `${childReview ? "Sub-agent " : ""}Auto-review: Result unavailable`
        : item.title || "Tool";
  }
  const content = node.querySelector(".code-prose"),
    value = item.html ?? item.text;
  if (node.codeText !== value) {
    if (item.html != null) content.innerHTML = item.html;
    else content.textContent = item.text;
    node.codeText = value;
  }
  const detail = node.querySelector(".code-item-detail");
  detail.textContent = item.detail;
  detail.hidden = !item.detail;
}