package com.example.fcc.auth

/** Desativa o Search real do site, uma vez por controle, e confirma via aria-pressed. */
internal val DEEPSEEK_SEARCH_GUARD_JS = """(function() {
  if (typeof window.__fccEnsureSearchOff === 'function') return;
  var clickedButton = null;
  function findSearchToggle(scope, selector) {
    var nodes = scope.querySelectorAll(selector);
    var found = null;
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      if (!el.isConnected) continue;
      var labels = [el.getAttribute('aria-label'), el.getAttribute('title'), el.textContent];
      if (!labels.some(function(label) {
        return /^(search|web search|pesquisa|pesquisar|pesquisa web|busca|buscar|pesquisa na web|buscar na web|搜索|联网搜索|智能搜索)$/i
          .test((label || '').replace(/\s+/g, ' ').trim());
      })) continue;
      if (found) return 'ambiguous';
      found = el;
    }
    return found;
  }
  function isVisible(button) {
    if (button.closest('[hidden], [aria-hidden="true"]')) return false;
    for (var parent = button; parent; parent = parent.parentElement) {
      var style = getComputedStyle(parent);
      if (style.visibility === 'hidden' || style.display === 'none') return false;
    }
    return true;
  }
  window.__fccEnsureSearchOff = function(composer) {
    var button = null;
    for (var scope = composer, depth = 0; scope && depth < 8; scope = scope.parentElement, depth++) {
      button = findSearchToggle(scope, '.ds-toggle-button,button,[role="button"]');
      if (button !== null) break;
    }
    if (button === null) button = findSearchToggle(document, '.ds-toggle-button[aria-pressed]');
    if (button === 'ambiguous') return 'ambiguous';
    if (!button) return 'missing';
    var pressed = button.getAttribute('aria-pressed');
    if (pressed === null) return 'no-state';
    if (pressed === 'false') { clickedButton = null; return 'off'; }
    if (pressed !== 'true') return 'invalid';
    if (!isVisible(button)) return 'hidden-on';
    if (clickedButton === button) return 'pending';
    clickedButton = button;
    try { button.click(); return 'pending'; }
    catch (e) { clickedButton = null; return 'failed'; }
  };
  var observer = null, expiry = null;
  function stop() {
    if (observer) { observer.disconnect(); observer = null; }
    if (expiry) { clearTimeout(expiry); expiry = null; }
  }
  function verify() {
    if (window.__fccEnsureSearchOff() === 'off') stop();
  }
  function start() {
    if (!document.documentElement) return;
    observer = new MutationObserver(verify);
    observer.observe(document.documentElement, {
      childList: true, subtree: true, attributes: true, attributeFilter: ['aria-pressed']
    });
    expiry = setTimeout(stop, 8000);
    verify();
  }
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', start, { once: true });
  } else start();
})();"""
