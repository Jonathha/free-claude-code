package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_6 = """
      function findComposerTextarea() {
        var list = document.querySelectorAll('textarea');
        var found = null;
        for (var i = 0; i < list.length; i++) {
          var el = list[i];
          if (el.disabled || el.readOnly || !el.isConnected) continue;
          var r = el.getBoundingClientRect(), style = getComputedStyle(el);
          if (r.width <= 0 || r.height <= 0 || style.visibility === 'hidden' || style.display === 'none') continue;
          if (found) return null;
          found = el;
        }
        return found;
      }

      function findComposerBox(ta) {
        var node = ta.parentElement;
        for (var d = 0; d < 6 && node; d++) {
          var btns = node.querySelectorAll('button, [role="button"]');
          if (btns.length >= 2) return node;
          node = node.parentElement;
        }
        return ta.parentElement || document.body;
      }

      function isDisabledBtn(b) {
        return !!(b.disabled || b.getAttribute('aria-disabled') === 'true' ||
          b.getAttribute('data-disabled') === 'true' || b.classList.contains('ds-button--disabled') ||
          getComputedStyle(b).pointerEvents === 'none');
      }

      function findSendButton(ta) {
        var composer = findComposerBox(ta);
        var primaryButtons = composer.querySelectorAll('[role="button"].ds-button--primary.ds-button--filled.ds-button--circle');
        var found = null;
        for (var p = 0; p < primaryButtons.length; p++) {
          var primary = primaryButtons[p];
          var bounds = primary.getBoundingClientRect();
          if (bounds.width > 0 && bounds.height > 0 && primary.querySelector('svg') && !isDisabledBtn(primary)) {
            if (found) return null;
            found = primary;
          }
        }
        if (primaryButtons.length > 0) return found;
        var all = composer.querySelectorAll('button, [role="button"]');
        for (var k = 0; k < all.length; k++) {
          var b = all[k], rect = b.getBoundingClientRect();
          var meta = (b.getAttribute('aria-label') || b.getAttribute('title') || b.innerText || '').trim();
          if (!/^(send|send message|enviar|enviar mensagem|发送|发送消息)$/i.test(meta)) continue;
          if (rect.width <= 0 || rect.height <= 0 || isDisabledBtn(b)) continue;
          if (found) return null;
          found = b;
        }
        return found;
      }
"""
