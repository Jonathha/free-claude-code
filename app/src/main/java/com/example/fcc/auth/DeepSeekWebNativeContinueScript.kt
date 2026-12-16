package com.example.fcc.auth

/** Uses the site's normal Continue control only, scoped to the latest virtual-list message. */
internal val DEEPSEEK_NATIVE_CONTINUE_JS = """(function() {
  window.__fccNativeContinue = function(reqId, chatId, messageId, probeOnly) {
    if (location.origin !== 'https://chat.deepseek.com' ||
        location.pathname.replace(/\/$/, '') !== '/a/chat/s/' + chatId) return 'wrong_chat';
    var bridge = window.FccDeepSeekBg;
    if (!probeOnly && (!bridge || !bridge.isRequestActive(reqId))) return 'inactive';
    var allRows = Array.from(document.querySelectorAll('.ds-virtual-list-visible-items > [data-virtual-list-item-key]'));
    function visible(el) {
      if (!el || !el.isConnected || !el.getClientRects().length) return false;
      var style = getComputedStyle(el);
      return style.display !== 'none' && style.visibility !== 'hidden' && style.visibility !== 'collapse';
    }
    var rows = allRows.filter(visible);
    var matched = rows.filter(function(row) { return row.getAttribute('data-virtual-list-item-key') === messageId; });
    if (matched.length > 1) return 'ambiguous';
    if (matched.length !== 1) return 'missing';
    var row = matched[0];
    var messageRows = rows.filter(function(candidate) { return candidate.parentElement === row.parentElement; });
    if (messageRows[messageRows.length - 1] !== row) return 'wrong_message';
    var answer = Array.from(row.querySelectorAll('.ds-message .ds-assistant-message-main-content')).filter(visible);
    if (answer.length !== 1 || !(answer[0].textContent || '').trim()) return 'missing';
    var currentText = answer[0].textContent;
    var last = window.__fccNativeContinueAnchor;
    if (last && last.chatId === chatId && last.messageId === messageId && last.text === currentText) return 'stale';
    var buttons = Array.from(row.querySelectorAll('button,[role="button"]')).filter(function(el) {
      var labels = [el.getAttribute('aria-label'), el.textContent];
      return visible(el) && labels.some(function(label) {
        var normalized = (label || '').trim().toLowerCase();
        return normalized === 'continue' || normalized === 'continuar';
      });
    });
    if (buttons.length !== 1) return buttons.length > 1 ? 'ambiguous' : 'missing';
    var button = buttons[0];
    if (button.disabled || button.getAttribute('aria-disabled') === 'true' ||
        button.getAttribute('data-disabled') === 'true' || button.classList.contains('ds-button--disabled') ||
        getComputedStyle(button).pointerEvents === 'none') return 'disabled';
    if (probeOnly) return 'available';
    if (window.__fccActiveReqId || !bridge.claimContinuation(reqId)) return 'inactive';
    window.__fccContinueRequestId = reqId;
    window.__fccActiveReqId = reqId;
    try {
      window.__fccNativeContinueAnchor = { chatId: chatId, messageId: messageId, text: currentText };
      button.click();
      return 'started';
    }
    catch (_) {
      if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
      if (window.__fccContinueRequestId === reqId) window.__fccContinueRequestId = null;
      return 'failed';
    }
  };
})();"""
