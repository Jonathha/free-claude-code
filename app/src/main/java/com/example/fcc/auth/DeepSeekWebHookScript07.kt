package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_7 = """          if (txt.indexOf('deepthink') !== -1 || txt.indexOf('r1') !== -1 ||
              txt.indexOf('pensamento') !== -1 || txt.indexOf('think') !== -1 ||
              txt.indexOf('search') !== -1 || txt.indexOf('pesquisa') !== -1 ||
              txt.indexOf('联网') !== -1 || txt.indexOf('深度思考') !== -1 ||
              txt.indexOf('attach') !== -1 || txt.indexOf('anex') !== -1 ||
              txt.indexOf('upload') !== -1 || txt.indexOf('file') !== -1 ||
              txt.indexOf('stop') !== -1 || txt.indexOf('parar') !== -1) {
            continue;
          }
          if (!c.querySelector('svg')) continue;
          if (rect.bottom >= taRect.top - 12 && !isDisabledBtn(c)) {
            if (rect.right >= bestRight) {
              bestRight = rect.right;
              best = c;
            }
          }
        }
        if (best) return best;
        // Fallback: last SVG button inside composer even if aria-disabled check didn't settle
        for (var j = candidates.length - 1; j >= 0; j--) {
          var fc = candidates[j];
          var ftxt = ((fc.innerText || '') + ' ' + (fc.getAttribute('aria-label') || '')).toLowerCase();
          if (ftxt.indexOf('deepthink') !== -1 || ftxt.indexOf('r1') !== -1 ||
              ftxt.indexOf('search') !== -1 || ftxt.indexOf('pesquisa') !== -1 ||
              ftxt.indexOf('attach') !== -1 || ftxt.indexOf('anex') !== -1) continue;
          if (fc.querySelector('svg')) return fc;
        }
        return null;
      }

      var clickedNewChat = continueChatId ? false : clickNewChatIfInSession();
      var attempts = 0;
      var poll = setInterval(function() {
        attempts++;
        if (location.pathname && (location.pathname.indexOf('sign_in') !== -1 || location.pathname.indexOf('/login') !== -1)) {
          clearInterval(poll);
          window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, '${AUTH_ERR_PREFIX}Sessão DeepSeek Web expirada. Conecte novamente.');
          return;
        }
        if (continueChatId && (!location.pathname || location.pathname.indexOf(continueChatId) === -1)) {
          if (attempts >= 8) {
            clearInterval(poll);
            window.FccDeepSeekBg && window.FccDeepSeekBg.onStreamError(reqId, 'O chat do DeepSeek mudou antes do envio (' + location.pathname + '). Tente novamente.');
          }
          return;
        }
        if (clickedNewChat && attempts <= 6 && location.pathname && location.pathname.indexOf('/a/chat/s/') !== -1) {
          return;
        }
        var ta = findComposerTextarea();
        if (ta) {
          clearInterval(poll);
"""
