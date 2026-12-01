function submit() { "use strict";
  const record = records.get(selected);
  if (
    !ready(record) ||
    busy(record) ||
    pending(record) ||
    !available ||
    settingsPending ||
    selectionError(record)
  )
    return;
  const state = saved(selected),
    text = root.querySelector("#codeComposer").value;
  if (!state.pending && !text.trim()) return;
  state.draft = text;
  state.pending ||= {
    operation_id: crypto.randomUUID(),
    expected_revision: record.session.revision,
    expected_epoch: epoch,
    text,
  };
  save(selected, state);
  notice = "";
  void deliver(selected);
}

async function stop() { "use strict";
  const record = records.get(selected);
  if (!busy(record)) return;
  const id = selected,
    run = record.run.id;
  try {
    await codeSessionsApi(`${base}/sessions/${id}/stop`, {
      method: "POST",
      body: JSON.stringify({ operation_id: run }),
    });
  } catch (error) {
    if (selected === id) notice = error.message;
  }
  render();
}

function dismissDialog() { "use strict";
  activeDialog?.();
}