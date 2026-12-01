  function sessionUiHeader(
    backLabel,
    back,
    titleValue,
    titleLabel,
    onTitle,
    actions,
    controls,
  ) {
    const element = sessionUiNode("header", "session-header"),
      row = sessionUiNode("div", "session-header-row");
    const title = sessionUiNode("input", "session-title");
    title.value = titleValue;
    title.maxLength = 200;
    title.setAttribute("aria-label", titleLabel);
    title.addEventListener("blur", () => {
      if (title.isConnected) onTitle(title);
    });
    title.addEventListener("keydown", (event) => {
      if (event.key === "Enter" && !event.isComposing) title.blur();
    });
    row.append(
      sessionUiButton(backLabel, "session-back-button", back),
      title,
      ...actions,
    );
    element.append(row, controls);
    return element;
  }