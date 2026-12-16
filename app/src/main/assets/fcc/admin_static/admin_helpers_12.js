function renderProviderCheckResult(providerId) {
  const check = providerCheckResult(providerId);
  const { status = "" } = check || {};
  const card = document.querySelector(`[data-provider="${providerId}"]`);
  if (!card) return;
  const provider = connectedAccountDescriptor(providerId);
  if (provider.kind === "connected_account") {
    const account = state.authStatuses.get(providerId);
    const meta = card.querySelector(".provider-meta");
    meta.textContent = connectedAccountMeta(provider, account);
    meta.className = "provider-meta";
    if (account?.connected && account.state !== "connecting") {
      meta.classList.add("provider-check-result", status || "checking");
    }
    if (account?.state === "error") meta.classList.add("error");
    return;
  }
  renderProviderCheckMessage(card.querySelector(".provider-check-result"), check);
  renderProviderCheckMessage(card.querySelector(".provider-availability-result"), check?.availability);
  if (state.providerId === providerId) {
    renderProviderCheckMessage(byId("providerDialogCheck"), check);
    renderProviderCheckMessage(byId("providerDialogAvailability"), check?.availability);
  }
}

function renderModelRoutes(grid, fields) {
  const fieldsByKey = new Map(fields.map((field) => [field.key, field]));
  const routes = [
    ["Default", "MODEL", "REASONING_POLICY"],
    ["Fable", "MODEL_FABLE", "REASONING_FABLE"],
    ["Opus", "MODEL_OPUS", "REASONING_OPUS"],
    ["Sonnet", "MODEL_SONNET", "REASONING_SONNET"],
    ["Haiku", "MODEL_HAIKU", "REASONING_HAIKU"],
  ];
  for (const [name, modelKey, effortKey] of routes) {
    const row = document.createElement("div");
    row.className = "model-route-row";
    row.setAttribute("role", "group");
    row.setAttribute("aria-label", `${name} model and effort`);
    row.append(renderField(fieldsByKey.get(modelKey)), renderField(fieldsByKey.get(effortKey)));
    grid.appendChild(row);
    fieldsByKey.delete(modelKey);
    fieldsByKey.delete(effortKey);
  }
  fieldsByKey.forEach((field) => grid.appendChild(renderField(field)));
}
