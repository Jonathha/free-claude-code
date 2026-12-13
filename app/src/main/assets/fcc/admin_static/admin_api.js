const adminHeaders = (() => {
  let code;
  return (path) => {
    if (!document.querySelector('meta[name="fcc-admin-auth"]')) return {};
    const target = new URL(path, location.href);
    if (target.origin !== location.origin || target.hostname !== "127.0.0.1" ||
        !target.pathname.startsWith("/admin/api/")) throw new Error("Destino administrativo inválido.");
    if (code === undefined) {
      code = (window.prompt("Informe o código exibido em Servidor no FCC.") || "").replace(/\s/g, "").toLowerCase();
    }
    if (!/^[0-9a-f]{20}$/.test(code)) throw new Error("Código inválido. Recarregue o painel.");
    return { "X-FCC-Admin": code };
  };
})();

async function api(path, options = {}) {
  const response = await fetch(path, {
    ...options,
    headers: { "Content-Type": "application/json", ...(options.headers || {}), ...adminHeaders(path) },
    redirect: "error",
    cache: "no-store",
  });
  if (!response.ok) {
    let detail = "";
    try {
      const payload = await response.json();
      detail = typeof payload.detail === "string" ? payload.detail : "";
    } catch {
      // The status remains useful when an upstream proxy returns a non-JSON page.
    }
    const error = new Error(detail || `${response.status} ${response.statusText}`);
    error.status = response.status;
    throw error;
  }
  return response.json();
}
