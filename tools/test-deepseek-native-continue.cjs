const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const src = path.join(__dirname, '../app/src/main/java/com/example/fcc/auth');
const script = fs.readFileSync(path.join(src, 'DeepSeekWebNativeContinueScript.kt'), 'utf8').split('"""')[1];
function fixture(options = {}) {
  let clicks = 0, claims = 0;
  const next = { isConnected: true, getClientRects: () => [1], textContent: 'Continue',
    disabled: !!options.disabled, getAttribute: () => null, classList: {contains: () => false},
    click: () => { clicks++; } };
  const send = {...next, textContent: '', click: () => {throw Error('send clicked');}};
  const answer = {isConnected: true, getClientRects: () => [1], textContent: 'Partial answer'};
  const makeRow = (key, actions, assistant = true) => ({
    isConnected: true, getClientRects: () => [1], getAttribute: () => key,
    querySelectorAll: selector => selector.startsWith('.ds-message') ? (assistant ? [answer] : []) : actions,
  });
  const rows = [makeRow('1', [next]), makeRow('2', options.onlyOld ? [send] :
    (options.duplicate ? [next, send, next] : [next, send]))];
  if (options.newer) rows.push(makeRow('3', [send], false));
  const window = {__fccActiveReqId: options.active ?? null, FccDeepSeekBg: {
    isRequestActive: () => !options.canceled,
    claimContinuation: () => ++claims === 1 && !options.reject,
  }};
  const context = vm.createContext({window, location: {
    origin: options.origin ?? 'https://chat.deepseek.com', pathname: '/a/chat/s/chat-id',
  }, document: {querySelectorAll: () => rows}, getComputedStyle: () => ({
    display: '', visibility: 'visible', pointerEvents: 'auto',
  })});
  vm.runInContext(script, context);
  return { go: (probe = false, chat = 'chat-id') => window.__fccNativeContinue('new-req', chat, '2', probe),
    count: () => clicks, claims: () => claims, window };
}
const good = fixture();
assert.equal(good.go(true), 'available');
assert.equal(good.count(), 0);
assert.equal(good.go(), 'started');
assert.equal(good.window.__fccContinueRequestId, 'new-req');
assert.equal(good.go(), 'stale');
assert.equal(good.count(), 1);
assert.equal(good.claims(), 1);
for (const [options, output] of [
  [{onlyOld:true}, 'missing'], [{newer:true}, 'wrong_message'], [{disabled:true}, 'disabled'],
  [{duplicate:true}, 'ambiguous'], [{canceled:true}, 'inactive'], [{reject:true}, 'inactive'],
  [{active:'another-request'}, 'inactive'], [{origin:'https://example.org'}, 'wrong_chat'],
]) {
  const f = fixture(options);
  assert.equal(f.go(), output);
  assert.equal(f.count(), 0);
}
assert.equal(fixture().go(false, 'different-chat'), 'wrong_chat');
console.log('Native Continue DOM fixtures passed.');
