package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_6 = """
      function findComposerTextarea() {
        var list = document.querySelectorAll('textarea');
        for (var i = 0; i < list.length; i++) {
          var el = list[i];
          if (el.disabled) continue;
          var r = el.getBoundingClientRect();
          if (r.width > 0 && r.height > 0) return el;
        }
        return null;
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
        for (var p = 0; p < primaryButtons.length; p++) {
          var primary = primaryButtons[p];
          var bounds = primary.getBoundingClientRect();
          if (bounds.width > 0 && bounds.height > 0 &&
              primary.querySelector('svg') && !isDisabledBtn(primary)) {
            return primary;
          }
        }
        if (primaryButtons.length > 0) return null;
        var all = document.querySelectorAll('button, [role="button"]');
        for (var k = all.length - 1; k >= 0; k--) {
          var b = all[k];
          var meta = ((b.getAttribute('aria-label') || '') + ' ' + (b.getAttribute('title') || '')).toLowerCase();
          if (meta.indexOf('send') !== -1 || meta.indexOf('enviar') !== -1 || meta.indexOf('发送') !== -1) {
            return b;
          }
        }
        var box = findComposerBox(ta);
        var candidates = box.querySelectorAll('button, [role="button"]');
        var taRect = ta.getBoundingClientRect();
        var best = null;
        var bestRight = -1;
        for (var i = candidates.length - 1; i >= 0; i--) {
          var c = candidates[i];
          var rect = c.getBoundingClientRect();
          if (rect.width <= 0 || rect.height <= 0) continue;
          var txt = ((c.innerText || '') + ' ' + (c.getAttribute('aria-label') || '') + ' ' + (c.getAttribute('title') || '')).toLowerCase();
"""
