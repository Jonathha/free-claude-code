function accepted(id, operationId) { "use strict";
  const state = saved(id);
  if (state.pending?.operation_id !== operationId) return;
  const oldText = state.pending.text;
  delete state.pending;
  if (state.draft === oldText) state.draft = "";
  save(id, state);
  if (
    selected === id &&
    root?.querySelector("#codeComposer")?.value === oldText
  )
    root.querySelector("#codeComposer").value = "";
}

async function deliver(id) { "use strict";
  const command = saved(id).pending;
  if (!command || sends.has(id) || !synchronized) return;
  sends.add(id);
  render();
  try {
    const receipt = await codeSessionsApi(`${base}/sessions/${id}/turns`, {
      method: "POST",
      body: JSON.stringify(command),
    });
    accepted(id, receipt.id);
  } catch (error) {
    const state = saved(id);
    if (state.pending?.operation_id === command.operation_id) {
      if (error.status && error.status < 500) {
        delete state.pending;
        save(id, state);
      }
      if (selected === id) notice = error.message;
    }
    if (error.status === 400 || error.status === 409) {
      await bootstrap();
    }
  } finally {
    sends.delete(id);
    render();
  }
}