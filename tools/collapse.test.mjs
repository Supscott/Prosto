// Run with: node --test tools/collapse.test.mjs
// Drives assets/scripts/collapse.js, inside content_bootstrap.js, against fake window/document
// objects (no jsdom in this repo). APP-599.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';
import vm from 'node:vm';

const SCRIPTS = join(dirname(fileURLToPath(import.meta.url)), '..', 'app/src/main/assets/scripts');
const asset = (name) => readFileSync(join(SCRIPTS, name), 'utf8');
const source = asset('content_bootstrap.js')
    .replaceAll('@@BRIDGE_NAME@@', 'bridgeXyz')
    .replaceAll('@@BLOB_BRIDGE_NAME@@', 'blobBridgeXyz')
    .replace('/*@@COLLAPSE@@*/', () => asset('collapse.js').trimEnd())
    .replace('/*@@SCRIPTLETS@@*/', 'function () { return {}; }')
    .replace('/*@@PROCEDURAL@@*/', 'function () {}');

const AD = 'https://ads.example/banner';
const FINE = 'https://site.example/photo';

/**
 * Runs the bootstrap on a page. `blocked` lists the addresses the app blocked; `off` makes the
 * bridge answer that blocking is off.
 */
function boot({ blocked = [AD], off = false, hostname = 'site.example' } = {}) {
    const listeners = {};
    const asked = [];
    const observed = [];
    let timers = [];
    let sheets = [];
    let changed;
    class Element {
        #attributes = new Map();
        constructor(localName, { loading, srcdoc, ...native } = {}) {
            Object.assign(this, { localName, loading, native });
            if (srcdoc) this.#attributes.set('srcdoc', srcdoc);
        }
        hasAttribute(name) { return this.#attributes.has(name); }
        setAttribute(name, value) { this.#attributes.set(name, value); }
        removeAttribute(name) { this.#attributes.delete(name); }
        get marks() { return [...this.#attributes.keys()].filter((name) => name !== 'srcdoc'); }
    }
    // Every address and size sits in `native`, read through a getter of the type's prototype.
    const elementType = (...names) => {
        class Type extends Element {}
        for (const name of names) {
            Object.defineProperty(Type.prototype, name, { configurable: true, get() { return this.native[name]; } });
        }
        return Type;
    };
    const types = {
        HTMLImageElement: elementType('currentSrc', 'naturalWidth', 'naturalHeight'),
        HTMLIFrameElement: elementType('src'),
        HTMLEmbedElement: elementType('src'),
        HTMLObjectElement: elementType('data'),
    };
    class CSSStyleSheet { replaceSync(text) { this.text = text; } }
    class MutationObserver {
        constructor(callback) { changed = callback; }
        observe(el) { observed.push(el); }
    }
    const document = {
        addEventListener: (type, fn) => (listeners[type] ||= new Set()).add(fn),
        removeEventListener: (type, fn) => listeners[type].delete(fn),
        getElementById: () => null,
        get adoptedStyleSheets() { return sheets; },
        set adoptedStyleSheets(value) { sheets = value; },
    };
    const window = {
        bridgeXyz: {
            isEnabled: () => false, // the script stops after the collapser
            blocked: (frame, urls) => {
                asked.push(urls.split('\n'));
                return off ? '' : urls.split('\n').map((url) => (blocked.includes(url) ? '1' : '0')).join('');
            },
        },
        addEventListener() {},
        setTimeout: (fn) => timers.push(fn),
    };
    const context = vm.createContext({
        window, document, Element, ...types, CSSStyleSheet, MutationObserver,
        location: { hostname, pathname: '/', href: `https://${hostname}/` },
    });
    context.globalThis = context;
    vm.runInContext(source, context);
    // What the page's scripts may replace later: none of it may see the collapser.
    let seen = 0;
    const spy = () => { seen++; };
    window.setTimeout = MutationObserver.prototype.observe = spy;
    for (const name of ['hasAttribute', 'setAttribute', 'removeAttribute']) Element.prototype[name] = spy;
    for (const { prototype } of Object.values(types)) {
        for (const name of Object.getOwnPropertyNames(prototype)) {
            if (name !== 'constructor') Object.defineProperty(prototype, name, { get: spy });
        }
    }

    return {
        asked,
        observed,
        seenByPage: () => seen,
        listenerCount: () => (listeners.load?.size ?? 0) + (listeners.error?.size ?? 0),
        rules: () => sheets.map((sheet) => sheet.text),
        img: (currentSrc, { size = 1, loading = 'eager' } = {}) =>
            new types.HTMLImageElement('img', { loading, currentSrc, naturalWidth: size, naturalHeight: size }),
        frame: (src, srcdoc) => new types.HTMLIFrameElement('iframe', { loading: 'eager', src, srcdoc }),
        embed: (src) => new types.HTMLEmbedElement('embed', { src }),
        object: (data) => new types.HTMLObjectElement('object', { data }),
        other: (localName) => new Element(localName),
        fire(type, el, isTrusted = true) {
            [...(listeners[type] ?? [])].forEach((fn) => fn({ type, target: el, isTrusted }));
        },
        change(el, native) {
            Object.assign(el.native, native);
            changed([{ target: el }]);
        },
        runTimers() {
            const due = timers;
            timers = [];
            due.forEach((fn) => fn());
        },
        isHidden: (el) => el.marks.length === 1 && sheets.some(({ text }) => text === `[${el.marks[0]}]{display:none!important}`),
    };
}

/** The elements load and the collapser gets its answer. */
function load(page, ...elements) {
    elements.forEach((el) => page.fire('load', el));
    page.runTimers();
}

test('blocked images, frames, objects and embeds are hidden with one question', () => {
    const page = boot();
    const elements = [page.img(AD), page.frame(AD), page.object(AD), page.embed(AD)];
    elements.forEach((el) => page.fire('load', el));
    assert.deepEqual(elements.map(page.isHidden), [false, false, false, false]); // the page's own handlers run first
    page.runTimers();
    assert.deepEqual(elements.map(page.isHidden), [true, true, true, true]);
    assert.deepEqual(page.asked, [[AD, AD, AD, AD]]);
    assert.equal(page.rules().length, 1);
    assert.equal(page.seenByPage(), 0);
});

test('an allowed frame or tiny image next to a blocked one is not touched', () => {
    const page = boot();
    const elements = [page.frame(FINE), page.img(AD), page.img(FINE)];
    load(page, ...elements);
    assert.deepEqual(elements.map((el) => el.marks.length), [0, 1, 0]);
});

test('a picture of a real size, a data: image, a srcdoc frame and a script are not asked about', () => {
    const page = boot();
    load(page, page.img(FINE, { size: 300 }), page.img('data:image/gif;base64,R0lGODlhAQABAAAAACw='), page.frame(''),
        page.frame(AD, '<p>'), page.other('script'), page.other('constructor'));
    assert.deepEqual(page.asked, []);
    assert.deepEqual(page.rules(), []);
});

test('a failed image is asked about whatever its size', () => {
    const page = boot();
    const img = page.img(AD, { size: 40 });
    page.fire('error', img);
    page.runTimers();
    assert.equal(page.isHidden(img), true);
});

test('an event the page made up is ignored', () => {
    const page = boot();
    page.fire('load', page.img(AD), false);
    page.runTimers();
    assert.deepEqual(page.asked, []);
});

test('an address with a line break can not shift the answers', () => {
    const page = boot();
    const elements = [page.frame(`https://[odd\n${AD}`), page.frame(FINE)];
    load(page, ...elements);
    assert.deepEqual(page.asked, [[FINE]]);
    assert.deepEqual(elements.map(page.isHidden), [false, false]);
});

test('an eager element shows again only when its new address turns out allowed', () => {
    const page = boot({ blocked: [AD, `${AD}2`] });
    const img = page.img(AD);
    load(page, img);
    page.change(img, { currentSrc: `${AD}2` });
    assert.equal(page.isHidden(img), true); // no flash between two ads
    load(page, img);
    assert.equal(page.isHidden(img), true);
    page.change(img, { currentSrc: FINE, naturalWidth: 300, naturalHeight: 200 });
    load(page, img);
    assert.equal(img.marks.length, 0);
    assert.equal(page.seenByPage(), 0);
});

test('a hidden element that gets a data: address shows again', () => {
    const page = boot();
    const img = page.img(AD);
    load(page, img);
    page.change(img, { currentSrc: 'data:image/png;base64,AAAA' });
    load(page, img);
    assert.equal(img.marks.length, 0);
});

test('a lazy image and an object show at once on a new address: hidden they would never load it', () => {
    const page = boot();
    const elements = [page.img(AD, { loading: 'lazy' }), page.object(AD)];
    load(page, ...elements);
    assert.deepEqual(page.observed, elements);
    page.change(elements[0], { currentSrc: FINE });
    page.change(elements[1], { data: FINE });
    assert.deepEqual(elements.map((el) => el.marks.length), [0, 0]);
});

test('with blocking off the listeners go away after the first question', () => {
    const page = boot({ off: true });
    const frame = page.frame(AD);
    load(page, frame);
    assert.equal(frame.marks.length, 0);
    assert.equal(page.listenerCount(), 0);
});

test('a long queue is asked in batches, one per timer', () => {
    const page = boot();
    const images = Array.from({ length: 450 }, (_, i) => page.img(i % 2 ? AD : FINE));
    load(page, ...images);
    assert.deepEqual(page.asked.map((urls) => urls.length), [200]);
    for (let i = 0; i < 3; i++) page.runTimers();
    assert.deepEqual(page.asked.map((urls) => urls.length), [200, 200, 50]);
    assert.equal(images.every((el, i) => page.isHidden(el) === (i % 2 === 1)), true);
});

test('nothing is installed on a challenge page', () => {
    assert.equal(boot({ hostname: 'challenges.cloudflare.com' }).listenerCount(), 0);
});
