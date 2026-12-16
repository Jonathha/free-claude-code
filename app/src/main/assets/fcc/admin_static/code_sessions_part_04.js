function receive(type, event) { "use strict";
  const data = JSON.parse(event.data);
  if (data.epoch !== epoch) return;
  const previousRevision = records.get(data.session_id)?.session?.revision;
  let outputChanged = false;
  if (type === "session.deleted") {
    removeDeletedSession(data.session_id, "Session deleted.");
  } else {
    outputChanged = merge(data) && type === "item.updated";
    if (type === "session.notice" && data.session_id === selected)
      notice = data.message;
  }
  if (
    !selected &&
    (type === "session.deleted" ||
      data.session?.revision !== previousRevision)
  )
    void refreshLibrary();
  render(outputChanged);
}

function clearActivity() { "use strict";
  clearTimeout(activityTimer);
  activityTimer = null;
  activityKey = null;
  const node = root?.querySelector("#codeActivity");
  if (node) node.hidden = true;
}

function renderActivity(outputChanged) { "use strict";
  const record = records.get(selected),
    node = root?.querySelector("#codeActivity");
  if (!viewActive || !node || !busy(record) || pending(record)) {
    clearActivity();
    return;
  }
  const key = `${selected}:${record.run.id}`;
  if (activityKey === key && !outputChanged) return;
  clearActivity();
  activityKey = key;
  activityTimer = setTimeout(() => {
    activityTimer = null;
    if (activityKey !== key) return;
    const current = records.get(selected);
    if (!viewActive || !busy(current) || pending(current)) {
      clearActivity();
      return;
    }
    const transcript = root.querySelector("#codeTranscript"),
      bottom = UI.nearBottom(transcript);
    node.hidden = false;
    if (bottom) transcript.scrollTop = transcript.scrollHeight;
  }, 500);
}