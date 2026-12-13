// Run with node --test tools/test-deepseek-deepthink.cjs.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const test = require('node:test');
const vm = require('node:vm');

const source = fs.readFileSync(path.resolve(__dirname,
  '../app/src/main/java/com/example/fcc/auth/DeepSeekWebDeepThink.kt'), 'utf8');
const script = source.split('"""')[1];

function toggle(label, pressed, options = {}) {
  const attrs = { 'aria-pressed': pressed, 'aria-label': options.ariaLabel ?? null,
    'aria-disabled': options.disabled ? 'true' : null };
  return {
    textContent: label, isConnected: true, clicks: 0,
    getAttribute: name => attrs[name] ?? null,
    getBoundingClientRect() { return { width: this.hidden ? 0 : 12, height: 12 }; },
    setPressed(value) { attrs['aria-pressed'] = value; },
    click() { this.clicks++; },
  };
}

function fixture(buttons) {
  const window = {}, body = {};
  const controls = { parentElement: body, querySelectorAll: () => buttons };
  const composer = { parentElement: controls, isConnected: true };
  vm.runInNewContext(script, { window, document: { body },
    getComputedStyle: () => ({ visibility: 'visible', display: 'block', pointerEvents: 'auto' }) });
  return (enabled, ticket = {}, confirmOnly = false) =>
    window.__fccEnsureDeepThink(composer, enabled, ticket, confirmOnly);
}

test('already on or off does not click; Search stays unchanged', () => {
  const deep = toggle('DeepThink', 'true');
  const search = toggle('Search', 'true');
  const check = fixture([search, deep]);
  assert.equal(check(true), 'ready');
  deep.setPressed('false');
  assert.equal(check(false), 'ready');
  assert.equal(deep.clicks + search.clicks, 0);
});

test('waits for the actual state and toggles only once per request', () => {
  const deep = toggle('DeepThink', 'false');
  const buttons = [deep];
  const check = fixture(buttons);
  const next = {};
  assert.equal(check(true, next), 'pending');
  assert.equal(check(true, next), 'pending');
  assert.equal(deep.clicks, 1);
  buttons[0] = toggle('DeepThink', 'false');
  assert.equal(check(true, next), 'pending');
  assert.equal(buttons[0].clicks, 0);
  buttons[0].setPressed('true');
  assert.equal(check(true, next, true), 'ready');
  const medium = {};
  assert.equal(check(false, medium), 'pending');
  buttons[0].setPressed('false');
  assert.equal(check(false, medium, true), 'ready');
  assert.equal(buttons[0].clicks, 1);
});

test('ambiguous, unknown, disabled and wrong labels never click', () => {
  const wrong = toggle('Thought for 1 second', 'false');
  const a = toggle('DeepThink', 'false'), b = toggle('', 'true', { ariaLabel: 'DeepThink' });
  assert.equal(fixture([wrong])(true), 'missing');
  assert.equal(fixture([a, b])(true), 'ambiguous');
  assert.equal(fixture([toggle('DeepThink', 'mixed')])(true), 'invalid');
  assert.equal(fixture([toggle('DeepThink', 'false', { disabled: true })])(true), 'disabled');
  assert.equal(wrong.clicks + a.clicks + b.clicks, 0);
});

test('native edit can verify a pinned hidden mode without toggling mid-edit', () => {
  const deep = toggle('DeepThink', 'true');
  const check = fixture([deep]), ticket = {};
  assert.equal(check(true, ticket), 'ready');
  deep.hidden = true;
  assert.equal(check(true, ticket, true), 'ready');
  deep.setPressed('false');
  assert.equal(check(true, ticket, true), 'mismatch');
  assert.equal(deep.clicks, 0);
  deep.isConnected = false;
  assert.equal(check(false, ticket, true), 'missing');
});

