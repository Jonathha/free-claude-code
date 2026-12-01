async function detail(id, before = null) { "use strict";
  const requestEpoch = epoch,
    token = viewToken,
    connection = syncToken;
  const params = new URLSearchParams();
  if (before) params.set("before", before);
  else
    // Reconcile unfinished entries even after they fall outside the newest page.
    for (const { value } of get(id).items.values())
      if (!value.complete) params.append("include_item_ids", value.id);
  let data;
  try {
    data = await api(
      `${base}/sessions/${id}${before ? "/items" : ""}?${params}`,
    );
  } catch (error) {
    if (token !== viewToken || connection !== syncToken || selected !== id)
      return;
    if (error.status === 404) {
      removeDeletedSession(id, "This session was deleted.");
      render();
      return;
    }
    throw error;
  }
  if (
    requestEpoch !== epoch ||
    data.epoch !== epoch ||
    token !== viewToken ||
    connection !== syncToken ||
    selected !== id ||
    deleted.has(id)
  )
    return;
  const outputChanged = merge(data);
  const record = get(id);
  record.loaded = true;
  record.nextBefore = data.next_before;
  render(!before && outputChanged);
}

function olderCatalog(candidate, version = catalogTarget) { "use strict";
  return candidate && version && (candidate.generation_id < version.generation_id ||
    (candidate.generation_id === version.generation_id && candidate.catalog_revision < version.catalog_revision));
}