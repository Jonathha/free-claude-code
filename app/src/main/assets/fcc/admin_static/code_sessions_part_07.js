async function readBootstrap() { "use strict";
  const token = syncToken;
  const request = ++catalogRequest;
  const controller = new AbortController();
  catalogController = controller;
  try {
    const data = await codeSessionsApi(`${base}/bootstrap`, { signal: controller.signal });
    if (request !== catalogRequest || token !== syncToken || (epoch && data.epoch !== epoch) || olderCatalog(data.startup) || olderCatalog(data.startup, catalogVersion)) return false;
    if (data.startup) catalogVersion = data.startup;
    available = data.available;
    catalogPhase = data.startup?.catalog || "ready";
    catalogProviders = data.startup?.providers || {};
    catalog = data.models;
    harnesses = data.harnesses;
    catalogLoaded = true;
    availabilityNotice = data.message || "";
    return true;
  } catch (error) {
    if (error.name !== "AbortError" && request === catalogRequest && token === syncToken) {
      availabilityNotice = error.message;
      if (!catalogLoaded) catalogPhase = "failed";
    }
    return false;
  } finally {
    if (catalogController === controller) catalogController = null;
  }
}

async function bootstrap() { "use strict";
  if (!codeSessionsApi || document.hidden) return false;
  catalogAgain = true;
  clearTimeout(catalogRetryTimer);
  catalogRetryTimer = null;
  if (catalogFlight) return catalogFlight;
  catalogFlight = (async () => {
    while (catalogAgain && !document.hidden) {
      catalogAgain = false;
      const refreshed = await readBootstrap();
      render();
      if (!refreshed && !catalogAgain) {
        if (!document.hidden) catalogRetryTimer = setTimeout(() => void bootstrap(), 500);
        return false;
      }
    }
    return true;
  })();
  try {
    return await catalogFlight;
  } finally {
    catalogFlight = null;
  }
}