function sendFixture(initial) {
  const callbacks = new Map();
  let nextId = 0, observer, sent = 0, claimed = 0, active = 'req';
  const errors = [];
  const deep = toggle('DeepThink', initial);
  const send = toggle('Send', null);
  send.querySelector = sel => sel === 'svg' ? {} : null;
  send.classList = { contains: () => false };
  send.click = () => { sent++; };
  const search = toggle('Search', 'false');
  const body = {};
  const wrapper = { parentElement: body, querySelectorAll(sel) {
    if (sel === '[aria-pressed]') return [search, deep];
    if (sel.startsWith('[role="button"].ds-button--primary')) return [send];
    return [send, search];
  } };
  class Textarea {
    constructor() { this.value = ''; this.isConnected = true; this.parentElement = wrapper; }
    focus() {}
    dispatchEvent() { return true; }
    getBoundingClientRect() { return { width: 12, height: 12 }; }
    set value(value) { this.current = value; }
    get value() { return this.current; }
  }
  const ta = new Textarea();
  const window = { HTMLTextAreaElement: Textarea, addEventListener() {}, removeEventListener() {},
    FccDeepSeekBg: {
      isRequestActive: id => id === active, onDiag() {}, onStreamError: (id, msg) => errors.push([id, msg]),
      claimSubmission(id) { if (id !== active) return false; claimed++; return true; },
    } };
  const context = { window, location: { origin: 'https://chat.deepseek.com', pathname: '/' },
    DataTransfer: class { setData() {} }, ClipboardEvent: class {},
    setInterval() { return 1; }, clearInterval() {},
    localStorage: { getItem: () => 'mock-session' }, Event: class {}, InputEvent: class {},
    document: { body, documentElement: {}, querySelectorAll: sel => sel === 'textarea' ? [ta] : [],
      addEventListener() {}, removeEventListener() {} },
    getComputedStyle: () => ({ visibility: 'visible', display: 'block', pointerEvents: 'auto' }),
    setTimeout(fn, delay) { callbacks.set(++nextId, { fn, delay }); return nextId; },
    clearTimeout(id) { callbacks.delete(id); },
    MutationObserver: class { constructor(fn) { observer = fn; } observe() {} disconnect() {} },
  };
  const auth = path.resolve(__dirname, '../app/src/main/java/com/example/fcc/auth');
  const hooks = Array.from({ length: 9 }, (_, i) =>
    fs.readFileSync(path.join(auth, `DeepSeekWebHookScript0${i + 1}.kt`), 'utf8').split('"""')[1]).join('');
  vm.createContext(context);
  vm.runInContext(script, context);
  window.__fccEnsureSearchOff = () => 'off';
  const transport = fs.readFileSync(path.join(auth, 'DeepSeekWebFileTransport.kt'), 'utf8').split('"""')[1];
  vm.runInContext(transport + hooks, context);
  function flush(maxDelay) {
    const entry = [...callbacks].find(([, timer]) => timer.delay <= maxDelay);
    if (entry) { callbacks.delete(entry[0]); entry[1].fn(); }
  }
  return { window, location: context.location, ta, deep, search, errors, flush, observe: () => observer(),
    get sent() { return sent; }, get claimed() { return claimed; }, cancel() { active = ''; } };
}

test('assembled send waits for DeepThink before filling and sending the chat', () => {
  const f = sendFixture('false');
  f.window.__fccSendPrompt('req', 'pergunta', null, true);
  assert.equal(f.deep.clicks, 1);
  assert.equal(f.ta.value, '');
  assert.equal(f.sent, 0);
  f.deep.setPressed('true');
  f.observe();
  f.flush(50);
  assert.equal(f.ta.value, 'pergunta');
  assert.equal(f.sent, 0);
  f.flush(50);
  assert.equal(f.sent, 1);
  assert.equal(f.claimed, 1);
  assert.equal(f.search.clicks, 0);
});

test('assembled send does not send after mode drift or cancellation', () => {
  const f = sendFixture('true');
  f.window.__fccSendPrompt('req', 'pergunta', null, true);
  f.deep.setPressed('false');
  f.flush(50);
  assert.equal(f.sent + f.claimed + f.deep.clicks, 0);
  f.flush(60000);
  assert.match(f.errors[0][1], /DeepThink.*mismatch/);

  const cancelled = sendFixture('false');
  cancelled.window.__fccSendPrompt('req', 'pergunta', null, true);
  cancelled.cancel();
  cancelled.deep.setPressed('true');
  cancelled.observe();
  cancelled.flush(50);
  assert.equal(cancelled.ta.value, '');
  assert.equal(cancelled.sent + cancelled.claimed, 0);
});

test('continuation only sends in the exact chat, even if navigation changes after filling', () => {
  const original = sendFixture('true');
  original.location.pathname = '/a/chat/s/original/';
  original.window.__fccSendPrompt('req', 'continue', 'original', true);
  original.flush(50);
  assert.equal(original.sent, 1);
  assert.equal(original.claimed, 1);

  const moved = sendFixture('true');
  moved.location.pathname = '/a/chat/s/original';
  moved.window.__fccSendPrompt('req', 'continue', 'original', true);
  assert.equal(moved.ta.value, 'continue');
  moved.location.pathname = '/a/chat/s/other';
  moved.flush(50);
  assert.equal(moved.sent + moved.claimed, 0);
  assert.match(moved.errors[0][1], /chat remoto mudou/);
});
