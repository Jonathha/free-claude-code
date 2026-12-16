package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_4 = """          }
          if (finalChunk && lineBuffer.trim()) {
            window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamLine(reqId, lineBuffer);
            lineBuffer = '';
          }
        } catch (e) {
          fail('Falha lendo SSE via XHR: ' + String(e && e.message || e), false);
        }
      }

      if (isCompletion && reqId) {
        xhr.addEventListener('readystatechange', function() {
          if (failed || finished) return;
          if (xhr.readyState === 2 && !opened) {
            opened = true;
            if (xhr.status >= 200 && xhr.status < 300) {
              var contentType = (xhr.getResponseHeader('content-type') || '').toLowerCase();
              if (contentType.indexOf('text/html') !== -1) {
                fail('DeepSeek Web retornou uma página HTML em vez da resposta esperada.', false);
                return;
              }
              window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId, 'completion XHR HTTP ' + xhr.status);
              if (contentType.indexOf('application/json') === -1) {
                window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamOpen(reqId);
                if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
              }
            } else {
              // Read the actual error body at DONE, not HEADERS_RECEIVED.
              return;
            }
          }
          if (xhr.status < 200 || xhr.status >= 300) {
            if (xhr.readyState === 4) {
              var body = null;
              try { body = xhr.responseType === 'json' ? xhr.response : xhr.responseText; } catch (_) {}
              if (isProviderVerificationResponse(body)) {
                fail('CHALLENGE_REQUIRED', false);
              } else {
                fail('DeepSeek Web (XHR HTTP ' + xhr.status + '): resposta não concluída.', xhr.status === 401);
              }
            }
            return;
          }
          var jsonResponse = (xhr.getResponseHeader('content-type') || '').toLowerCase().indexOf('application/json') !== -1;
          if (jsonResponse) {
            if (xhr.readyState !== 4) return;
            var jsonBody = null;
            try { jsonBody = xhr.responseType === 'json' ? xhr.response : xhr.responseText; } catch (_) {}
            if (isProviderVerificationResponse(jsonBody)) {
              fail('CHALLENGE_REQUIRED', false);
              return;
            }
            window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamOpen(reqId);
            if (typeof jsonBody === 'string') {
              window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamLine(reqId, jsonBody);
            } else if (jsonBody != null) {
              window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamLine(reqId, JSON.stringify(jsonBody));
            }
            finished = true;
            window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamDone(reqId);
            if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
            return;
          }
          if (xhr.readyState === 3 || xhr.readyState === 4) {
            readAvailable(xhr.readyState === 4);
          }
          if (xhr.readyState === 4 && !failed && !finished) {
            finished = true;
            window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamDone(reqId);
            if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
          }
        });
        xhr.addEventListener('error', function() {
          fail('Falha de rede na requisição SSE via XHR.', false);
        });
        xhr.addEventListener('abort', function() {
          fail('Requisição SSE via XHR foi cancelada.', false);
        });
        xhr.addEventListener('timeout', function() {
          fail('Tempo esgotado na requisição SSE via XHR.', false);
        });
      } else if (activeReq && (url.indexOf('/api/v0/chat/create_pow_challenge') !== -1 ||
                              url.indexOf('/api/v0/chat_session/create') !== -1)) {
        xhr.addEventListener('loadend', function() {
          if (window.__fccActiveReqId !== activeReq || xhr.status < 400) return;
          window.__fccActiveReqId = null;
          var prefix = xhr.status === 401 ? '$AUTH_ERR_PREFIX' : '';
          window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(activeReq, prefix + 'Erro DeepSeek Web (HTTP ' + xhr.status + ')');
        });
      } else if (isCompletion) {
        window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag('none', 'completion XHR sem reqId ativo');
"""
