package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_8 = """          try {
            var scopeBox = findComposerBox(ta);
            var btns = scopeBox.querySelectorAll('button, [role="button"]');
            for (var i = 0; i < btns.length; i++) {
              var b = btns[i];
              var txt = ((b.innerText || '') + ' ' + (b.getAttribute('aria-label') || '')).toLowerCase();
              if (txt.indexOf('deepthink') !== -1 || txt.indexOf('r1') !== -1 || txt.indexOf('pensamento') !== -1 || txt.indexOf('深度思考') !== -1) {
                var cls = (b.className || '').toString().toLowerCase();
                var isActive = b.getAttribute('aria-pressed') === 'true' ||
                               b.getAttribute('data-selected') === 'true' ||
                               cls.indexOf('selected') !== -1 ||
                               cls.indexOf('active') !== -1 ||
                               cls.indexOf('checked') !== -1;
                if (isActive !== !!thinkingEnabled) {
                  b.click();
                }
                break;
              }
            }
          } catch (e) {}

          try {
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

          window.__fccActiveReqId = reqId;
          window.__fccLastReqId = reqId;
          window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId, 'prompt preenchido em ' + location.pathname);
          setTimeout(function() {
            if (window.__fccActiveReqId === reqId) {
              window.__fccActiveReqId = null;
"""
