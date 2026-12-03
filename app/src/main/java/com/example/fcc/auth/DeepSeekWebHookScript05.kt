package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_5 = """      }
      return xhrSend.apply(xhr, arguments);
    };
  }

  window.__fccSendPrompt = function(reqId, promptText, thinkingEnabled, cfgToken, continueChatId) {
    try {
      var rawToken = '';
      try {
        rawToken = localStorage.getItem('userToken') || '';
        if (!rawToken && cfgToken) {
          localStorage.setItem('userToken', JSON.stringify({ value: cfgToken, __version: '0' }));
          rawToken = localStorage.getItem('userToken') || '';
        }
      } catch (e) {}
      if (!rawToken) {
        window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, '${AUTH_ERR_PREFIX}Conta DeepSeek Web desconectada. Faça login novamente.');
        return;
      }
      if (location.pathname && (location.pathname.indexOf('sign_in') !== -1 || location.pathname.indexOf('/login') !== -1)) {
        window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, '${AUTH_ERR_PREFIX}Sessão DeepSeek Web expirada. Conecte novamente.');
        return;
      }

      function clickNewChatIfInSession() {
        if (location.pathname && location.pathname.indexOf('/a/chat/s/') !== -1) {
          var homeLink = document.querySelector('a[href="/"]');
          if (homeLink) {
            homeLink.click();
            return true;
          }
          var btns = document.querySelectorAll('button, a, [role="button"]');
          for (var i = 0; i < btns.length; i++) {
            var b = btns[i];
            var label = ((b.getAttribute('aria-label') || '') + ' ' + (b.getAttribute('title') || '') + ' ' + (b.innerText || '')).toLowerCase();
            if (label.indexOf('new chat') !== -1 || label.indexOf('novo chat') !== -1 ||
                label.indexOf('nova conversa') !== -1 || label.indexOf('新对话') !== -1 ||
                label.indexOf('开启新对话') !== -1) {
              b.click();
              return true;
            }
          }
        }
        return false;
      }
"""
