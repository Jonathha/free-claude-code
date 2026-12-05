package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_7 = """      var attempts = 0;
      var poll = setInterval(function() {
        attempts++;
        if (!window.FccDeepSeekBg.isRequestActive(reqId)) { clearInterval(poll); return; }
        if (location.pathname && (location.pathname.indexOf('sign_in') !== -1 || location.pathname.indexOf('/login') !== -1)) {
          clearInterval(poll);
          window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, '${AUTH_ERR_PREFIX}Sessão DeepSeek Web expirada. Conecte novamente.');
          return;
        }
        if (!inExpectedChat()) {
          if (attempts >= 8) {
            clearInterval(poll);
            window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, 'O chat do DeepSeek mudou antes do envio (' + location.pathname + '). Tente novamente.');
          }
          return;
        }
        var ta = findComposerTextarea();
        if (ta) {
          var searchState = typeof window.__fccEnsureSearchOff === 'function'
            ? window.__fccEnsureSearchOff() : 'missing';
          if (searchState !== 'off') {
            if (attempts >= 32) {
              clearInterval(poll);
              window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(
                reqId, 'Não foi possível confirmar o modo Search desativado (' + searchState + ').'
              );
            }
            return;
          }
          clearInterval(poll);
"""
