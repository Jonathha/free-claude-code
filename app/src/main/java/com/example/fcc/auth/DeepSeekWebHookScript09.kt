package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_9 = """            }
          }, 30000);

          var sendTries = 0;
          var sendTimer = setInterval(function() {
            sendTries++;
            if (window.__fccActiveReqId !== reqId || !window.FccDeepSeekBg.isRequestActive(reqId)) {
              clearInterval(sendTimer);
              return;
            }
            if (!inExpectedChat()) {
              clearInterval(sendTimer);
              window.__fccActiveReqId = null;
              window.FccDeepSeekBg.onStreamError(reqId, 'O chat remoto mudou antes do envio.');
              return;
            }
            ta = findComposerTextarea();
            var btn = ta ? findSendButton(ta) : null;
            if (btn && !isDisabledBtn(btn) && ta.value === promptText) {
              var searchState = typeof window.__fccEnsureSearchOff === 'function'
                ? window.__fccEnsureSearchOff() : 'missing';
              if (searchState !== 'off') {
                if (sendTries >= 20) {
                  clearInterval(sendTimer);
                  window.__fccActiveReqId = null;
                  window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(
                    reqId, 'O modo Search foi reativado antes do envio (' + searchState + ').'
                  );
                }
                return;
              }
              clearInterval(sendTimer);
              if (!window.FccDeepSeekBg.claimSubmission(reqId)) return;
              window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId, 'enviando por botao do chat');
              btn.click();
              return;
            }
            if (sendTries >= 20) {
              clearInterval(sendTimer);
              window.__fccActiveReqId = null;
              window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(
                reqId, 'O campo ou o botão de envio do DeepSeek não ficou pronto.'
              );
            }
          }, 125);
          return;
        }
        if (attempts >= 32) {
          clearInterval(poll);
          window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, 'chat.deepseek.com não exibiu o campo de mensagem (' + location.pathname + ').');
        }
      }, 250);
    } catch (e) {
      window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, String(e && e.message || e));
    }
  };
})();
"""
