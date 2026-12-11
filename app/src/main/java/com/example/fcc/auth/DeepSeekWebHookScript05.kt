package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_5 = """      }
      return xhrSend.apply(xhr, arguments);
    };
  }

  window.__fccCancelPendingSend = function(reqId) {
    if (window.__fccCompletionModeCheck && window.__fccCompletionModeCheck.reqId === reqId) {
      window.__fccCompletionModeCheck = null;
    }
    var pending = window.__fccPendingSend;
    if (pending && pending.reqId === reqId) pending.stop();
    if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
    if (window.__fccEditRequestId === reqId) window.__fccEditRequestId = null;
    if (window.__fccSubmittedFile && window.__fccSubmittedFile.reqId === reqId) window.__fccSubmittedFile = null;
  };

  window.__fccSendPrompt = function(reqId, promptText, continueChatId, deepThinkEnabled) {
    try {
      if (!window.FccDeepSeekBg || !window.FccDeepSeekBg.isRequestActive(reqId)) return;
      if (location.origin !== 'https://chat.deepseek.com') {
        window.FccDeepSeekBg.onStreamError(reqId, 'Origem do DeepSeek incompatível.');
        return;
      }
      function inExpectedChat() {
        if (location.origin !== 'https://chat.deepseek.com') return false;
        var path = location.pathname.replace(/\/$/, '');
        return continueChatId ? path === '/a/chat/s/' + continueChatId : path.indexOf('/a/chat/s/') !== 0;
      }
      var previous = window.__fccPendingSend;
      if (previous && previous.reqId === reqId) return;
      if (previous) window.__fccCancelPendingSend(previous.reqId);
      var rawToken = '';
      try {
        rawToken = localStorage.getItem('userToken') || '';
      } catch (e) {}
      if (location.pathname && (location.pathname.indexOf('sign_in') !== -1 || location.pathname.indexOf('/login') !== -1)) {
        window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, '${AUTH_ERR_PREFIX}Sessão DeepSeek Web expirada. Conecte novamente.');
        return;
      }
      if (!rawToken) {
        window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, 'DeepSeek Web: armazenamento da sessão indisponível.');
        return;
      }

"""
