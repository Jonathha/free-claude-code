package com.example.fcc.auth

import com.example.fcc.model.ReasoningPreference

internal fun ReasoningPreference.enablesDeepSeekWebDeepThink(): Boolean = when (this) {
    ReasoningPreference.HIGH, ReasoningPreference.XHIGH, ReasoningPreference.MAX -> true
    else -> false
}

// Search for the control next to the composer, not the native thinking panel or an SVG.
internal val DEEPSEEK_DEEP_THINK_JS = """
(function() {
  if (typeof window.__fccEnsureDeepThink === 'function') return;

  function namedToggle(el) {
    return [el.getAttribute('aria-label'), el.getAttribute('title'), el.textContent].some(function(label) {
      return /^(deep\s*think|深度思考)$/i.test((label || '').trim());
    });
  }
  function visible(el) {
    var rect = el.getBoundingClientRect(), style = getComputedStyle(el);
    return el.isConnected && rect.width > 0 && rect.height > 0 &&
      style.visibility !== 'hidden' && style.display !== 'none';
  }
  function findToggle(composer) {
    for (var scope = composer.parentElement, depth = 0;
         scope && scope !== document.body && depth < 8; scope = scope.parentElement, depth++) {
      var found = Array.from(scope.querySelectorAll('[aria-pressed]')).filter(function(el) {
        return namedToggle(el) && visible(el);
      });
      if (found.length === 1) return found[0];
      if (found.length > 1) return false;
    }
    return null;
  }

  window.__fccEnsureDeepThink = function(composer, enabled, request, confirmOnly) {
    if (!composer || typeof enabled !== 'boolean') return 'missing';
    var button = findToggle(composer);
    if (button === false) return 'ambiguous';
    // The main composer can become hidden while a native editor is open.
    if (!button && confirmOnly && request.confirmed && request.confirmed.isConnected &&
        composer.isConnected && namedToggle(request.confirmed)) button = request.confirmed;
    if (!button) return 'missing';
    var pressed = button.getAttribute('aria-pressed');
    if (pressed !== 'true' && pressed !== 'false') return 'invalid';
    if ((pressed === 'true') === enabled) {
      request.confirmed = button;
      return 'ready';
    }
    if (confirmOnly) return 'mismatch';
    if (request.clicked) return 'pending';
    if (button.disabled || button.getAttribute('aria-disabled') === 'true' ||
        button.getAttribute('data-disabled') === 'true' ||
        getComputedStyle(button).pointerEvents === 'none') return 'disabled';
    request.clicked = true;
    try { button.click(); return 'pending'; }
    catch (error) { return 'failed'; }
  };
})();
""".trimIndent()
