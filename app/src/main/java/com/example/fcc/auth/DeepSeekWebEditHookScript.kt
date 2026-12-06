package com.example.fcc.auth

internal val DEEPSEEK_EDIT_HOOK_JS = """
(function() {
  window.__fccEditPrompt = async function(reqId, chatId, oldText, oldHash, newText, replacement, deepThinkEnabled) {
    var bridge = window.FccDeepSeekBg;
    var deadline = performance.now() + 22000;
    var editor = null;
    var submitted = false;
    var selector = 'div.ds-button.d4910adc[role="button"]';
    var sendSelector = '.ds-button--primary.ds-button--filled.ds-button--capsule.ds-button--min-width';
    function normalize(value) { return String(value || '').replace(/\r\n?/g, '\n'); }
    function inChat() { return location.origin === 'https://chat.deepseek.com' && bridge &&
      bridge.isRequestActive(reqId) && location.pathname.replace(/\/$/, '') === '/a/chat/s/' + chatId; }
    function visible(el) {
      return !!(el && el.isConnected && el.getClientRects().length &&
        getComputedStyle(el).visibility !== 'hidden' && getComputedStyle(el).display !== 'none');
    }
    function enabled(el) {
      return visible(el) && !el.disabled && el.getAttribute('aria-disabled') !== 'true' &&
        !el.classList.contains('ds-button--disabled') && getComputedStyle(el).pointerEvents !== 'none';
    }
    function fields() { return Array.from(document.querySelectorAll('textarea')).filter(visible); }
    async function waitFor(fn, ms) {
      var until = Math.min(deadline, performance.now() + ms);
      while (performance.now() < until) {
        if (!inChat()) throw new Error('O chat remoto mudou durante a edição.');
        var found = fn();
        if (found) return found;
        await new Promise(function(resolve) { setTimeout(resolve, 100); });
      }
      throw new Error('O editor do DeepSeek não ficou pronto.');
    }
    async function digest(value) {
      var bytes = new TextEncoder().encode(normalize(value));
      var hash = await crypto.subtle.digest('SHA-256', bytes);
      return Array.from(new Uint8Array(hash)).map(function(b) {
        return b.toString(16).padStart(2, '0');
      }).join('');
    }
    function oldSuffix(value) {
      return value === oldText || value.endsWith('\n\n' + oldText) ||
        value.endsWith('\nUsuário: ' + oldText);
    }
    function pencils() { return Array.from(document.querySelectorAll(selector)).filter(enabled); }
    function related(pencil) {
      for (var node = pencil.parentElement, depth = 0; node && depth < 7; node = node.parentElement, depth++) {
        if (node.querySelectorAll(selector).length !== 1) break;
        if (normalize(node.textContent).includes(oldText) || normalize(node.innerText).includes(oldText)) return true;
      }
      return false;
    }
    function editorControl(ta, cancel) {
      for (var node = ta.parentElement, depth = 0; node && depth < 8; node = node.parentElement, depth++) {
        if (Array.from(node.querySelectorAll('textarea')).filter(visible).length !== 1) break;
        var controls = Array.from(node.querySelectorAll(cancel ? 'button,[role="button"]' : sendSelector)).filter(enabled);
        if (cancel) controls = controls.filter(function(b) {
          var label = (b.getAttribute('aria-label') || b.textContent || '').trim();
          return /^(Cancel|Cancelar|取消)$/i.test(label);
        });
        if (controls.length === 1) return controls[0];
        if (controls.length > 1) return null;
      }
      return null;
    }
    async function open(pencil) {
      var before = fields();
      if (before.length !== 1 || !enabled(pencil) || !inChat()) throw new Error('O editor não está disponível.');
      pencil.click();
      editor = await waitFor(function() {
        var added = fields().filter(function(ta) { return before.indexOf(ta) < 0; });
        return added.length === 1 ? added[0] : null;
      }, 3000);
      return editor;
    }
    async function cancel() {
      if (!visible(editor)) { editor = null; return; }
      var button = editorControl(editor, true);
      if (!button) throw new Error('Não foi possível fechar o editor com segurança.');
      button.click();
      await waitFor(function() { return !visible(editor); }, 2000);
      editor = null;
    }
    async function matches(ta) {
      var value = normalize(ta.value);
      if (!oldSuffix(value)) return false;
      return oldHash ? await digest(value) === oldHash : true;
    }
    try {
      if (!bridge || !inChat()) throw new Error('A conversa original não está aberta.');
      var deepThinkCheck = {};
      var composer = await waitFor(function() {
        var list = fields();
        return list.length === 1 ? list[0] : null;
      }, 5000);
      function deepThinkReady(confirmOnly) {
        return typeof window.__fccEnsureDeepThink === 'function' &&
          window.__fccEnsureDeepThink(composer, deepThinkEnabled, deepThinkCheck, confirmOnly) === 'ready';
      }
      try {
        await waitFor(function() { return deepThinkReady(false); }, 5000);
      } catch (error) {
        if (!inChat()) throw error;
        throw new Error('Não foi possível confirmar o estado do DeepThink antes da edição.');
      }
      oldText = normalize(oldText);
      var all = await waitFor(function() {
        var list = pencils();
        return list.length && fields().length === 1 ? list : null;
      }, 5000);
      var candidates = all.filter(related);
      if (!candidates.length && all.length === 1) candidates = all;
      if (!candidates.length) throw new Error('Mensagem original não localizada no chat.');
      if (!oldHash && candidates.length !== 1) throw new Error('Mais de uma mensagem corresponde ao texto original.');
      if (candidates.length > 6) throw new Error('Não foi possível distinguir a mensagem original.');
      var matched = [];
      if (candidates.length === 1) {
        await open(candidates[0]);
        if (!await matches(editor)) throw new Error('O conteúdo do bloco não corresponde à mensagem original.');
      } else {
        for (var i = 0; i < candidates.length; i++) {
          await open(candidates[i]);
          if (await matches(editor)) matched.push(candidates[i]);
          await cancel();
        }
        if (matched.length !== 1) throw new Error('O bloco original não pôde ser identificado de forma única.');
        await open(matched[0]);
        if (!await matches(editor)) throw new Error('O bloco original mudou antes da edição.');
      }
      var original = normalize(editor.value);
      var next = replacement === null
        ? original.slice(0, original.length - oldText.length)
            .replace(/(<\/?fcc-terminal:)[a-fA-F0-9-]{12}(>)/g, function(_, a, b) { return a + reqId + b; }) + newText
        : replacement;
      next = normalize(next);
      var setter = Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype, 'value').set;
      editor.focus();
      setter.call(editor, next);
      editor.dispatchEvent(new InputEvent('input', {bubbles:true, inputType:'insertReplacementText', data:next}));
      var send = await waitFor(function() {
        return normalize(editor.value) === next ? editorControl(editor, false) : null;
      }, 3000);
      if (!inChat() || !enabled(send) || !visible(editor) || normalize(editor.value) !== next) {
        throw new Error('O bloco de edição mudou antes da confirmação.');
      }
      var hash = await digest(next);
      if (!inChat() || !enabled(send) || !visible(editor) || normalize(editor.value) !== next ||
          !bridge.onEditPrepared(reqId, hash)) throw new Error('A edição foi cancelada.');
      if (!deepThinkReady(true)) throw new Error('O estado do DeepThink mudou antes da confirmação da edição.');
      if (!bridge.claimSubmission(reqId)) throw new Error('A edição foi cancelada.');
      window.__fccEditRequestId = reqId;
      window.__fccActiveReqId = reqId;
      submitted = true;
      send.click();
      setTimeout(function() {
        if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
      }, 30000);
    } catch (error) {
      if (!submitted) {
        try { await cancel(); } catch (_) {}
      }
      if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
      if (bridge) bridge.onStreamError(reqId, String(error && error.message || error));
    }
  };
})();
""".trimIndent()
