package com.example.fcc.auth

/** Desativa o Search real do site, uma vez por controle, e confirma via aria-pressed. */
internal val DEEPSEEK_SEARCH_GUARD_JS = """(function() {
  if (typeof window.__fccEnsureSearchOff === 'function') return;
  var clickedButton = null;
  function findSearchToggle() {
    var nodes = document.querySelectorAll('.ds-toggle-button[aria-pressed]');
    var found = null;
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i], rect = el.getBoundingClientRect();
      if (rect.width <= 0 || rect.height <= 0 || (el.textContent || '').trim() !== 'Search') continue;
      if (found) return null;
      found = el;
    }
    return found;
  }
  window.__fccEnsureSearchOff = function() {
    var button = findSearchToggle();
    if (!button) return 'missing';
    var pressed = button.getAttribute('aria-pressed');
    if (pressed === 'false') { clickedButton = null; return 'off'; }
    if (pressed !== 'true') return 'invalid';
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
