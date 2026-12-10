package com.example.fcc.auth

// The official composer owns conversion, upload and parsing. This module observes only
// the requests initiated by that composer and never uploads or resubmits independently.
internal const val DEEPSEEK_FILE_PASTE_MIN_CHARS = 12_000

internal val DEEPSEEK_FILE_TRANSPORT_JS = """(function() {
  if (location.origin !== 'https://chat.deepseek.com' || window.__fccFileTransport) return;
  var selector = '._25c7358.dafb6286';
  function visible(el) {
    var r = el.getBoundingClientRect(), style = getComputedStyle(el);
    return el.isConnected && r.width > 0 && r.height > 0 &&
      style.display !== 'none' && style.visibility !== 'hidden';
  }
  function cards() {
    return Array.from(document.querySelectorAll(selector)).filter(function(el) {
      return visible(el) && !!el.querySelector('button.cecc5fcd');
    });
  }
  function path(url) {
    try {
      var u = new URL(url, location.origin);
      return u.origin === 'https://chat.deepseek.com' ? u.pathname : '';
    } catch (_) { return ''; }
  }
  function parse(value) {
    try { return typeof value === 'string' ? JSON.parse(value) : value; }
    catch (_) { return null; }
  }
  function validId(id) {
    return typeof id === 'string' && /^[A-Za-z0-9_-]{1,128}$/.test(id);
  }
  function active(job) {
    return !!job && window.__fccPendingSend === job &&
      window.FccDeepSeekBg && window.FccDeepSeekBg.isRequestActive(job.reqId);
  }
  function start(job, field, prompt) {
    if (field.value !== '' || cards().length !== 0) return false;
    var state = job.fileState = {
      prompt: prompt, uploads: 0, fileId: null, name: null,
      statuses: Object.create(null), readySince: null, readyKind: null, error: null
    };
    try {
      field.focus();
      var data = new DataTransfer();
      data.setData('text/plain', prompt);
      field.dispatchEvent(new ClipboardEvent('paste', {
        clipboardData: data, bubbles: true, cancelable: true, composed: true
      }));
      return true;
    } catch (_) {
      state.error = 'A colagem de texto extenso não está disponível nesta WebView.';
      return false;
    }
  }
  function observe(url, body) {
    var endpoint = path(url);
    if (endpoint !== '/api/v0/file/upload_file' && endpoint !== '/api/v0/file/fetch_files') return null;
    var job = window.__fccPendingSend;
    if (!active(job) || !job.fileState) return null;
    var state = job.fileState;
    var upload = endpoint === '/api/v0/file/upload_file';
    var contentMatch = null;
    if (upload) {
      state.uploads++;
      // A second upload or an unrelated native file cannot be attributed to this prompt.
      if (state.uploads !== 1 || !(body instanceof FormData)) {
        state.error = 'Upload do texto não identificado de forma única.';
        return null;
      }
      var file = body.get('file');
      if (!file || typeof file.name !== 'string' || typeof file.size !== 'number') {
        state.error = 'Conteúdo do arquivo enviado pelo site não pôde ser conferido.';
        return null;
      }
      state.name = file.name;
      contentMatch = Promise.resolve().then(function() {
        if (typeof file.text === 'function') return file.text();
        return new Promise(function(resolve, reject) {
          var reader = new FileReader();
          reader.onload = function() { resolve(reader.result); };
          reader.onerror = reject;
          reader.readAsText(file);
        });
      }).then(function(value) { return value === state.prompt; }, function() { return false; });
    }
    return function(status, raw) {
      if (!active(job)) return;
      var body = parse(raw);
      if (body && body.code === 40303 && body.msg === 'CHALLENGE_REQUIRED') {
        job.fileFailure('CHALLENGE_REQUIRED');
        return;
      }
      if (status < 200 || status >= 300 || !body || body.code !== 0 ||
          !body.data || body.data.biz_code !== 0 || !body.data.biz_data) {
        if (upload) state.error = 'O DeepSeek não confirmou o upload do texto.';
        job.fileChanged();
        return;
      }
      var biz = body.data.biz_data;
      function record(file) {
        if (file && validId(file.id) && typeof file.status === 'string' &&
            (Object.keys(state.statuses).length < 64 || state.statuses[file.id])) {
          state.statuses[file.id] = file.status;
        }
      }
      if (upload) {
        contentMatch.then(function(matches) {
          if (!active(job)) return;
          if (!matches || !validId(biz.id) || (biz.file_name && biz.file_name !== state.name)) {
            state.error = 'A confirmação do arquivo diverge do texto original.';
          } else {
            state.fileId = biz.id;
            // A newer fetch_files response may already have been received.
            if (!state.statuses[biz.id]) record(biz);
          }
          job.fileChanged();
        });
      } else if (Array.isArray(biz.files)) {
        biz.files.forEach(record);
        job.fileChanged();
      }
    };
  }
  function inspect(job, field, buttonReady) {
    var state = job.fileState;
    var all = cards();
    if (!state) return {error: all.length ? 'Há um anexo anterior no compositor do DeepSeek.' : null};
    if (state.error) return {error: state.error};
    if (all.length > 1) return {error: 'Mais de um anexo no compositor do DeepSeek.'};
    // Some versions keep a long paste as plain text. Accept it only if no upload
    // ever began and the native field contains the complete original text.
    if (!all.length && state.uploads === 0 && field.value === state.prompt && buttonReady) {
      if (state.readyKind !== 'text') { state.readySince = performance.now(); state.readyKind = 'text'; }
      return performance.now() - state.readySince >= 2000 ? {text: true} : {};
    }
    var status = state.fileId && state.statuses[state.fileId];
    if (status && status !== 'SUCCESS' && status !== 'PENDING' && status !== 'PARSING' && status !== 'PROCESSING') {
      return {error: 'O DeepSeek não concluiu o processamento do arquivo.'};
    }
    var name = all.length === 1 && all[0].querySelector('.e70accd6');
    var ready = all.length === 1 && state.uploads === 1 && state.fileId && status === 'SUCCESS' &&
      name && name.textContent.trim() === state.name && field.value === '' && buttonReady &&
      !all[0].matches('[aria-busy="true"]') &&
      !all[0].querySelector('[aria-busy="true"], [role="progressbar"], progress');
    if (!ready) {
      state.readySince = null;
      state.readyKind = null;
      return {};
    }
    if (state.readyKind !== 'file') { state.readySince = performance.now(); state.readyKind = 'file'; }
    return performance.now() - state.readySince >= 2000 ? {id: state.fileId} : {};
  }
  function checkCompletion(reqId, url, body) {
    var submitted = window.__fccSubmittedFile;
    if (!submitted || submitted.reqId !== reqId || path(url) !== '/api/v0/chat/completion') return true;
    var payload = parse(body);
    var ids = payload && payload.ref_file_ids;
    return Array.isArray(ids) && ids.length === 1 && ids[0] === submitted.id &&
      (payload.prompt === null || (typeof payload.prompt === 'string' && payload.prompt.trim() === ''));
  }
  // An observer failure must never change the site's own network operation.
  function safeObserve(url, body) {
    var job = window.__fccPendingSend;
    try {
      var handler = observe(url, body);
      if (!handler) return null;
      return function(status, raw) {
        try { handler(status, raw); } catch (_) {
          if (active(job) && job.fileState) job.fileState.error = 'Resposta do upload não reconhecida.';
        }
      };
    } catch (_) {
      if (active(job) && job.fileState) job.fileState.error = 'Não foi possível observar o upload nativo.';
      return null;
    }
  }
  window.__fccFileTransport = {cards: cards, start: start, observe: safeObserve, inspect: inspect, checkCompletion: checkCompletion};
})();
"""
