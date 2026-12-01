function showMessage(message, kind = "") {
  const area = byId("messageArea");
  area.textContent = message;
  area.className = `message-area ${kind}`.trim();
  if (byId("providerDialog").open) {
    byId("providerMessage").textContent = message;
    byId("providerMessage").className = area.className;
  }
}

function renderClaudeOnboarding() {
  const { completed, busy, paths, checkRequest } = claudeOnboarding;
  const button = byId("openClaudeOnboarding");
  button.textContent = busy ? checkRequest ? "Loading…" : "Saving…" : completed === null ? "Retry" : completed ? "Completed" : "Complete onboarding";
  button.disabled = busy || completed === true;
  button.setAttribute("aria-busy", String(busy));
  const action = byId("confirmClaudeOnboarding");
  action.textContent = busy ? "Saving…" : "Complete onboarding";
  action.disabled = busy || completed !== false;
  const files = byId("claudeOnboardingFiles");
  files.replaceChildren();
  if (paths) {
    const item = document.createElement("li");
    const code = document.createElement("code");
    code.textContent = paths.claude_state;
    item.appendChild(code);
    files.appendChild(item);
  }
}

async function refreshClaudeOnboarding({ replaceCheck = false }

function integrationMessage(id, message, error = false) {
  const element = byId(id);
  element.textContent = message;
  element.hidden = !message;
  element.classList.toggle("error", error);
}

function integrationUpdating(integration, id) {
  return integration.update?.state === "starting" ||
    state.startup?.startup?.integrations?.[id]?.state === "starting";
}

function beginIntegrationCheck(integration) {
  if (integration.busy && (!integration.checkRequest || integration.checkRequest.config === state.config)) return null;
  const request = { config: state.config };
  integration.checkRequest = request;
  integration.busy = true;
  return request;
}

function currentIntegrationCheck(integration, request) {
  return integration.checkRequest === request && request.config === state.config;
}
