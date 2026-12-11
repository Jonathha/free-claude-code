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
  function completionNeedsModeCheck(url) {
    var send = window.__fccCompletionModeCheck;
    if (!send || location.origin !== 'https://chat.deepseek.com') return null;
    try {
      var target = new URL(url, location.href);
      return target.origin === location.origin && target.pathname === '/api/v0/chat/completion' ? send : null;
    } catch (_) { return null; }
  }
  function rejectCompletion(send, message) {
    if (send !== window.__fccCompletionModeCheck || send.finished) return null;
    send.finished = true;
    window.FccDeepSeekBg.onStreamError(send.reqId, message);
    return null;
  }
  function prepareCompletion(send, method, body) {
    var bridge = window.FccDeepSeekBg;
    if (send !== window.__fccCompletionModeCheck || send.finished ||
        window.__fccActiveReqId !== send.reqId || !bridge || !bridge.isRequestActive(send.reqId)) return null;
    var payload;
    try { payload = typeof body === 'string' ? JSON.parse(body) : null; } catch (_) {}
    var ids = payload && payload.ref_file_ids;
    var matches = Array.isArray(ids) && (send.fileId
      ? ids.length === 1 && ids[0] === send.fileId &&
        (payload.prompt === null || (typeof payload.prompt === 'string' && payload.prompt.trim() === ''))
      : ids.length === 0 && payload.prompt === send.prompt);
    if (String(method).toUpperCase() !== 'POST' || !matches ||
        typeof payload.search_enabled !== 'boolean' || typeof payload.thinking_enabled !== 'boolean') {
      return rejectCompletion(send, 'DeepSeek Web: requisição do compositor não reconhecida.');
    }
    if (send.deepThinkEnabled && !payload.thinking_enabled) {
      return rejectCompletion(send, 'DeepSeek Web: o compositor não ativou o DeepThink solicitado.');
    }
    payload.search_enabled = false;
    payload.thinking_enabled = send.deepThinkEnabled;
    var prepared = JSON.stringify(payload);
    send.finished = true;
    var claimed = send.fileId ? bridge.claimFileSubmission(send.reqId, send.fileId) : bridge.claimSubmission(send.reqId);
    if (!claimed) {
      bridge.onStreamError(send.reqId, 'DeepSeek Web: não foi possível confirmar a tentativa de envio.');
      return null;
    }
    if (send.fileId) window.__fccSubmittedFile = { reqId: send.reqId, id: send.fileId };
    bridge.onDiag(send.reqId, 'modos confirmados na requisição oficial do compositor');
    return prepared;
  }
  if (!window.__fccDsBgHooked) {
    window.__fccDsBgHooked = true;
    var origFetch = window.fetch;
    if (typeof origFetch === 'function') {
      window.fetch = function(input, init) {
        var url = typeof input === 'string' ? input : (input && input.url) || '';
        var modeCheck = completionNeedsModeCheck(url);
        if (modeCheck) {
          var method = (init && init.method) || (input && input.method) || 'GET';
          if ((!init || init.body == null) && typeof Request !== 'undefined' && input instanceof Request) {
            var receiver = this;
            return input.clone().text().then(function(body) {
              if (window.__fccCompletionModeCheck !== modeCheck ||
                  window.__fccActiveReqId !== modeCheck.reqId) throw new Error('Envio do DeepSeek cancelado.');
              return window.fetch.call(receiver, input, Object.assign({}, init, { body: body }));
            }, function() {
              rejectCompletion(modeCheck, 'DeepSeek Web: não foi possível ler a requisição do compositor.');
              throw new Error('Requisição do DeepSeek não enviada.');
            });
          }
          var prepared = prepareCompletion(modeCheck, method, init && init.body);
          if (prepared === null) return Promise.reject(new Error('Requisição do DeepSeek não enviada.'));
          init = Object.assign({}, init, { body: prepared });
        }
        var requestReqId = window.__fccActiveReqId;
        var requestIsEdit = !!requestReqId && window.__fccEditRequestId === requestReqId;
        var requestIsContinue = !!requestReqId && window.__fccContinueRequestId === requestReqId;
        var fileObserver = window.__fccFileTransport && window.__fccFileTransport.observe(url, init && init.body);
        var fileCompletionMatches = !window.__fccFileTransport || window.__fccFileTransport.checkCompletion(requestReqId, url, init && init.body);
        return (modeCheck ? origFetch.call(this, input, init) : origFetch.apply(this, arguments)).then(function(resp) {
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
