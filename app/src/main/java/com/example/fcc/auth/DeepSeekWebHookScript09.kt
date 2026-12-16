package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_9 = """      var deepThinkCheck = {};
      function reportSearchFailure(ta) {
        try {
          var composer = ta ? findComposerBox(ta) : null;
          var textareas = document.querySelectorAll('textarea');
          var visibleTextareas = 0;
          for (var t = 0; t < textareas.length; t++) {
            var bounds = textareas[t].getBoundingClientRect();
            var textareaStyle = getComputedStyle(textareas[t]);
            if (bounds.width > 0 && bounds.height > 0 &&
                textareaStyle.display !== 'none' && textareaStyle.visibility !== 'hidden') visibleTextareas++;
          }
          var controls = document.querySelectorAll('button, [role="button"], [role="switch"]');
          var counts = { scoped: 0, labelled: 0, outside: 0, off: 0, on: 0,
            noState: 0, hidden: 0, checked: 0, pressedControls: 0, legacy: 0 };
          for (var i = 0; i < controls.length && i < 200; i++) {
            var control = controls[i];
            var inComposer = !!composer && composer.contains(control);
            if (inComposer) counts.scoped++;
            if (control.hasAttribute('aria-pressed')) counts.pressedControls++;
            if (control.classList.contains('ds-toggle-button')) counts.legacy++;
            var labels = [control.getAttribute('aria-label'), control.getAttribute('title'), control.textContent];
            var isSearch = labels.some(function(label) {
              return /^(search|web search|pesquisa|pesquisar|pesquisa web|busca|buscar|pesquisa na web|buscar na web|搜索|联网搜索|智能搜索)$/i
                .test((label || '').replace(/\s+/g, ' ').trim());
            });
            if (!isSearch) continue;
            counts.labelled++;
            if (!inComposer) counts.outside++;
            var pressed = control.getAttribute('aria-pressed');
            if (pressed === 'false') counts.off++;
            else if (pressed === 'true') counts.on++;
            else counts.noState++;
            if (control.hasAttribute('aria-checked')) counts.checked++;
            var hidden = !!control.closest('[hidden], [aria-hidden="true"]');
            for (var parent = control; parent && !hidden; parent = parent.parentElement) {
              var style = getComputedStyle(parent);
              hidden = style.display === 'none' || style.visibility === 'hidden';
            }
            if (hidden) counts.hidden++;
          }
          var summary = 'phase=' + phase + ' ready=' + document.readyState +
            ' visibility=' + document.visibilityState + ' body=' + !!document.body +
            ' bodyChildren=' + (document.body ? document.body.childElementCount : 0) +
            ' textareas=' + textareas.length + ' visibleTextareas=' + visibleTextareas +
            ' controls=' + controls.length + ' scoped=' + counts.scoped +
            ' pressedControls=' + counts.pressedControls + ' legacy=' + counts.legacy +
            ' searchLabels=' + counts.labelled + ' outside=' + counts.outside +
            ' off=' + counts.off + ' on=' + counts.on + ' noState=' + counts.noState +
            ' hidden=' + counts.hidden + ' checked=' + counts.checked;
          bridge.onSearchDiagnostic(reqId, summary);
        } catch (ignored) {}
      }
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
            if (expired) {
              reportSearchFailure(null);
              fail('DeepSeek Web: campo de mensagem ausente ou ambíguo.');
            }
            return;
          }
          var searchState = typeof window.__fccEnsureSearchOff === 'function'
            ? window.__fccEnsureSearchOff(findComposerBox(ta)) : 'missing';
          var searchNeedsModeCheck = searchState === 'missing' || searchState === 'no-state';
          if (searchState !== 'off' && !searchNeedsModeCheck) {
            if (expired) {
              reportSearchFailure(ta);
              fail('Não foi possível confirmar o modo Search desativado (' + searchState + ').');
            }
            return;
          }
          var deepThinkState = typeof window.__fccEnsureDeepThink === 'function'
            ? window.__fccEnsureDeepThink(ta, deepThinkEnabled, deepThinkCheck, phase === 'send') : 'missing';
          var thinkingNeedsModeCheck = deepThinkState === 'missing' || deepThinkState === 'no-state';
          if (deepThinkState !== 'ready' && !thinkingNeedsModeCheck) {
            if (expired) fail('Não foi possível confirmar o estado do DeepThink (' + deepThinkState + ').');
            return;
          }
          if (phase === 'composer') {
            phase = 'send';
            if (!window.__fccFileTransport || window.__fccFileTransport.cards().length !== 0) {
              fail('FCC_FILE: Há um anexo anterior ou o controlador de arquivos está indisponível.');
              return;
            }
            if (!window.__fccFileTransport.start(job, ta, promptText, fill)) {
              fail('FCC_FILE: Não foi possível iniciar a colagem em um compositor vazio.');
              return;
            }
            if (stopped) return;
            filePoll = setInterval(schedule, 250);
            setDeadline(60000);
            schedule();
            return;
          }
          if (window.__fccActiveReqId && window.__fccActiveReqId !== reqId) {
            fail('FCC_FILE: Outra solicitação está ativa no DeepSeek.');
            return;
          }
          var btn = findSendButton(ta);
          var buttonReady = !!btn && !isDisabledBtn(btn);
          var file = window.__fccFileTransport.inspect(job, ta, buttonReady);
          if (file.error) { fail('FCC_FILE: ' + file.error); return; }
          if (!file.id && !file.text) {
            if (expired) fail('FCC_FILE: Tempo esgotado sem confirmação do conteúdo e do botão de envio.');
            return;
          }
          if (searchNeedsModeCheck || thinkingNeedsModeCheck) {
            window.__fccCompletionModeCheck = {
              reqId: reqId, prompt: file.id ? null : ta.value, fileId: file.id,
              deepThinkEnabled: deepThinkEnabled, finished: false
            };
          } else if (file.id) {
            if (!bridge.claimFileSubmission(reqId, file.id)) {
              fail('FCC_FILE: Não foi possível guardar a identidade do arquivo.');
              return;
            }
            window.__fccSubmittedFile = { reqId: reqId, id: file.id };
          } else if (!bridge.claimSubmission(reqId)) { stop(); return; }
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
