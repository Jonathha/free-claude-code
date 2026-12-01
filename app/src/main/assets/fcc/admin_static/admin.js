const adminAssetBase = new URL(".", document.currentScript.src);

const state = {
  config: null,
  applying: false,
  restart: null,
  fields: new Map(),
  modelOptions: [],
  modelComboboxes: new Set(),
  authPollers: new Map(),
  authStatuses: new Map(),
  providerChecks: new Map(),
  providerId: null,
  customProvider: null,
  configRefreshRequired: false,
  modelLabels: new Map(),
  localStatusRequest: null,
  startup: null,
  startupRequest: null,
  startupTimer: null,
  startupAgain: false,
  configRequest: 0,
  modelOptionsRequest: 0,
  activeView: viewFromLocation(),
};

const MASKED_SECRET = "********";
const NULL_VALUE = "__FCC_NULL__";
const VIEW_GROUPS = [
  {
    id: "providers",
    label: "Providers",
    title: "Providers",
    sections: ["runtime"],
    containerId: "providersSections",
  },
  {
    id: "model_config",
    label: "Model Config",
    title: "Model Config",
    sections: ["models", "web_tools"],
    containerId: "modelConfigSections",
  },
  {
    id: "messaging",
    label: "Messaging",
    title: "Messaging",
    sections: ["messaging", "voice"],
    containerId: "messagingSections",
  },
  {
    id: "integrations",
    label: "Integrations",
    title: "Integrations",
    sections: [],
    containerId: "view-integrations",
  },
  {
    id: "code",
    label: "Code sessions",
    title: "Code sessions",
    sections: [],
    containerId: "codeRoot",
  },
];

const byId = (id) => document.getElementById(id);









document.addEventListener("visibilitychange", () => {
  clearTimeout(state.startupTimer);
  if (document.hidden) {
    state.startupRequest?.controller.abort();
    state.startupRequest = null;
  } else {
    void refreshStartup();
  }
});
window.addEventListener("pagehide", () => {
  clearTimeout(state.startupTimer);
  state.startupRequest?.controller.abort();
  state.startupRequest = null;
});


















const CUSTOM_LABELS = {
  provider_default: "Provider default", openai_effort: "OpenAI effort", limited_effort: "Limited effort (low / medium / high)",
  reasoning_object: "Reasoning object", thinking: "Thinking on/off", chat_template: "Chat-template thinking",
  native_responses: "Native reasoning", messages_manual: "Token-budget thinking", messages_adaptive: "Adaptive thinking",
};





















































































byId("applyButton").addEventListener("click", () => apply());
byId("saveProvider").addEventListener("click", () => apply(state.providerId));
byId("closeProviderDialog").addEventListener("click", () => byId("providerDialog").close());
byId("cancelProviderDialog").addEventListener("click", () => byId("providerDialog").close());
byId("providerDialog").addEventListener("cancel", (event) => {
  if (state.applying) event.preventDefault();
});
byId("providerDialog").addEventListener("click", (event) => {
  if (event.target !== event.currentTarget || state.applying) return;
  const rect = event.currentTarget.getBoundingClientRect();
  if (event.clientX < rect.left || event.clientX > rect.right || event.clientY < rect.top || event.clientY > rect.bottom) event.currentTarget.close();
});
byId("providerDialog").addEventListener("close", () => {
  if (byId("providerDialog").open) return;
  const providerId = state.providerId;
  const wasCustom = !!state.customProvider;
  state.customProvider = null;
  state.providerId = null;
  byId("providerFields").replaceChildren();
  updateDirtyState();
  document.querySelector(`[data-provider="${providerId}"] [data-provider-settings]`)?.focus({ preventScroll: true });
});
document.addEventListener("pointerdown", (event) => {
  state.modelComboboxes.forEach((combobox) => {
    if (combobox.isOpen && !combobox.element.contains(event.target)) combobox.close();
  });
});

window.addEventListener("popstate", () => {
  const viewId = viewFromLocation();
  setActiveView(viewId, { scroll: false });
});

try {
  for (const key of Object.keys(sessionStorage)) {
    if (key.startsWith("fcc.chat.draft.")) sessionStorage.removeItem(key);
  }
} catch {
  console.warn("Chat draft cleanup deferred until the next page load: storage unavailable");
}

