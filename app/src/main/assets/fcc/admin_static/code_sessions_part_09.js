function restart(message = "Reconnecting…") { "use strict";
  if (feed) feed.close();
  feed = null;
  connected = false;
  synchronized = false;
  ++syncToken;
  syncNotice = message;
  if (retryTimer === null)
    retryTimer = setTimeout(() => {
      retryTimer = null;
      connect();
    }, 1000);
  render();
}

function connect() { "use strict";
  if (feed || retryTimer !== null) return;
  const source = new EventSource(`${base}/events`);
  feed = source;
  source.addEventListener("feed.ready", (event) => {
    if (feed === source) void synchronize(JSON.parse(event.data));
  });
  for (const type of [
    "session.updated",
    "session.deleted",
    "run.updated",
    "item.updated",
    "prompt.updated",
    "session.notice",
  ])
    source.addEventListener(type, (event) => {
      if (feed === source) receive(type, event);
    });
  const disconnected = () => {
    if (feed !== source) return;
    restart();
    // A stopped store cannot open its event feed. Read its availability
    // so that the retry screen can explain why it is unavailable.
    void bootstrap();
  };
  source.addEventListener("feed.resync_required", disconnected);
  source.onerror = disconnected;
}

function replaceDeletedRoute(id) { "use strict";
  const view = root?.closest(".admin-view");
  if (
    !view ||
    view.hidden ||
    window.location.pathname !== `/admin/code/${id}`
  )
    return false;
  history.replaceState({}, "", "/admin/code");
  return true;
}