function renderSelectedSession(outputChanged) {
  "use strict";
const record = records.get(selected),
  title = root.querySelector(".session-title");
    if (record?.session) {
  if (document.activeElement !== title) title.value = record.session.title;
  root.querySelector(".code-folder").textContent = record.session.cwd;
    }
    const transcript = root.querySelector("#codeTranscript"),
  bottom = UI.nearBottom(transcript),
  items = root.querySelector(".code-items");
    const runs = [...(record?.runs.values() || [])]
  .map((entry) => entry.value)
  .sort((a, b) => a.ordinal - b.ordinal);
    for (const run of runs) {
  const source = [...record.items.values()]
    .map((entry) => entry.value)
    .filter((item) => item.run_id === run.id)
    .sort((a, b) => a.sequence - b.sequence);
  if (!source.length) continue;
  let group = items.querySelector(`[data-run-id="${CSS.escape(run.id)}"]`);
  if (!group) {
    group = element("div", undefined, "code-run");
    group.dataset.runId = run.id;
    group.dataset.ordinal = run.ordinal;
    group.append(
      element("div", undefined, "code-run-items"),
      UI.message("assistant", "Codex"),
    );
    group.lastChild.classList.add("code-outcome");
    group.lastChild.append(element("div", "", "session-generation-status"));
    const next = [...items.children].find(
      (child) => Number(child.dataset.ordinal) > run.ordinal,
    );
    items.insertBefore(group, next || null);
  }
  for (const item of source) renderItem(group.firstChild, item, run);
  const outcome = group.querySelector(".code-outcome");
  outcome.hidden = !["failed", "interrupted"].includes(run.status);
  const status = outcome.querySelector(".session-generation-status");
  status.className = `session-generation-status ${run.status}`;
  status.textContent =
    run.error ||
    (run.status === "interrupted" ? "Turn stopped." : "This turn failed.");
    }
    renderActivity(outputChanged);
    if (bottom) transcript.scrollTop = transcript.scrollHeight;
    root.querySelector("#codeOlder").hidden = !record?.nextBefore;
    renderControls();
}