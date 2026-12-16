function dialog(title, build, actionLabel, action) { "use strict";
  dismissDialog();
  const node = element("dialog", undefined, "code-dialog"),
    form = element("form");
  const controller = new AbortController();
  let disposed = false;
  const heading = element("h3", title),
    error = element("p", "", "code-notice");
  error.setAttribute("role", "status");
  heading.id = `code-dialog-${crypto.randomUUID()}`;
  node.setAttribute("aria-labelledby", heading.id);
  form.append(heading);
  const actions = element("div", undefined, "code-actions");
  const cancel = button("Cancel", close);
  const confirm = button(actionLabel, () => {}, "primary-button");
  confirm.type = "submit";
  const context = {
    signal: controller.signal,
    isOpen: () => !disposed && node.open && node.isConnected,
    isBusy: () => confirm.disabled,
    setBusy(value) {
      for (const control of form.querySelectorAll("input, select, button"))
        if (control !== cancel) control.disabled = value;
    },
    message(text) {
      error.textContent = text;
    },
  };
  function close() {
    if (disposed) return;
    disposed = true;
    controller.abort();
    if (activeDialog === close) activeDialog = null;
    node.close();
    node.remove();
  }
  const value = build(form, context);
  actions.append(cancel, confirm);
  form.append(error, actions);
  node.append(form);
  node.addEventListener("close", close);
  node.addEventListener("cancel", (event) => {
    event.preventDefault();
    close();
  });
  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    if (!context.isOpen() || context.isBusy()) return;
    context.setBusy(true);
    try {
      await action(value, context);
      if (context.isOpen()) close();
    } catch (failure) {
      if (context.isOpen()) {
        context.message(failure.message);
        context.setBusy(false);
      }
    }
  });
  activeDialog = close;
  root.append(node);
  node.showModal();
}