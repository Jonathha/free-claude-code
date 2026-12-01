function renderProviders(providerStatus) {
  const container = byId("providerGroups");
  container.replaceChildren();
  [
    ["oauth", "OAuth providers"],
    ["cloud", "Cloud providers"],
    ["local", "Local providers"],
  ].forEach(([kind, label]) => {
    const group = document.createElement("section");
    group.className = "provider-strip";
    group.dataset.providerGroup = kind;
    const heading = document.createElement("h3");
    heading.textContent = label;
    group.appendChild(heading);
    const subgroups = [
      ["configured", kind === "oauth" ? "Connected" : "Configured"],
      ["unconfigured", kind === "oauth" ? "Not connected" : "Not configured"],
    ];
    if (kind === "oauth") subgroups.unshift(["loading", "Checking account status"]);
    subgroups.forEach(([subgroupId, subgroupLabel]) => {
      const subgroup = document.createElement("div");
      subgroup.dataset.providerSubgroup = subgroupId;
      subgroup.hidden = true;
      const title = document.createElement("h4");
      title.textContent = subgroupLabel;
      title.hidden = subgroupId === "loading";
      const grid = document.createElement("div");
      grid.className = "provider-grid";
      grid.id = `providers-${kind}-${subgroupId}`;
      subgroup.append(title, grid);
      group.appendChild(subgroup);
    });
    container.appendChild(group);
  });
  const custom = document.createElement("section");
  custom.className = "provider-strip";
  custom.dataset.providerGroup = "custom";
  const heading = document.createElement("h3");
  heading.textContent = "Custom providers";
  const add = authButton("Add provider", () => openCustomProviderDialog(), "primary-button");
  add.id = "addCustomProvider";
  add.disabled = !!state.config.custom_providers_locked;
  const empty = document.createElement("p");
  empty.textContent = "No custom providers yet.";
  empty.hidden = state.config.custom_providers.length > 0;
  const grid = document.createElement("div");
  grid.className = "provider-grid";
  grid.id = "providers-custom";
  const header = document.createElement("div");
  header.className = "strip-header";
  header.append(heading, add);
  custom.append(header, empty, grid);
  container.appendChild(custom);
  providerStatus.forEach(updateProviderCard);
}

async function refreshProviderConfig() {
  if (!state.configRefreshRequired) return true;
  try { await load({ providersOnly: true }); return true; }
  catch (error) { showMessage(`Could not reload settings: ${error.message}`, "error"); return false; }
}
