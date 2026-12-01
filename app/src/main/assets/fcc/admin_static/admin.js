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

) {
  const response = await fetch(path, {
    headers: { "Content-Type": "application/json", ...(options.headers || {}) },
    ...options,
    cache: "no-store",
  });
  if (!response.ok) {
    let detail = "";
    try {
      const payload = await response.json();
      detail = typeof payload.detail === "string" ? payload.detail : "";
    } catch {
      // The status remains useful when an upstream proxy returns a non-JSON page.
    }
    const error = new Error(detail || `${response.status} ${response.statusText}`);
    error.status = response.status;
    throw error;
  }
  return response.json();
}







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

async function load({ providersOnly = false }function setActiveView(viewId, { scroll = false }async function refreshClaudeOnboarding({ replaceCheck = false }async function refreshClaudeIntegration(retry = false, { background = false }async function refreshVSCodeChatIntegration(retry = false, { background = false }async function refreshCodexIntegration(retry = false, { background = false }async function refreshJetBrainsIntegration(retry = false, { background = false }async function refreshClaudeDesktopIntegration(retry = false, { background = false }async function refreshDshDesktopIntegration(retry = false, { background = false } async function load({ providersOnly = false } = {}) {
  const request = ++state.configRequest;
  state.localStatusRequest = null;
  state.startupRequest?.controller.abort();
  state.startupRequest = null;
  showMessage("Loading admin config");
  const config = await api("/admin/api/config");
  if (request !== state.configRequest) return;
  config.custom_providers ||= [];
  config.provider_status.push(...config.custom_providers.map((provider) => ({ ...provider, kind: "custom", status: "configured", settings_keys: [], missing_configuration_keys: [] })));
  state.config = config;
  state.configRefreshRequired = false;
  window.CodeSessions.setProviderNames(config.custom_providers);
  state.startup = null;
  state.fields = new Map(config.fields.map((field) => [field.key, field]));
  if (!providersOnly) renderNav();
  state.providerChecks.clear();
  renderProviders(config.provider_status);
  if (!providersOnly) renderSections(config.sections, config.fields);
  document.querySelectorAll(".model-list-editor").forEach((element) => element.modelListEditor.refreshKeyOptions());
  byId("configPath").textContent = config.paths.managed;
  void refreshLocalStatus(config);
  void refreshStartup();
  void refreshConnectedAccounts();
  void hydrateModelOptions();
  if (providersOnly) void window.CodeSessions.refresh();
  else window.CodeSessions.initialize(api);
  if (state.config !== config) return;
  updateDirtyState();
  showMessage("");
}



 function setActiveView(viewId, { scroll = false } = {}) {
  const activeView =
    VIEW_GROUPS.find((view) => view.id === viewId) || VIEW_GROUPS[0];
  state.activeView = activeView.id;
  byId("pageTitle").textContent = activeView.title;
  renderStartup();
  if (activeView.id === "code") void window.CodeSessions.refresh();
  void refreshStartup();
  const sessionActive = activeView.id === "code";
  document.querySelector(".app-shell").classList.toggle("session-active", sessionActive);
  document.querySelector(".main").classList.toggle("session-main", sessionActive);
  document.querySelector(".topbar").hidden = sessionActive;
  document.querySelector(".action-bar").hidden = sessionActive || activeView.id === "integrations";

  document.querySelectorAll(".nav-link").forEach((link) => {
    const selected = link.dataset.view === activeView.id;
    link.classList.toggle("active", selected);
    if (selected) {
      link.setAttribute("aria-current", "page");
    } else {
      link.removeAttribute("aria-current");
    }
  });

  document.querySelectorAll(".admin-view").forEach((view) => {
    const selected = view.dataset.view === activeView.id;
    view.classList.toggle("active", selected);
    view.hidden = !selected;
  });

  if (scroll) {
    window.scrollTo({ top: 0, behavior: "smooth" });
  }
  if (activeView.id === "code") window.CodeSessions.activate(window.location.pathname);
  else window.CodeSessions.deactivate();
  if (activeView.id === "integrations") {
    refreshClaudeIntegration();
    refreshClaudeOnboarding();
    refreshVSCodeChatIntegration();
    refreshJetBrainsIntegration();
    refreshCodexIntegration();
    refreshClaudeDesktopIntegration();
    refreshDshDesktopIntegration();
  }
}





function updateProviderCard(provider) {
  const oauth = provider.kind === "connected_account";
  const status = state.authStatuses.get(provider.provider_id);
  const kind = oauth ? "oauth" : provider.kind === "local" ? "local" : "cloud";
  const configured = oauth ? status?.connected : provider.status === "configured";
  const subgroup = oauth && configured == null ? "loading" : configured ? "configured" : "unconfigured";
  const grid = byId(provider.kind === "custom" ? "providers-custom" : `providers-${kind}-${subgroup}`);
  let card = document.querySelector(`[data-provider="${provider.provider_id}"]`);
  if (!card) {
    card = document.createElement("article");
    card.className = "provider-card";
    card.dataset.provider = provider.provider_id;
  }
  const { focused, focusedLabel, actions } = buildProviderCardContent(provider, card, status, oauth);

  const next = [...grid.children].find((other) => other !== card &&
    connectedAccountName(provider).localeCompare(providerDisplayName(other.dataset.provider), "en", { sensitivity: "base" }) < 0);
  if (card.parentElement !== grid || card.nextElementSibling !== (next || null)) grid.insertBefore(card, next || null);
  document.querySelectorAll("[data-provider-subgroup]").forEach((section) => {
    section.hidden = section.querySelector(".provider-grid").childElementCount === 0;
  });
  if (focused) {
    const controls = [...card.querySelectorAll("a[href], button:not(:disabled)")];
    (controls.find((control) => control.textContent === focusedLabel) || actions.querySelector("button:not(:disabled)"))?.focus({ preventScroll: true });
  }
  renderProviderCheckResult(provider.provider_id);
}}






const CUSTOM_LABELS = {
  provider_default: "Provider default", openai_effort: "OpenAI effort", limited_effort: "Limited effort (low / medium / high)",
  reasoning_object: "Reasoning object", thinking: "Thinking on/off", chat_template: "Chat-template thinking",
  native_responses: "Native reasoning", messages_manual: "Token-budget thinking", messages_adaptive: "Adaptive thinking",
};











































function renderSections(sections, fields) {
  state.modelComboboxes.clear();
  VIEW_GROUPS.filter((view) => view.sections.length).forEach((view) => {
    byId(view.containerId).innerHTML = "";
  });

  const sectionById = new Map(sections.map((section) => [section.id, section]));
  const bySection = new Map();
  sections.forEach((section) => bySection.set(section.id, []));
  fields.forEach((field) => {
    if (!bySection.has(field.section)) bySection.set(field.section, []);
    bySection.get(field.section).push(field);
  });

  VIEW_GROUPS.forEach((view) => renderViewSections(view, sectionById, bySection));
}



function renderField(field) {
  const wrapper = document.createElement("div");
  wrapper.className = `field${field.advanced ? " advanced-field" : ""}`;
  wrapper.dataset.key = field.key;
  const label = createFieldLabel(field);
  if (field.type === "api_key_list") return renderApiKeyListField(field, wrapper, label);
  const input = configureFieldInput(field);
  const control = createFieldControl(field, input, label);
  wrapper.append(label, control);
  appendFieldExtras(field, wrapper, input);
  return wrapper;
}



































async function apply(providerId = null, customAction = null) {
  if (state.applying) return;
  if (state.restart) {
    await reconnectAfterRestart();
    return;
  }
  if (providerId && state.configRefreshRequired) return;
  const context = prepareApply(providerId, customAction);
  if (context) await executeApply(context);
}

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



 async function refreshClaudeOnboarding({ replaceCheck = false } = {}) {
  if (claudeOnboarding.busy && !claudeOnboarding.checkRequest) {
    claudeOnboarding.refreshAfterSave = true;
    return;
  }
  if (replaceCheck && claudeOnboarding.checkRequest) {
    claudeOnboarding.checkRequest = null;
    claudeOnboarding.busy = false;
  }
  const request = beginIntegrationCheck(claudeOnboarding);
  if (!request) return;
  renderClaudeOnboarding();
  try {
    const result = await api(claudeOnboardingPath);
    if (!currentIntegrationCheck(claudeOnboarding, request)) return;
    claudeOnboarding.completed = result.completed;
    claudeOnboarding.paths = result.paths;
    integrationMessage("claudeOnboardingMessage", "");
  } catch (error) {
    if (!currentIntegrationCheck(claudeOnboarding, request)) return;
    claudeOnboarding.completed = null;
    integrationMessage("claudeOnboardingMessage", error.message, true);
  } finally {
    finishIntegrationCheck(claudeOnboarding, request, renderClaudeOnboarding);
  }
}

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















 async function refreshClaudeIntegration(retry = false, { background = false } = {}) {
  if (!background) integrationMessage("claudeIntegrationMessage", "");
  const request = beginIntegrationCheck(claudeIntegration);
  if (!request) return;
  renderClaudeIntegration();
  try {
    if (retry) await api(`${claudeIntegrationPath}/refresh`, { method: "POST" });
    const result = await api(claudeIntegrationPath);
    if (!currentIntegrationCheck(claudeIntegration, request)) return;
    claudeIntegration.connected = result.connected;
    claudeIntegration.paths = result.paths;
    claudeIntegration.update = result.update;
    if (result.update?.state === "failed") integrationMessage("claudeIntegrationMessage", result.update.message, true);
    else if (byId("claudeIntegrationMessage").classList.contains("error")) integrationMessage("claudeIntegrationMessage", "");
  } catch (error) {
    if (!currentIntegrationCheck(claudeIntegration, request)) return;
    claudeIntegration.connected = null;
    claudeIntegration.update = null;
    integrationMessage("claudeIntegrationMessage", error.message, true);
  } finally {
    finishIntegrationCheck(claudeIntegration, request, renderClaudeIntegration);
  }
}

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



 async function refreshVSCodeChatIntegration(retry = false, { background = false } = {}) {
  if (!background) integrationMessage("vscodeChatIntegrationMessage", "");
  const request = beginIntegrationCheck(vscodeChatIntegration);
  if (!request) return;
  renderVSCodeChatIntegration();
  try {
    if (retry) await api(`${vscodeChatIntegrationPath}/refresh`, { method: "POST" });
    const result = await api(vscodeChatIntegrationPath);
    if (!currentIntegrationCheck(vscodeChatIntegration, request)) return;
    vscodeChatIntegration.connected = result.connected;
    vscodeChatIntegration.paths = result.paths;
    vscodeChatIntegration.update = result.update;
    if (result.update?.state === "failed") integrationMessage("vscodeChatIntegrationMessage", result.update.message, true);
    else if (byId("vscodeChatIntegrationMessage").classList.contains("error")) integrationMessage("vscodeChatIntegrationMessage", "");
  } catch (error) {
    if (!currentIntegrationCheck(vscodeChatIntegration, request)) return;
    vscodeChatIntegration.connected = null;
    vscodeChatIntegration.update = null;
    integrationMessage("vscodeChatIntegrationMessage", error.message, true);
  } finally {
    finishIntegrationCheck(vscodeChatIntegration, request, renderVSCodeChatIntegration);
  }
}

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



 async function refreshCodexIntegration(retry = false, { background = false } = {}) {
  if (!background) integrationMessage("codexIntegrationMessage", "");
  const request = beginIntegrationCheck(codexIntegration);
  if (!request) return;
  renderCodexIntegration();
  try {
    if (retry) await api(`${codexIntegrationPath}/refresh`, { method: "POST" });
    const result = await api(codexIntegrationPath);
    if (!currentIntegrationCheck(codexIntegration, request)) return;
    codexIntegration.connected = result.connected;
    codexIntegration.paths = result.paths;
    codexIntegration.update = result.update;
    if (result.update?.state === "failed") integrationMessage("codexIntegrationMessage", result.update.message, true);
    else if (byId("codexIntegrationMessage").classList.contains("error")) integrationMessage("codexIntegrationMessage", "");
  } catch (error) {
    if (!currentIntegrationCheck(codexIntegration, request)) return;
    codexIntegration.connected = null;
    codexIntegration.update = null;
    integrationMessage("codexIntegrationMessage", error.message, true);
  } finally {
    finishIntegrationCheck(codexIntegration, request, renderCodexIntegration);
  }
}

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



 async function refreshJetBrainsIntegration(retry = false, { background = false } = {}) {
  if (!background) integrationMessage("jetBrainsIntegrationMessage", "");
  const request = beginIntegrationCheck(jetBrainsIntegration);
  if (!request) return;
  renderJetBrainsIntegration();
  try {
    if (retry) await api(`${jetBrainsIntegrationPath}/refresh`, { method: "POST" });
    const result = await api(jetBrainsIntegrationPath);
    if (!currentIntegrationCheck(jetBrainsIntegration, request)) return;
    jetBrainsIntegration.connected = result.connected;
    jetBrainsIntegration.paths = result.paths;
    jetBrainsIntegration.update = result.update;
    if (result.update?.state === "failed") integrationMessage("jetBrainsIntegrationMessage", result.update.message, true);
    else if (byId("jetBrainsIntegrationMessage").classList.contains("error")) integrationMessage("jetBrainsIntegrationMessage", "");
  } catch (error) {
    if (!currentIntegrationCheck(jetBrainsIntegration, request)) return;
    jetBrainsIntegration.connected = null;
    jetBrainsIntegration.update = null;
    integrationMessage("jetBrainsIntegrationMessage", error.message, true);
  } finally {
    finishIntegrationCheck(jetBrainsIntegration, request, renderJetBrainsIntegration);
  }
}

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



 async function refreshClaudeDesktopIntegration(retry = false, { background = false } = {}) {
  if (!background) integrationMessage("claudeDesktopIntegrationMessage", "");
  const request = beginIntegrationCheck(claudeDesktopIntegration);
  if (!request) return;
  renderClaudeDesktopIntegration();
  try {
    if (retry) await api(`${claudeDesktopIntegrationPath}/refresh`, { method: "POST" });
    const result = await api(claudeDesktopIntegrationPath);
    if (!currentIntegrationCheck(claudeDesktopIntegration, request)) return;
    claudeDesktopIntegration.connected = result.connected;
    claudeDesktopIntegration.disconnectPending = result.disconnect_pending;
    claudeDesktopIntegration.paths = result.paths;
    claudeDesktopIntegration.update = result.update;
    if (result.update?.state === "failed") integrationMessage("claudeDesktopIntegrationMessage", result.update.message, true);
    else if (byId("claudeDesktopIntegrationMessage").classList.contains("error")) integrationMessage("claudeDesktopIntegrationMessage", "");
  } catch (error) {
    if (!currentIntegrationCheck(claudeDesktopIntegration, request)) return;
    claudeDesktopIntegration.connected = null;
    claudeDesktopIntegration.disconnectPending = false;
    claudeDesktopIntegration.update = null;
    integrationMessage("claudeDesktopIntegrationMessage", error.message, true);
  } finally {
    finishIntegrationCheck(claudeDesktopIntegration, request, renderClaudeDesktopIntegration);
  }
}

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





 async function refreshDshDesktopIntegration(retry = false, { background = false } = {}) {
  if (!background) integrationMessage("dshDesktopIntegrationMessage", "");
  const request = beginIntegrationCheck(dshDesktopIntegration);
  if (!request) return;
  renderDshDesktopIntegration();
  try {
    if (retry) await api(`${dshDesktopIntegrationPath}/refresh`, { method: "POST" });
    const result = await api(dshDesktopIntegrationPath);
    if (!currentIntegrationCheck(dshDesktopIntegration, request)) return;
    applyDshDesktopStatus(result);
    if (result.update?.state === "failed") integrationMessage("dshDesktopIntegrationMessage", result.update.message, true);
    else if (byId("dshDesktopIntegrationMessage").classList.contains("error")) integrationMessage("dshDesktopIntegrationMessage", "");
  } catch (error) {
    if (!currentIntegrationCheck(dshDesktopIntegration, request)) return;
    integrationMessage("dshDesktopIntegrationMessage", error.message, true);
  } finally {
    finishIntegrationCheck(dshDesktopIntegration, request, renderDshDesktopIntegration);
  }
}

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
