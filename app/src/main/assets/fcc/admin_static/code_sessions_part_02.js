function compactTokens(tokens) { "use strict";
  let value = tokens;
  let unit = 0;
  const units = ["", "K", "M", "B"];
  while (value >= 1000 && unit < units.length - 1) {
    value /= 1000;
    unit += 1;
  }
  let rounded = Math.round(value * 10) / 10;
  if (rounded >= 1000 && unit < units.length - 1) {
    rounded /= 1000;
    unit += 1;
  }
  return `${rounded}${units[unit]}`;
}

function renderContextUsage(record) { "use strict";
  const node = root.querySelector("#codeContextUsage"),
    used = record?.session?.context_used_tokens;
  if (!node || !Number.isInteger(used) || used < 0) {
    if (node) {
      node.hidden = true;
      node.textContent = "";
      node.removeAttribute("title");
      node.removeAttribute("aria-label");
    }
    return;
  }
  const maximum = catalog.find(
      (model) => model.id === record.session.model,
    )?.context_window_tokens,
    knownMaximum = Number.isInteger(maximum) && maximum > 0,
    percentage = knownMaximum ? Math.round((used / maximum) * 100) : null,
    exactUsed = used.toLocaleString("en-US");
  node.textContent = knownMaximum
    ? `${compactTokens(used)} / ${compactTokens(maximum)} (${percentage}%)`
    : compactTokens(used);
  const description = knownMaximum
    ? `Context used: ${exactUsed} of ${maximum.toLocaleString("en-US")} tokens (${percentage}%)`
    : `Context used: ${exactUsed} tokens`;
  node.title = description;
  node.setAttribute("aria-label", description);
  node.hidden = false;
}

function mergeEntries(target, entries, version) { "use strict";
  for (const value of entries || []) {
    if ((target.get(value.id)?.version ?? -1) <= version)
      target.set(value.id, { value, version });
  }
}