const claudeIntegrationDialog = byId("claudeIntegrationDialog");
const claudeIntegration = { connected: null, busy: false, paths: null, update: null };
const claudeIntegrationPath = "/admin/api/integrations/claude-vscode";
const claudeOnboardingDialog = byId("claudeOnboardingDialog");
const claudeOnboarding = { completed: null, busy: false, paths: null, refreshAfterSave: false };
const claudeOnboardingPath = "/admin/api/integrations/claude-onboarding";





byId("openClaudeOnboarding").addEventListener("click", () => {
  if (claudeOnboarding.completed === null) {
    void refreshClaudeOnboarding();
    return;
  }
  integrationMessage("claudeOnboardingDialogMessage", "");
  claudeOnboardingDialog.showModal();
});
byId("confirmClaudeOnboarding").addEventListener("click", async () => {
  if (byId("confirmClaudeOnboarding").disabled) return;
  claudeOnboarding.busy = true;
  renderClaudeOnboarding();
  integrationMessage("claudeOnboardingDialogMessage", "");
  integrationMessage("claudeOnboardingMessage", "");
  try {
    const result = await api(`${claudeOnboardingPath}/complete`, { method: "POST" });
    claudeOnboarding.completed = result.completed;
    claudeOnboardingDialog.close();
    integrationMessage("claudeOnboardingMessage", "Claude onboarding completed.");
  } catch (error) {
    integrationMessage("claudeOnboardingDialogMessage", error.message, true);
    integrationMessage("claudeOnboardingMessage", error.message, true);
  } finally {
    claudeOnboarding.busy = false;
    renderClaudeOnboarding();
    if (claudeOnboarding.refreshAfterSave) {
      claudeOnboarding.refreshAfterSave = false;
      void refreshClaudeOnboarding();
    }
  }
});
byId("closeClaudeOnboarding").addEventListener("click", () => claudeOnboardingDialog.close());
claudeOnboardingDialog.addEventListener("click", (event) => {
  if (event.target !== claudeOnboardingDialog) return;
  const bounds = claudeOnboardingDialog.getBoundingClientRect();
  if (event.clientX < bounds.left || event.clientX > bounds.right || event.clientY < bounds.top || event.clientY > bounds.bottom) {
    claudeOnboardingDialog.close();
  }
});

















byId("openClaudeIntegration").addEventListener("click", () => {
  if (claudeIntegration.connected === null) {
    refreshClaudeIntegration(claudeIntegration.update?.state === "failed");
    return;
  }
  integrationMessage("claudeIntegrationDialogMessage", "");
  claudeIntegrationDialog.showModal();
});
byId("confirmClaudeIntegration").addEventListener("click", async () => {
  if (byId("confirmClaudeIntegration").disabled) return;
  const disconnect = claudeIntegration.connected;
  claudeIntegration.busy = true;
  renderClaudeIntegration();
  integrationMessage("claudeIntegrationDialogMessage", "");
  integrationMessage("claudeIntegrationMessage", "");
  try {
    const result = await api(`${claudeIntegrationPath}/${disconnect ? "disconnect" : "connect"}`, { method: "POST" });
    claudeIntegration.connected = result.connected;
    claudeIntegration.update = null;
    claudeIntegrationDialog.close();
    integrationMessage("claudeIntegrationMessage", disconnect
      ? "Settings removed. Reload VS Code to disconnect."
      : "Settings saved. Reload VS Code to connect.");
  } catch (error) {
    integrationMessage("claudeIntegrationDialogMessage", error.message, true);
    integrationMessage("claudeIntegrationMessage", error.message, true);
  } finally {
    claudeIntegration.busy = false;
    renderClaudeIntegration();
    if (!disconnect) void refreshClaudeOnboarding({ replaceCheck: true });
  }
});
byId("closeClaudeIntegration").addEventListener("click", () => claudeIntegrationDialog.close());
claudeIntegrationDialog.addEventListener("click", (event) => {
  if (event.target !== claudeIntegrationDialog) return;
  const bounds = claudeIntegrationDialog.getBoundingClientRect();
  if (event.clientX < bounds.left || event.clientX > bounds.right || event.clientY < bounds.top || event.clientY > bounds.bottom) {
    claudeIntegrationDialog.close();
  }
});

const vscodeChatIntegrationDialog = byId("vscodeChatIntegrationDialog");
const vscodeChatIntegration = { connected: null, busy: false, paths: null, update: null };
const vscodeChatIntegrationPath = "/admin/api/integrations/vscode-chat";





