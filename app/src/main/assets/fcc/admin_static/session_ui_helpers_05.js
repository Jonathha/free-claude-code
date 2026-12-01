  function thinking() {
    const element = sessionUiNode("details", "session-thinking");
    element.append(sessionUiNode("summary", "", "Thinking"));
    return element;
  }

  function sessionUiResizeComposer(textarea) {
    textarea.style.height = "auto";
    textarea.style.height = `${textarea.scrollHeight}px`;
    textarea.style.overflowY =
      textarea.scrollHeight > textarea.clientHeight ? "auto" : "hidden";
  }

  function nearBottom(scroller) {
    return (
      scroller.scrollHeight - scroller.scrollTop - scroller.clientHeight < 80
    );
  }