function buildSessionEffortControls(record, controls) {
  "use strict";
reasoningControl = UI.selectControl(
    "codeReasoning",
    "Effort",
    [],
    "",
    (value) => {
      void updateSettings({ reasoning_effort: value });
    },
  );
  harnessControl = UI.selectControl(
    "codeHarness",
    "Harness",
    [],
    "",
    () => {},
  );
  modeControl = UI.selectControl(
    "codeMode",
    "Mode",
    [
      ["config", "Use config"],
      ["ask", "Ask"],
      ["auto_review", "Auto-review"],
      ["full_access", "Full access"],
    ],
    record.session?.mode || "config",
    (mode) => {
      void updateSettings({ mode });
    },
  );
  modeControl.select.title =
    "Use config uses this session's original configured permission selection.";
  controls.append(
    providerControl.group,
    modelControl.group,
    reasoningControl.group,
    harnessControl.group,
    modeControl.group,
  );
}