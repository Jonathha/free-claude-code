function restoreApplyFocus(context) {
  const { providerId, mutation, applied, rejectedField } = context;
  if (rejectedField) {
    if (!providerId) navigateToView("providers");
    rejectedField.closest(".settings-section")?.classList.add("show-advanced");
    rejectedField.scrollIntoView({ block: "center", behavior: "instant" });
    rejectedField.focus();
  } else if (providerId && applied && !byId("providerDialog").open) {
    const target = mutation && mutation.action !== "update"
      ? byId("addCustomProvider")
      : document.querySelector(`[data-provider="${providerId}"] [data-provider-settings]`);
    target?.focus({ preventScroll: true });
  }
}