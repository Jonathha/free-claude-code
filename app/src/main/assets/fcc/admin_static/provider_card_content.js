function buildProviderCardContent(provider, card, status, oauth) {
    const title = document.createElement("span");
    title.className = "provider-title";
    const name = document.createElement("strong");
    name.textContent = connectedAccountName(provider);
    const website = document.createElement("a");
    website.href = provider.website_url;
    website.target = "_blank";
    website.rel = "noopener noreferrer";
    const logo = document.createElement("img");
    logo.className = "provider-logo";
    if (provider.logo_filename) logo.src = new URL(`providers/${provider.logo_filename}`, adminAssetBase);
    logo.alt = "";
    logo.width = 20;
    logo.height = 20;
    website.append(name, logo);
    title.appendChild(provider.kind === "custom" ? name : website);
    const meta = document.createElement("span");
    meta.className = "provider-meta";
    meta.hidden = !oauth;
    const result = document.createElement("span");
    result.className = "provider-check-result";
    result.dataset.providerCheckResult = provider.provider_id;
    result.hidden = true;
    const availability = document.createElement("span");
    availability.className = "provider-availability-result";
    availability.dataset.providerAvailabilityResult = provider.provider_id;
    availability.hidden = true;
    const actions = document.createElement("div");
    actions.className = "provider-actions";
    if (oauth) populateConnectedAccountActions(provider, status, actions);
    if (provider.kind === "custom" || provider.settings_keys?.length) {
      const edit = oauth || configured;
      const settings = authButton(edit ? "Edit" : "Configure", () => openProviderDialog(provider.provider_id), edit ? "secondary-button" : "primary-button");
      settings.dataset.providerSettings = "true";
      settings.setAttribute("aria-haspopup", "dialog");
      settings.setAttribute("aria-controls", "providerDialog");
      actions.appendChild(settings);
    }
    card.replaceChildren(title, meta, result, availability, actions);
  return { focused, focusedLabel, actions };
}
