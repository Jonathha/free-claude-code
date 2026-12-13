// Offline UI contract only. No server or network.
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";
const src = readFileSync(new URL("../app/src/main/assets/fcc/admin_static/admin_api.js", import.meta.url), "utf8");
for (const embedded of [false, true]) {
    const sent = [];
    let prompts = 0;
    const location = new URL("http://127.0.0.1:8082/admin");
    const ui = vm.createContext({
        URL, location, document: { querySelector: () => embedded },
        window: { prompt() { prompts++; return "0000 1111 2222 3333 4444"; } },
        fetch(path, options) {
            sent.push({ path, options });
            return { ok: true, json: () => ({}) };
        },
    });
    vm.runInContext(src, ui);
    await ui.api("/admin/api/status");
    await ui.api("/admin/api/models", { headers: { Accept: "application/json" } });
    assert.equal(prompts, Number(embedded));
    assert.equal(sent[1].options.headers.Accept, "application/json");
    for (const { path, options } of sent) {
        assert.equal(options.headers["X-FCC-Admin"], embedded ? "00001111222233334444" : undefined);
        assert.equal(options.cache, "no-store");
        assert.equal(path.includes("00001111"), false);
    }
    if (embedded) {
        await assert.rejects(ui.api("https://example.org/admin/api/status"));
        assert.equal(sent.length, 2);
    }
}
console.log("FCC and embedded panel UI contracts passed");
