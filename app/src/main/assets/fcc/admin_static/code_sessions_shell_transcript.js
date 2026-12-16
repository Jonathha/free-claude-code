function buildSessionTranscript(id) {
  "use strict";
const transcript = element("div", undefined, "session-transcript");
  transcript.id = "codeTranscript";
  transcript.setAttribute("aria-label", "Conversation");
  const older = button(
    "Load older messages",
    async () => {
      const oldHeight = transcript.scrollHeight,
        top = transcript.scrollTop;
      older.disabled = true;
      try {
        await detail(id, records.get(id).nextBefore);
        if (selected === id)
          transcript.scrollTop = top + transcript.scrollHeight - oldHeight;
      } catch (error) {
        restart(error.message);
      }
      older.disabled = false;
      render();
    },
    "secondary-button session-older",
  );
  older.id = "codeOlder";
  const activity = element("div", "Thinking…", "code-activity");
  activity.id = "codeActivity";
  activity.setAttribute("role", "status");
  activity.hidden = true;
  transcript.append(older, element("div", undefined, "code-items"), activity);
  return transcript;
}