byId("openVSCodeChatIntegration").addEventListener("click", () => {
  if (vscodeChatIntegration.connected === null) {
    refreshVSCodeChatIntegration(true);
    return;
  }
  integrationMessage("vscodeChatIntegrationDialogMessage", "");
  vscodeChatIntegrationDialog.showModal();
});
byId("retryVSCodeChatIntegration").addEventListener("click", () => refreshVSCodeChatIntegration(true));
byId("confirmVSCodeChatIntegration").addEventListener("click", async () => {
  if (byId("confirmVSCodeChatIntegration").disabled) return;
  const disconnect = vscodeChatIntegration.connected;
  vscodeChatIntegration.busy = true;
  renderVSCodeChatIntegration();
  integrationMessage("vscodeChatIntegrationDialogMessage", "");
  integrationMessage("vscodeChatIntegrationMessage", "");
  try {
    const result = await api(`${vscodeChatIntegrationPath}/${disconnect ? "disconnect" : "connect"}`, { method: "POST" });
    vscodeChatIntegration.connected = result.connected;
    vscodeChatIntegration.update = null;
    vscodeChatIntegrationDialog.close();
    integrationMessage("vscodeChatIntegrationMessage", disconnect
      ? "Settings removed. Reload VS Code to disconnect."
      : "Models saved. Select an FCC model in VS Code Chat. Reload VS Code if needed.");
  } catch (error) {
    integrationMessage("vscodeChatIntegrationDialogMessage", error.message, true);
    integrationMessage("vscodeChatIntegrationMessage", error.message, true);
  } finally {
    vscodeChatIntegration.busy = false;
    renderVSCodeChatIntegration();
  }
});
byId("closeVSCodeChatIntegration").addEventListener("click", () => vscodeChatIntegrationDialog.close());
vscodeChatIntegrationDialog.addEventListener("click", (event) => {
  if (event.target !== vscodeChatIntegrationDialog) return;
  const bounds = vscodeChatIntegrationDialog.getBoundingClientRect();
  if (event.clientX < bounds.left || event.clientX > bounds.right || event.clientY < bounds.top || event.clientY > bounds.bottom) {
    vscodeChatIntegrationDialog.close();
  }
});

const codexIntegrationDialog = byId("codexIntegrationDialog");
const codexIntegration = { connected: null, busy: false, paths: null, update: null };
const codexIntegrationPath = "/admin/api/integrations/codex";





byId("openCodexIntegration").addEventListener("click", () => {
  if (codexIntegration.connected === null) {
    refreshCodexIntegration(codexIntegration.update?.state === "failed");
    return;
  }
  integrationMessage("codexIntegrationDialogMessage", "");
  codexIntegrationDialog.showModal();
});
byId("confirmCodexIntegration").addEventListener("click", async () => {
  if (byId("confirmCodexIntegration").disabled) return;
  const disconnect = codexIntegration.connected;
  codexIntegration.busy = true;
  renderCodexIntegration();
  integrationMessage("codexIntegrationDialogMessage", "");
  integrationMessage("codexIntegrationMessage", "");
  try {
    const result = await api(`${codexIntegrationPath}/${disconnect ? "disconnect" : "connect"}`, { method: "POST" });
    codexIntegration.connected = result.connected;
    codexIntegration.paths = result.paths;
    codexIntegration.update = null;
    codexIntegrationDialog.close();
    integrationMessage("codexIntegrationMessage", disconnect
      ? "Settings removed. Restart Codex to disconnect."
      : "Settings saved. Restart Codex and select an FCC model.");
  } catch (error) {
    integrationMessage("codexIntegrationDialogMessage", error.message, true);
    integrationMessage("codexIntegrationMessage", error.message, true);
  } finally {
    codexIntegration.busy = false;
    renderCodexIntegration();
  }
});
byId("closeCodexIntegration").addEventListener("click", () => codexIntegrationDialog.close());
codexIntegrationDialog.addEventListener("click", (event) => {
  if (event.target !== codexIntegrationDialog) return;
  const bounds = codexIntegrationDialog.getBoundingClientRect();
  if (event.clientX < bounds.left || event.clientX > bounds.right || event.clientY < bounds.top || event.clientY > bounds.bottom) {
    codexIntegrationDialog.close();
  }
});

const jetBrainsIntegrationDialog = byId("jetBrainsIntegrationDialog");
const jetBrainsIntegration = { connected: null, busy: false, paths: null, update: null };
const jetBrainsIntegrationPath = "/admin/api/integrations/jetbrains-acp";





