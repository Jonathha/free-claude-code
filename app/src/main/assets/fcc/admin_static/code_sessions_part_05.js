async function list(cursor = null) { "use strict";
  const requestEpoch = epoch,
    token = syncToken,
    route = viewToken,
    search = query,
    request = ++libraryToken;
  const params = new URLSearchParams({ query: search });
  if (cursor) params.set("cursor", cursor);
  const data = await api(`${base}/sessions?${params}`);
  if (
    requestEpoch !== epoch ||
    data.epoch !== epoch ||
    token !== syncToken ||
    route !== viewToken ||
    search !== query ||
    request !== libraryToken
  )
    return;
  const ids = cursor ? [...visibleIds] : [];
  for (const session of data.sessions) {
    if (deleted.has(session.id)) continue;
    const record = get(session.id);
    if (
      (!record.session || session.revision >= record.session.revision) &&
      record.cursor <= data.cursor
    )
      record.session = session;
    if (!ids.includes(session.id)) ids.push(session.id);
  }
  visibleIds = ids;
  nextCursor = data.next_cursor;
  render();
}

async function refreshLibrary() { "use strict";
  listAgain = true;
  if (listFlight) return listFlight;
  listFlight = (async () => {
    while (listAgain && !selected) {
      listAgain = false;
      try {
        await list();
      } catch (error) {
        restart(error.message);
        break;
      }
    }
  })();
  try {
    await listFlight;
  } finally {
    listFlight = null;
  }
}