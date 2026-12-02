function renderSessionActions(record, isBusy, input) {
  "use strict";
const send = root.querySelector("#codeSend"),
  stop = root.querySelector("#codeStop");
    send.hidden = isBusy;
    stop.hidden = !isBusy;
    stop.disabled = !connected || record?.run?.stop_requested;
    send.textContent = saved(selected).pending ? "Retry Send" : "Send";
    send.classList.toggle("startup-busy", selectionLoading(record));
    send.setAttribute("aria-busy", String(selectionLoading(record)));
    send.disabled =
  !ready(record) ||
  !available ||
  !catalogLoaded ||
  pending(record) ||
  sends.has(selected) ||
  settingsPending ||
  !!selectionError(record) ||
  (!input.value.trim() && !saved(selected).pending);
    input.disabled = !record?.loaded || record?.session?.status !== "ready";
    root.querySelector(".session-title").disabled =
  !ready(record) || settingsPending;
    const deletion = root.querySelector("#codeDelete");
    deletion.textContent =
  record?.session?.status === "delete_uncertain"
    ? "Check deletion"
    : record?.session?.status === "deleting"
      ? "Deleting…"
      : "Delete";
    deletion.disabled =
  !synchronized ||
  !record?.loaded ||
  record.session?.status === "deleting" ||
  isBusy ||
  pending(record);
    const sessionDisabled =
  !ready(record) ||
  isBusy ||
  pending(record) ||
  settingsPending;
  return sessionDisabled;
}