byId("openJetBrainsIntegration").addEventListener("click", () => {
  if (jetBrainsIntegration.connected === null) {
    refreshJetBrainsIntegration(jetBrainsIntegration.update?.state === "failed");
    return;
  }
  integrationMessage("jetBrainsIntegrationDialogMessage", "");
  jetBrainsIntegrationDialog.showModal();
});
byId("confirmJetBrainsIntegration").addEventListener("click", async () => {
  if (byId("confirmJetBrainsIntegration").disabled) return;
  const disconnect = jetBrainsIntegration.connected;
  jetBrainsIntegration.busy = true;
  renderJetBrainsIntegration();
  integrationMessage("jetBrainsIntegrationDialogMessage", "");
  integrationMessage("jetBrainsIntegrationMessage", "");
  try {
    const result = await api(`${jetBrainsIntegrationPath}/${disconnect ? "disconnect" : "connect"}`, { method: "POST" });
    jetBrainsIntegration.connected = result.connected;
    jetBrainsIntegration.update = null;
    jetBrainsIntegrationDialog.close();
    integrationMessage("jetBrainsIntegrationMessage", disconnect
      ? "Agent removed. Reopen JetBrains to disconnect."
      : "Settings saved. Reopen JetBrains, select Claude Code (FCC), and start a new chat.");
  } catch (error) {
    integrationMessage("jetBrainsIntegrationDialogMessage", error.message, true);
    integrationMessage("jetBrainsIntegrationMessage", error.message, true);
  } finally {
    jetBrainsIntegration.busy = false;
    renderJetBrainsIntegration();
  }
});
byId("closeJetBrainsIntegration").addEventListener("click", () => jetBrainsIntegrationDialog.close());
jetBrainsIntegrationDialog.addEventListener("click", (event) => {
  if (event.target !== jetBrainsIntegrationDialog) return;
  const bounds = jetBrainsIntegrationDialog.getBoundingClientRect();
  if (event.clientX < bounds.left || event.clientX > bounds.right || event.clientY < bounds.top || event.clientY > bounds.bottom) {
    jetBrainsIntegrationDialog.close();
  }
});

const claudeDesktopIntegrationDialog = byId("claudeDesktopIntegrationDialog");
const claudeDesktopIntegration = { connected: null, disconnectPending: false, busy: false, paths: null, update: null };
const claudeDesktopIntegrationPath = "/admin/api/integrations/claude-desktop";





byId("openClaudeDesktopIntegration").addEventListener("click", () => {
  if (claudeDesktopIntegration.connected === null && !claudeDesktopIntegration.disconnectPending) {
    refreshClaudeDesktopIntegration(claudeDesktopIntegration.update?.state === "failed");
    return;
  }
  integrationMessage("claudeDesktopIntegrationDialogMessage", "");
  claudeDesktopIntegrationDialog.showModal();
});
byId("confirmClaudeDesktopIntegration").addEventListener("click", async () => {
  if (byId("confirmClaudeDesktopIntegration").disabled) return;
  const disconnect = claudeDesktopIntegration.disconnectPending || claudeDesktopIntegration.connected;
  claudeDesktopIntegration.busy = true;
  renderClaudeDesktopIntegration();
  integrationMessage("claudeDesktopIntegrationDialogMessage", "");
  integrationMessage("claudeDesktopIntegrationMessage", "");
  try {
    const result = await api(`${claudeDesktopIntegrationPath}/${disconnect ? "disconnect" : "connect"}`, { method: "POST" });
    claudeDesktopIntegration.connected = result.connected;
    claudeDesktopIntegration.disconnectPending = result.disconnect_pending;
    claudeDesktopIntegration.paths = result.paths;
    claudeDesktopIntegration.update = null;
    claudeDesktopIntegrationDialog.close();
    integrationMessage("claudeDesktopIntegrationMessage", disconnect
      ? "Settings removed. Reopen Claude Desktop to disconnect."
      : "Settings saved. Reopen Claude Desktop to connect.");
  } catch (error) {
    if (disconnect) {
      try {
        const result = await api(claudeDesktopIntegrationPath);
        claudeDesktopIntegration.connected = result.connected;
        claudeDesktopIntegration.disconnectPending = result.disconnect_pending;
        claudeDesktopIntegration.paths = result.paths;
        claudeDesktopIntegration.update = result.update;
      } catch {
        // Keep the user's disconnect action available if status is unreadable too.
      }
    }
    integrationMessage("claudeDesktopIntegrationDialogMessage", error.message, true);
    integrationMessage("claudeDesktopIntegrationMessage", error.message, true);
  } finally {
    claudeDesktopIntegration.busy = false;
    renderClaudeDesktopIntegration();
  }
});
byId("closeClaudeDesktopIntegration").addEventListener("click", () => claudeDesktopIntegrationDialog.close());
claudeDesktopIntegrationDialog.addEventListener("click", (event) => {
  if (event.target !== claudeDesktopIntegrationDialog) return;
  const bounds = claudeDesktopIntegrationDialog.getBoundingClientRect();
  if (event.clientX < bounds.left || event.clientX > bounds.right || event.clientY < bounds.top || event.clientY > bounds.bottom) {
    claudeDesktopIntegrationDialog.close();
  }
});

