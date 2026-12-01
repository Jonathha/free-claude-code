async function refreshClaudeIntegration(retry = false, { background = false }

function renderVSCodeChatIntegration() {
  const { connected, paths } = vscodeChatIntegration;
  const busy = vscodeChatIntegration.busy || integrationUpdating(vscodeChatIntegration, "vscode-chat");
  byId("retryVSCodeChatIntegration").hidden = connected === null || vscodeChatIntegration.update?.state !== "failed";
  byId("retryVSCodeChatIntegration").disabled = busy;
  const action = connected ? "Disconnect" : "Connect";
  byId("openVSCodeChatIntegration").textContent = busy ? "Loading…" : connected === null ? "Retry" : action;
  byId("openVSCodeChatIntegration").disabled = busy;
  byId("openVSCodeChatIntegration").setAttribute("aria-busy", String(busy));
  byId("confirmVSCodeChatIntegration").textContent = busy ? "Saving…" : action;
  byId("confirmVSCodeChatIntegration").disabled = busy || connected === null;
  byId("openVSCodeChatIntegration").className = connected && !busy ? "danger-button" : "primary-button";
  byId("confirmVSCodeChatIntegration").className = connected ? "danger-button" : "primary-button";
  byId("vscodeChatIntegrationDescription").textContent = connected
    ? "Remove FCC's model group from VS Code Chat."
    : "Add FCC models to VS Code Chat. Your selected models stay unchanged.";
  const files = byId("vscodeChatIntegrationFiles");
  files.replaceChildren();
  if (paths) {
    const targets = [paths.vscode_models];
    targets.forEach((path) => {
      const item = document.createElement("li");
      const code = document.createElement("code");
      code.textContent = path;
      item.appendChild(code);
      files.appendChild(item);
    });
  }
}

async function refreshVSCodeChatIntegration(retry = false, { background = false }
