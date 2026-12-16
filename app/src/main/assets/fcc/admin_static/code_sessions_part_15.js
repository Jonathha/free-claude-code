function remove() { "use strict";
  const record = records.get(selected),
    id = selected,
    revision = record.session.revision;
  if (record.session.status === "delete_uncertain") {
    void codeSessionsApi(`${base}/sessions/${id}?expected_revision=${revision}`, {
      method: "DELETE",
    }).catch((error) => {
      notice = error.message;
      render();
    });
    return;
  }
  dialog(
    "Delete session?",
    (form) => {
      form.append(
        element(
          "p",
          "This deletes the conversation from FCC and Codex history. Your project files stay in place.",
        ),
      );
    },
    "Delete session",
    () =>
      codeSessionsApi(`${base}/sessions/${id}?expected_revision=${revision}`, {
        method: "DELETE",
      }),
  );
}

function label(parent, title, input, description) { "use strict";
  const node = element("label", undefined, "code-field");
  node.append(element("span", title), input);
  if (description) node.append(element("small", description));
  parent.append(node);
  return node;
}