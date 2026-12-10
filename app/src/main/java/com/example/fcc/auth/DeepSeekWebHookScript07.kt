package com.example.fcc.auth

internal val DEEPSEEK_HOOK_PART_7 = """      var phase = 'composer', stopped = false;
      var observer = null, scheduled = null, deadline = null, filePoll = null;
      var job = { reqId: reqId, stop: stop, fileChanged: schedule, fileFailure: fail };
      var bridge = window.FccDeepSeekBg;
      var events = ['input', 'change'];
      function stop() {
        if (stopped) return;
        stopped = true;
        if (observer) observer.disconnect();
        if (scheduled !== null) clearTimeout(scheduled);
        if (deadline !== null) clearTimeout(deadline);
        if (filePoll !== null) clearInterval(filePoll);
        job.fileState = null;
        events.forEach(function(name) { document.removeEventListener(name, schedule, true); });
        window.removeEventListener('resize', schedule);
        window.removeEventListener('popstate', schedule);
        if (window.__fccPendingSend === job) window.__fccPendingSend = null;
      }
      function fail(message) {
        stop();
        if (window.__fccActiveReqId === reqId) window.__fccActiveReqId = null;
        if (bridge.isRequestActive(reqId)) bridge.onStreamError(reqId, message);
      }
      function schedule() {
        if (stopped || scheduled !== null) return;
        scheduled = setTimeout(function() {
          scheduled = null;
          check(false);
        }, 50);
      }
      function setDeadline(ms) {
        if (deadline !== null) clearTimeout(deadline);
        deadline = setTimeout(function() { deadline = null; check(true); }, ms);
      }
      function fill(ta) {
"""
