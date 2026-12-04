package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_5 = """      }
      return xhrSend.apply(xhr, arguments);
    };
  }

  window.__fccSendPrompt = function(reqId, promptText, continueChatId) {
    try {
      var rawToken = '';
      try {
        rawToken = localStorage.getItem('userToken') || '';
      } catch (e) {}
      if (!rawToken) {
        window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, '${AUTH_ERR_PREFIX}Conta DeepSeek Web desconectada. Faça login novamente.');
        return;
      }
      if (location.pathname && (location.pathname.indexOf('sign_in') !== -1 || location.pathname.indexOf('/login') !== -1)) {
        window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, '${AUTH_ERR_PREFIX}Sessão DeepSeek Web expirada. Conecte novamente.');
        return;
      }

"""
