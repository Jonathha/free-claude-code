package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_3 = """    var xhrSend = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.open = function(method, url) {
      this.__fccDsMethod = method;
      this.__fccDsUrl = String(url || '');
      return xhrOpen.apply(this, arguments);
    };
    XMLHttpRequest.prototype.send = function() {
      var xhr = this;
      var url = xhr.__fccDsUrl || '';
      var modeCheck = completionNeedsModeCheck(url);
      if (modeCheck) {
        var prepared = prepareCompletion(modeCheck, xhr.__fccDsMethod, arguments[0]);
        if (prepared === null) {
          xhr.abort();
          return;
        }
        arguments[0] = prepared;
      }
      var isCompletion = url.indexOf('/api/v0/chat/completion') !== -1 ||
                         url.indexOf('/api/v0/chat/continue') !== -1 ||
              url.indexOf('/api/v0/chat/edit_message') !== -1;
      var activeReq = window.__fccActiveReqId;
      var fileObserver = window.__fccFileTransport && window.__fccFileTransport.observe(url, arguments[0]);
      if (fileObserver) xhr.addEventListener('loadend', function() {
        var body = null;
        try { body = xhr.responseType === 'json' ? xhr.response : xhr.responseText; } catch (_) {}
        fileObserver(xhr.status, body);
      });
      var isEditRequest = !!activeReq && window.__fccEditRequestId === activeReq;
      var isEditEndpoint = url.indexOf('/api/v0/chat/edit_message') !== -1;
      var isContinueRequest = !!activeReq && window.__fccContinueRequestId === activeReq;
      var reqId = isCompletion && isEditRequest === isEditEndpoint &&
          isContinueRequest === isNativeContinueUrl(url) ? activeReq : null;
      if (reqId && window.__fccFileTransport && !window.__fccFileTransport.checkCompletion(reqId, url, arguments[0])) {
        window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, 'FCC_FILE: Referência do arquivo na mensagem não confirmada.');
        if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
        reqId = null;
      }
      var lastIndex = 0;
      var lineBuffer = '';
      var opened = false;
      var finished = false;
      var failed = false;

      function fail(message, isAuth) {
        if (failed || finished) return;
        failed = true;
        window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(
          reqId,
          (isAuth ? '$AUTH_ERR_PREFIX' : '') + message
        );
        if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
      }

      function readAvailable(finalChunk) {
        if (failed || !reqId) return;
        try {
          if (xhr.responseType && xhr.responseType !== 'text') {
            fail('DeepSeek retornou XHR com responseType incompatível com SSE: ' + xhr.responseType, false);
            return;
          }
          var fullText = xhr.responseText || '';
          var newText = fullText.substring(lastIndex);
          lastIndex = fullText.length;
          lineBuffer += newText;
          var lines = lineBuffer.split(/\r?\n/);
          lineBuffer = lines.pop() || '';
          for (var i = 0; i < lines.length; i++) {
            if (lines[i].trim()) {
              window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamLine(reqId, lines[i]);
            }
"""
