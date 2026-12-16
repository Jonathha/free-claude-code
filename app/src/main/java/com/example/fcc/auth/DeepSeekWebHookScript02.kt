package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_2 = """                    if (lines[i].trim()) {
                      window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamLine(reqId, lines[i]);
                    }
                  }
                  return pump();
                }).catch(function(err) {
                  window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, String(err && err.message || err || 'Stream error'));
                });
              }
              pump();
            } catch (e) {
              window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, String(e && e.message || e));
            }
          } else if (url.indexOf('/api/v0/chat/create_pow_challenge') !== -1 ||
                     url.indexOf('/api/v0/chat_session/create') !== -1) {
            var reqId2 = requestReqId;
            if (!reqId2 || window.__fccActiveReqId !== reqId2) return resp;
            if (!resp.ok) {
              window.__fccActiveReqId = null;
              var prefix2 = (resp.status === 401) ? '$AUTH_ERR_PREFIX' : '';
              if (reqId2) {
                window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId2, prefix2 + 'Erro DeepSeek Web (HTTP ' + resp.status + ')');
              }
            } else if (reqId2) {
              window.FccDeepSeekBg && window.FccDeepSeekBg.onDiag(reqId2, url.split('?')[0] + ' -> ' + resp.status);
            }
          }
          return resp;
        }).catch(function(err) {
          var reqId = requestReqId;
          if (reqId && (url.indexOf('/api/v0/chat/completion') !== -1 ||
                        url.indexOf('/api/v0/chat/continue') !== -1 ||
              url.indexOf('/api/v0/chat/edit_message') !== -1 ||
                        url.indexOf('/api/v0/chat/create_pow_challenge') !== -1 ||
                        url.indexOf('/api/v0/chat_session/create') !== -1)) {
            var chatRequest = url.indexOf('/api/v0/chat/completion') !== -1 ||
              url.indexOf('/api/v0/chat/continue') !== -1 || url.indexOf('/api/v0/chat/edit_message') !== -1;
            if (chatRequest && (requestIsEdit !== (url.indexOf('/api/v0/chat/edit_message') !== -1) ||
                requestIsContinue !== isNativeContinueUrl(url))) throw err;
            if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
            window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, 'Falha de rede no WebView: ' + String(err && err.message || err));
          }
          throw err;
        });
      };
    }
  }

  if (!window.__fccDsXhrHooked && window.XMLHttpRequest) {
    window.__fccDsXhrHooked = true;
    var xhrOpen = XMLHttpRequest.prototype.open;
"""
