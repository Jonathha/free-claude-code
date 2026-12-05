package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_8 = """          try {
            var setter = Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype, 'value').set;
            var prevVal = ta.value;
            setter.call(ta, promptText);
            if (ta._valueTracker) {
              ta._valueTracker.setValue(prevVal === promptText ? '' : prevVal);
            }
            try {
              ta.dispatchEvent(new InputEvent('input', { bubbles: true, cancelable: true, inputType: 'insertText', data: promptText }));
            } catch (ie) {
              ta.dispatchEvent(new Event('input', { bubbles: true }));
            }
            ta.dispatchEvent(new Event('change', { bubbles: true }));
          } catch (e) {
            ta.value = promptText;
            ta.dispatchEvent(new Event('input', { bubbles: true }));
          }

          if (!window.FccDeepSeekBg.isRequestActive(reqId)) { stop(); return; }
          window.__fccActiveReqId = reqId;
          window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId, 'prompt preenchido em ' + location.pathname);
      }
"""
