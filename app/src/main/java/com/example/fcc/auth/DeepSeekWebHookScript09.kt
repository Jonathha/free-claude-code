package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_9 = """            }
          }, 25000);

          var sendTries = 0;
          var sendTimer = setInterval(function() {
            sendTries++;
            if (window.__fccActiveReqId !== reqId) {
              clearInterval(sendTimer);
              return;
            }
            var btn = findSendButton(ta);
            if (btn && !isDisabledBtn(btn)) {
              clearInterval(sendTimer);
              window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId, 'clicando botao enviar');
              btn.click();
              return;
            }
            if (sendTries >= 12) {
              clearInterval(sendTimer);
              if (btn) {
                window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId, 'clicando botao enviar (fallback)');
                btn.click();
              } else {
                window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId, 'enviando via Enter fallback');
                ta.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true }));
                ta.dispatchEvent(new KeyboardEvent('keypress', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true }));
                ta.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true }));
              }
            }
          }, 80);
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