const dshDesktopIntegrationDialog = byId("dshDesktopIntegrationDialog");
const dshDesktopIntegration = { connected: null, actionRevision: 0, busy: false, paths: null, update: null };
const dshDesktopIntegrationPath = "/admin/api/integrations/dsh-desktop";







byId("openDshDesktopIntegration").addEventListener("click", () => {
  if (dshDesktopIntegration.connected === null) {
    refreshDshDesktopIntegration(dshDesktopIntegration.update?.state === "failed");
    return;
  }
  integrationMessage("dshDesktopIntegrationDialogMessage", "");
  dshDesktopIntegrationDialog.showModal();
});
byId("confirmDshDesktopIntegration").addEventListener("click", async () => {
  if (byId("confirmDshDesktopIntegration").disabled) return;
  const disconnect = dshDesktopIntegration.connected === true;
  const config = state.config;
  const actionRevision = ++dshDesktopIntegration.actionRevision;
  const current = () => config === state.config && actionRevision === dshDesktopIntegration.actionRevision;
  dshDesktopIntegration.checkRequest = null;
  dshDesktopIntegration.busy = true;
  renderDshDesktopIntegration();
  integrationMessage("dshDesktopIntegrationDialogMessage", "");
  integrationMessage("dshDesktopIntegrationMessage", "");
  try {
    const result = await api(`${dshDesktopIntegrationPath}/${disconnect ? "disconnect" : "connect"}`, { method: "POST" });
    if (!current()) return;
    applyDshDesktopStatus(result);
    dshDesktopIntegrationDialog.close();
    integrationMessage("dshDesktopIntegrationMessage", result.connected
      ? "Connected. New DSH sessions use FCC. Reopen DSH if it does not reload the changes."
      : "DSH Desktop is disconnected. Select another model in existing DSH sessions.");
  } catch (error) {
    if (!current()) return;
    try {
      const result = await api(dshDesktopIntegrationPath);
      if (!current()) return;
      applyDshDesktopStatus(result);
    } catch {
      // Keep the last known status if the follow-up read also fails.
    }
    if (!current()) return;
    integrationMessage("dshDesktopIntegrationDialogMessage", error.message, true);
    integrationMessage("dshDesktopIntegrationMessage", error.message, true);
  } finally {
    if (actionRevision !== dshDesktopIntegration.actionRevision) return;
    dshDesktopIntegration.busy = false;
    renderDshDesktopIntegration();
    if (config !== state.config) void refreshDshDesktopIntegration();
  }
});
byId("retryDshDesktopIntegration").addEventListener("click", () => refreshDshDesktopIntegration(true));
byId("closeDshDesktopIntegration").addEventListener("click", () => dshDesktopIntegrationDialog.close());
dshDesktopIntegrationDialog.addEventListener("click", (event) => {
  if (event.target !== dshDesktopIntegrationDialog) return;
  const bounds = dshDesktopIntegrationDialog.getBoundingClientRect();
  if (event.clientX < bounds.left || event.clientX > bounds.right || event.clientY < bounds.top || event.clientY > bounds.bottom) {
    dshDesktopIntegrationDialog.close();
  }
});

// Keep footer clearance exact when messages wrap or a view hides the bar.
new ResizeObserver(([entry]) => {
  document.documentElement.style.setProperty(
    "--action-bar-height",
    `${entry.target.getBoundingClientRect().height}px`,
  );
}).observe(document.querySelector(".action-bar"), { box: "border-box" });

load().then(showRestartNotice).catch((error) => {
  showMessage(error.message, "error");
});
