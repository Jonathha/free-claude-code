package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_1 = """(function() {
  function isNativeContinueUrl(value) {
    try {
      var url = new URL(value, location.origin);
      return url.origin === 'https://chat.deepseek.com' && url.pathname === '/api/v0/chat/continue';
    } catch (_) { return false; }
  }
  function isProviderVerificationResponse(text) {
    try {
      var body = typeof text === 'string' ? JSON.parse(text) : text;
      return !!body && body.code === 40303 && body.msg === 'CHALLENGE_REQUIRED';
    } catch (_) { return false; }
  }
  if (!window.__fccDsBgHooked) {
    window.__fccDsBgHooked = true;
    var origFetch = window.fetch;
    if (typeof origFetch === 'function') {
      window.fetch = function(input, init) {
        var url = typeof input === 'string' ? input : (input && input.url) || '';
        var requestReqId = window.__fccActiveReqId;
        var requestIsEdit = !!requestReqId && window.__fccEditRequestId === requestReqId;
        var requestIsContinue = !!requestReqId && window.__fccContinueRequestId === requestReqId;
        var fileObserver = window.__fccFileTransport && window.__fccFileTransport.observe(url, init && init.body);
        var fileCompletionMatches = !window.__fccFileTransport || window.__fccFileTransport.checkCompletion(requestReqId, url, init && init.body);
        return origFetch.apply(this, arguments).then(function(resp) {
          if (fileObserver) {
            try { resp.clone().text().then(function(t) { fileObserver(resp.status, t); }).catch(function() { fileObserver(0, null); }); }
            catch (_) { fileObserver(0, null); }
          }
          if (url.indexOf('/api/v0/chat/completion') !== -1 ||
              url.indexOf('/api/v0/chat/continue') !== -1 ||
              url.indexOf('/api/v0/chat/edit_message') !== -1) {
            if (requestIsEdit !== (url.indexOf('/api/v0/chat/edit_message') !== -1) ||
                requestIsContinue !== isNativeContinueUrl(url)) return resp;
            var reqId = requestReqId;
            if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
            if (!reqId) {
              window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag('none', 'completion fetch sem reqId ativo (' + resp.status + ')');
              return resp;
            }
            if (!fileCompletionMatches) {
              window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, 'FCC_FILE: Referência do arquivo na mensagem não confirmada.');
              return resp;
            }
            window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId, 'completion HTTP ' + resp.status);
            if (!resp.ok) {
              resp.clone().text().then(function(t) {
                var prefix = (resp.status === 401) ? '$AUTH_ERR_PREFIX' : '';
                var message = isProviderVerificationResponse(t) ? 'CHALLENGE_REQUIRED' : prefix + 'HTTP ' + resp.status + ': ' + (t || '').slice(0, 200);
                window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, message);
              }).catch(function() {
                window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, 'HTTP ' + resp.status);
              });
              return resp;
            }
            var contentType = (resp.headers.get('content-type') || '').toLowerCase();
            if (contentType.indexOf('application/json') !== -1) {
              resp.clone().text().then(function(t) {
                if (!window.FccDeepSeekBg) return;
                if (isProviderVerificationResponse(t)) {
                  window.FccDeepSeekBg.onStreamError(reqId, 'CHALLENGE_REQUIRED');
                  return;
                }
                window.FccDeepSeekBg.onStreamOpen(reqId);
                window.FccDeepSeekBg.onStreamLine(reqId, t);
                window.FccDeepSeekBg.onStreamDone(reqId);
              }).catch(function() {
                window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, 'Não foi possível ler a resposta JSON do DeepSeek.');
              });
              return resp;
            }
            if (contentType.indexOf('text/html') !== -1) {
              window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, 'DeepSeek Web retornou uma página HTML em vez da resposta esperada.');
              return resp;
            }
            window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamOpen(reqId);
            try {
              var reader = resp.clone().body.getReader();
              var dec = new TextDecoder('utf-8');
              var buf = '';
              function pump() {
                return reader.read().then(function(res) {
                  if (res.done) {
                    buf += dec.decode();
                    if (buf.trim()) {
                      window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamLine(reqId, buf);
                    }
                    window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamDone(reqId);
                    return;
                  }
                  buf += dec.decode(res.value, { stream: true });
                  var lines = buf.split(/\r?\n/);
                  buf = lines.pop() || '';
                  for (var i = 0; i < lines.length; i++) {
"""
