function merge(data) { "use strict";
  if (data.epoch !== epoch) return;
  const id = data.session_id || data.session?.id;
  if (!id || deleted.has(id)) return;
  const record = get(id),
    version = data.version;
  if (version >= record.version) {
    if (!record.session || data.session.revision >= record.session.revision)
      record.session = data.session;
    record.run = data.run;
    if (data.active_review_ids)
      record.activeReviewIds = new Set(data.active_review_ids);
    record.version = version;
    record.cursor = Math.max(record.cursor, data.cursor || 0);
    if (record.run) accepted(id, record.run.id);
  }
  mergeEntries(
    record.runs,
    [...(data.runs || []), ...(data.run ? [data.run] : [])],
    version,
  );
  const items = data.item ? [data.item] : data.items || [],
    outputChanged =
      id === selected &&
      items.some((item) => {
        const previous = record.items.get(item.id);
        return (
          item.run_id === record.run?.id &&
          version > (previous?.version ?? -1) &&
          ["kind", "title", "text", "html", "detail", "complete"].some(
            (key) => previous?.value[key] !== item[key],
          )
        );
      });
  mergeEntries(record.items, items, version);
  const prompts = data.prompt ? [data.prompt] : data.prompts || [];
  mergeEntries(record.prompts, prompts, version);
  for (const prompt of prompts) {
    if ((record.activePrompts.get(prompt.id)?.version ?? -1) <= version)
      record.activePrompts.set(prompt.id, {
        active: ["pending", "answering"].includes(prompt.status),
        version,
      });
  }
  if (data.active_prompt_ids) {
    const active = new Set(data.active_prompt_ids);
    for (const promptId of new Set([
      ...record.activePrompts.keys(),
      ...active,
    ])) {
      if ((record.activePrompts.get(promptId)?.version ?? -1) <= version)
        record.activePrompts.set(promptId, {
          active: active.has(promptId),
          version,
        });
    }
  }
  return outputChanged;
}