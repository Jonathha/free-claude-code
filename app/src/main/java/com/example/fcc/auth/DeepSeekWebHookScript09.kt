package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_9 = """      var deepThinkCheck = {};
      function check(expired) {
        if (stopped) return;
        if (!bridge.isRequestActive(reqId)) { window.__fccCancelPendingSend(reqId); return; }
        try {
          if (location.pathname && (location.pathname.indexOf('sign_in') !== -1 || location.pathname.indexOf('/login') !== -1)) {
            fail('${AUTH_ERR_PREFIX}Sessão DeepSeek Web expirada. Conecte novamente.');
            return;
          }
          if (!inExpectedChat()) {
            if (expired || phase === 'send') fail('O chat remoto mudou antes do envio.');
            return;
          }
          var ta = findComposerTextarea();
          if (!ta) {
            if (expired) fail('DeepSeek Web: campo de mensagem ausente ou ambíguo.');
            return;
          }
          var searchState = typeof window.__fccEnsureSearchOff === 'function'
            ? window.__fccEnsureSearchOff(findComposerBox(ta)) : 'missing';
          if (searchState !== 'off') {
            if (expired) fail('Não foi possível confirmar o modo Search desativado (' + searchState + ').');
            return;
          }
          var deepThinkState = typeof window.__fccEnsureDeepThink === 'function'
            ? window.__fccEnsureDeepThink(ta, deepThinkEnabled, deepThinkCheck, phase === 'send') : 'missing';
          if (deepThinkState !== 'ready') {
            if (expired) fail('Não foi possível confirmar o estado do DeepThink (' + deepThinkState + ').');
            return;
          }
          if (phase === 'composer') {
            phase = 'send';
            fill(ta);
            if (stopped) return;
            // The native composer may still be processing content or attachments.
            setDeadline(15000);
            schedule();
            return;
          }
          if (window.__fccActiveReqId !== reqId) { stop(); return; }
          var btn = findSendButton(ta);
          if (ta.value !== promptText) {
            if (expired) fail('DeepSeek Web: o conteúdo foi alterado pelo compositor; o anexo não pôde ser confirmado.');
            return;
          }
          if (!btn || isDisabledBtn(btn)) {
            if (expired) fail('DeepSeek Web: o botão de envio não ficou disponível após aguardar o processamento.');
            return;
          }
          if (!bridge.claimSubmission(reqId)) { stop(); return; }
          stop();
          bridge.onDiag(reqId, 'enviando por botao do chat');
          btn.click();
        } catch (error) {
          fail(String(error && error.message || error));
        }
      }
      window.__fccPendingSend = job;
      try {
        observer = new MutationObserver(schedule);
        observer.observe(document.documentElement, {
          childList: true, subtree: true, characterData: true, attributes: true,
          attributeFilter: ['class', 'style', 'hidden', 'disabled', 'readonly', 'aria-disabled',
            'data-disabled', 'aria-pressed', 'aria-label', 'title', 'role']
        });
        events.forEach(function(name) { document.addEventListener(name, schedule, true); });
        window.addEventListener('resize', schedule);
        window.addEventListener('popstate', schedule);
        bridge.onDiag(reqId, 'aguardando interface do DeepSeek');
        setDeadline(8000);
        check(false);
      } catch (error) {
        fail(String(error && error.message || error));
      }
    } catch (e) {
      window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, String(e && e.message || e));
    }
  };
})();
"""
