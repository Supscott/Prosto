// Run with: node --test tools/content_bootstrap_orientation.test.mjs
// Drives the screen.orientation.lock() bridge of assets/scripts/content_bootstrap.js against fake
// window/document objects (no jsdom in this repo). PRO-547.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';
import vm from 'node:vm';

const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..');
const source = readFileSync(join(ROOT, 'app/src/main/assets/scripts/content_bootstrap.js'), 'utf8')
    .replaceAll('@@BRIDGE_NAME@@', 'bridgeXyz')
    .replaceAll('@@BLOB_BRIDGE_NAME@@', 'blobBridgeXyz')
    .replace('/*@@COLLAPSE@@*/', 'function () {}')
    .replace('/*@@SCRIPTLETS@@*/', 'function () { return {}; }')
    .replace('/*@@PROCEDURAL@@*/', 'function () {}');

const PLAYER = { left: 0, top: 0, right: 400, bottom: 230, width: 400, height: 230 };
const ON_PLAYER = { clientX: 380, clientY: 210 };
const ELSEWHERE = { clientX: 100, clientY: 600 };

function boot({ players = [PLAYER], shadowPlayers = [] } = {}) {
    const listeners = {};
    const calls = [];
    const timers = new Map();
    let timerId = 0;
    const listen = (type, fn) => (listeners[type] ||= []).push(fn);
    const query = (boxes) => () => boxes.map((box) => ({ getBoundingClientRect: () => box }));
    class ShadowRoot { querySelectorAll = query(shadowPlayers); }
    class ScreenOrientation {
        lock() { return 'native'; }
        unlock() { return 'native'; }
    }
    const nativeLock = ScreenOrientation.prototype.lock;
    const window = {
        bridgeXyz: {
            isEnabled: () => false, // the script stops after the orientation section
            lockOrientation: (o) => calls.push(`lock ${o}`),
            unlockOrientation: () => calls.push('unlock'),
        },
        innerHeight: 800,
        addEventListener: listen,
        setTimeout: (fn) => { timers.set(++timerId, fn); return timerId; },
        clearTimeout: (id) => timers.delete(id),
    };
    const document = { fullscreenElement: null, addEventListener: listen, getElementById: () => null, querySelectorAll: query(players) };
    const context = vm.createContext({ window, document, ScreenOrientation, ShadowRoot, location: { hostname: 'site.example', pathname: '/' } });
    context.globalThis = context;
    vm.runInContext(source, context);
    // What a page or a timer scriptlet may do later.
    window.setTimeout = window.clearTimeout = () => { throw new Error('the page sees the bridge'); };

    const page = {
        calls,
        isNative: () => ScreenOrientation.prototype.lock === nativeLock,
        lock: (...args) => new ScreenOrientation().lock(...args),
        fire(type, at = ON_PLAYER, { isTrusted = true, inShadow = false, handler } = {}) {
            const point = type === 'touchend' ? { changedTouches: [at] } : at;
            const event = { type, isTrusted, ...point, composedPath: () => (inShadow ? [new ShadowRoot()] : []) };
            (listeners[type] || []).forEach((fn) => fn(event));
            handler?.();
        },
        /** One finger tap; `handlers` are the page's own, by event type. */
        tap(at = ON_PLAYER, handlers = {}) {
            for (const type of ['pointerdown', 'pointerup', 'touchend', 'click']) page.fire(type, at, { handler: handlers[type] });
        },
        setFullscreen(on) {
            document.fullscreenElement = on ? {} : null;
            listeners.fullscreenchange.forEach((fn) => fn({}));
        },
        runTimers() { const due = [...timers.values()]; timers.clear(); due.forEach((fn) => fn()); },
    };
    return page;
}

test('a tap away from a player leaves the native functions alone', () => {
    const page = boot();
    page.tap(ELSEWHERE);
    assert.equal(page.isNative(), true);
    const without = boot({ players: [] });
    without.tap();
    without.fire('keydown');
    assert.equal(without.isNative(), true);
});

test('a tiny video or canvas is not a player', () => {
    const page = boot({ players: [{ ...PLAYER, width: 1, height: 1 }] });
    page.tap();
    assert.equal(page.isNative(), true);
});

test('a scripted event does not swap the functions', () => {
    const page = boot();
    page.fire('click', ON_PLAYER, { isTrusted: false });
    assert.equal(page.isNative(), true);
});

test('the swap is dropped when no fullscreen follows the tap', () => {
    const page = boot();
    page.tap();
    assert.equal(page.isNative(), false);
    page.runTimers();
    assert.equal(page.isNative(), true);
});

for (const type of ['pointerup', 'touchend', 'click']) {
    test(`a request made in a ${type} handler rotates once fullscreen starts`, () => {
        const page = boot();
        page.tap(ON_PLAYER, { [type]: () => page.lock('landscape') });
        assert.deepEqual(page.calls, []);
        page.runTimers(); // fullscreen may start after the swap was dropped
        page.setFullscreen(true);
        assert.deepEqual(page.calls, ['lock landscape']);
    });
}

test('a request made in a keydown handler outlives the click of the same key', () => {
    const page = boot();
    page.fire('keydown', {}, { handler: () => page.lock('landscape') });
    page.fire('click');
    page.setFullscreen(true);
    assert.deepEqual(page.calls, ['lock landscape']);
});

test('a player in a shadow tree is found', () => {
    const page = boot({ players: [], shadowPlayers: [PLAYER] });
    page.fire('click', ON_PLAYER, { inShadow: true });
    assert.equal(page.isNative(), false);
});

test('fullscreen without a request does not rotate, and an old request is not reused', () => {
    const page = boot();
    page.tap(ON_PLAYER, { click: () => page.lock('landscape') });
    page.tap();
    page.setFullscreen(true);
    assert.deepEqual(page.calls, []);
});

test('the functions work during fullscreen and are native again after it', () => {
    const page = boot();
    page.setFullscreen(true);
    page.lock('portrait');
    page.setFullscreen(false);
    assert.deepEqual(page.calls, ['lock portrait', 'unlock']);
    assert.equal(page.isNative(), true);
});

test('a missing or unknown orientation is rejected as the native function does', async () => {
    const page = boot();
    page.setFullscreen(true);
    const prefix = "Failed to execute 'lock' on 'ScreenOrientation': ";
    const failure = (...args) => page.lock(...args).then(() => 'resolved', (e) => `${e.name}: ${e.message}`);
    assert.equal(await failure(), `TypeError: ${prefix}1 argument required, but only 0 present.`);
    for (const value of ['foo', undefined, null, '']) {
        assert.equal(await failure(value), `TypeError: ${prefix}The provided value '${value}' is not a valid enum value of type OrientationLockType.`);
    }
    assert.deepEqual(page.calls, []);
});

test('every valid orientation reaches the app', async () => {
    const page = boot();
    page.setFullscreen(true);
    const valid = ['any', 'natural', 'landscape', 'portrait', 'portrait-primary', 'portrait-secondary', 'landscape-primary', 'landscape-secondary'];
    for (const value of valid) await page.lock(value);
    assert.deepEqual(page.calls, valid.map((value) => `lock ${value}`));
});
