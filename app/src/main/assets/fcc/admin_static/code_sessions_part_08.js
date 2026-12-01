async function synchronize(readyData) { "use strict";
  const token = ++syncToken;
  synchronized = false;
  connected = true;
  clearTimeout(retryTimer);
  retryTimer = null;
  if (epoch !== readyData.epoch) {
    if (epoch) {
      catalogVersion = null;
      catalogTarget = null;
      catalogLoaded = false;
      catalogPhase = "starting";
    }
    epoch = readyData.epoch;
    records.clear();
    providerDraft = null;
    deleted.clear();
    rendered = null;
  }
  const included = new Set(
    readyData.sessions.map((summary) => summary.session_id),
  );
  for (const record of records.values()) {
    if (
      !included.has(record.id) &&
      busy(record) &&
      record.cursor <= readyData.cursor
    ) {
      // The run is no longer active; detail supplies its actual outcome.
      record.run = null;
      record.loaded = false;
      record.cursor = readyData.cursor;
    }
  }
  for (const summary of readyData.sessions)
    merge({ ...summary, cursor: readyData.cursor });
  render();
  void bootstrap();
  try {
    const results = await Promise.allSettled([
      list(),
      selected ? detail(selected) : Promise.resolve(),
    ]);
    if (token !== syncToken || !connected) return;
    for (const result of results)
      if (result.status === "rejected") throw result.reason;
    synchronized = true;
    syncNotice = "";
    for (const id of records.keys()) if (saved(id).pending) void deliver(id);
  } catch (error) {
    if (token === syncToken) restart(error.message);
  }
  render();
}