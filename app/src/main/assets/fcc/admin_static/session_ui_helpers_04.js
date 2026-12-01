  function sessionUiSelectControl(id, title, options, value, onChange) {
    const group = sessionUiNode("label", "session-control"),
      select = sessionUiNode("select");
    select.id = id;
    const update = (choices, selected) => {
      const signature = JSON.stringify(choices);
      if (select.dataset.options !== signature) {
        select.replaceChildren(
          ...choices.map(([value, label]) => new Option(label, value)),
        );
        select.dataset.options = signature;
      }
      select.value = selected;
    };
    update(options, value);
    select.addEventListener("change", () => onChange(select.value));
    group.append(sessionUiNode("span", "", title), select);
    return { group, select, update };
  }

  function sessionUiComposer(id, draft, placeholder, onInput, onSend, onStop) {
    const element = sessionUiNode("div", "session-composer"),
      textarea = sessionUiNode("textarea");
    textarea.id = `${id}Composer`;
    textarea.rows = 2;
    textarea.value = draft;
    textarea.placeholder = placeholder;
    textarea.setAttribute("aria-label", "Message");
    const actions = sessionUiNode("div", "session-composer-actions");
    const send = sessionUiButton("Send", "primary-button", onSend),
      stop = sessionUiButton("Stop", "danger-button", onStop);
    send.id = `${id}Send`;
    stop.id = `${id}Stop`;
    stop.hidden = true;
    textarea.addEventListener("input", () => {
      sessionUiResizeComposer(textarea);
      onInput(textarea.value);
    });
    textarea.addEventListener("keydown", (event) => {
      if (event.key === "Enter" && !event.shiftKey && !event.isComposing) {
        event.preventDefault();
        if (!send.disabled && !send.hidden) onSend();
      }
    });
    actions.append(send, stop);
    element.append(textarea, actions);
    return element;
  }

  function sessionUiMessage(role, label) {
    const element = sessionUiNode("article", `session-message ${role}-message`);
    element.append(sessionUiNode("div", "session-message-label", label));
    return element;
  }