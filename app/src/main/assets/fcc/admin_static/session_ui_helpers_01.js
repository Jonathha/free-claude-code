  function sessionUiNode(tag, className = "", text = "") {
    const element = document.createElement(tag);
    if (className) element.className = className;
    element.textContent = text;
    return window.FccFormControls.configure(element);
  }

  function sessionUiButton(label, className, action) {
    const element = sessionUiNode("button", className, label);
    element.type = "button";
    element.addEventListener("click", action);
    return element;
  }

  function sessionUiLibraryHeader(title, description, create) {
    const header = sessionUiNode("header", "session-library-header"),
      copy = sessionUiNode("div");
    copy.append(sessionUiNode("h2", "", title), sessionUiNode("p", "", description));
    header.append(copy, create);
    return header;
  }

  function sessionUiSearch(label, value, onChange) {
    const input = sessionUiNode("input", "session-search");
    input.type = "search";
    input.placeholder = label;
    input.value = value;
    input.setAttribute("aria-label", label);
    let timer;
    input.addEventListener("input", () => {
      clearTimeout(timer);
      timer = setTimeout(() => {
        if (input.isConnected) onChange(input.value);
      }, 200);
    });
    return input;
  }

  function sessionUiCard(title, preview, meta, action) {
    const element = sessionUiButton("", "session-card", action);
    element.append(
      sessionUiNode("strong", "", title),
      sessionUiNode("p", "", preview),
      sessionUiNode("span", "", meta),
    );
    return element;
  }

  function sessionUiShell(header, notice, transcript, composer) {
    const element = sessionUiNode("div", "session-shell");
    element.append(header, notice, transcript, composer);
    return element;
  }