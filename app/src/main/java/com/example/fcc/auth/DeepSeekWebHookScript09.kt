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
            if (!window.__fccFileTransport || window.__fccFileTransport.cards().length !== 0) {
              fail('FCC_FILE: Há um anexo anterior ou o controlador de arquivos está indisponível.');
              return;
            }
            if (promptText.length >= $DEEPSEEK_FILE_PASTE_MIN_CHARS) {
              if (!window.__fccFileTransport.start(job, ta, promptText)) {
                fail('FCC_FILE: Não foi possível iniciar a colagem do texto extenso em um compositor vazio.');
                return;
              }
              if (stopped) return;
              filePoll = setInterval(schedule, 250);
              setDeadline(60000);
            } else {
              fill(ta);
              if (stopped) return;
              setDeadline(15000);
            }
            schedule();
            return;
          }
          if (!job.fileState && window.__fccActiveReqId !== reqId) { stop(); return; }
          if (job.fileState && window.__fccActiveReqId && window.__fccActiveReqId !== reqId) {
            fail('FCC_FILE: Outra solicitação está ativa no DeepSeek.');
            return;
          }
          var btn = findSendButton(ta);
          var buttonReady = !!btn && !isDisabledBtn(btn);
          var file = window.__fccFileTransport.inspect(job, ta, buttonReady);
          if (file.error) { fail('FCC_FILE: ' + file.error); return; }
          if (job.fileState) {
            if (!file.id && !file.text) {
              if (expired) fail('FCC_FILE: Tempo esgotado sem confirmação do arquivo e do botão de envio.');
              return;
            }
            if (file.id) {
              if (!bridge.claimFileSubmission(reqId, file.id)) {
                fail('FCC_FILE: Não foi possível guardar a identidade do arquivo.');
                return;
              }
              window.__fccSubmittedFile = { reqId: reqId, id: file.id };
            } else if (!bridge.claimSubmission(reqId)) { stop(); return; }
          } else {
            if (ta.value !== promptText) {
              if (expired) fail('DeepSeek Web: o conteúdo ou botão de envio não confirmado.');
              return;
            }
            if (!buttonReady) {
              if (expired) fail('DeepSeek Web: o botão de envio não ficou disponível após aguardar o processamento.');
              return;
            }
            if (!bridge.claimSubmission(reqId)) { stop(); return; }
          }
          window.__fccActiveReqId = reqId;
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
