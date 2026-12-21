// Run with: node --test tools/build_scriptlets.test.mjs
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';
import vm from 'node:vm';
import { countUnknown } from './build_scriptlets.mjs';

const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..');
const bundleText = readFileSync(join(ROOT, 'app/src/main/assets/scripts/scriptlets.js'), 'utf8');
const stubs = JSON.parse(readFileSync(join(ROOT, 'tools/filterlists/scriptlet_stubs.json'), 'utf8'));

function load() {
    const sandbox = {};
    sandbox.window = sandbox;
    sandbox.self = sandbox;
    sandbox.document = { location: { href: 'https://example.com/', hostname: 'example.com' } };
    const ctx = vm.createContext(sandbox);
    const before = new Set(Object.getOwnPropertyNames(ctx));
    const table = vm.runInContext(bundleText, ctx)();
    const added = Object.getOwnPropertyNames(ctx).filter((n) => !before.has(n));
    return { table, added };
}

test('bundle evaluates, defines no globals and is frozen', () => {
    const { table, added } = load();
    assert.deepEqual(added, []);
    assert.ok(Object.isFrozen(table));
    assert.equal(table.constructor, undefined, 'only scriptlets answer to a name');
});

test('required scriptlets exist', () => {
    const { table } = load();
    for (const n of ['json-prune', 'set-constant', 'abort-on-property-read', 'prevent-window-open', 'no-setTimeout-if', 'aopr']) {
        const stub = stubs.resources.find((r) => r.name === `${n}.js` || r.aliases.includes(n));
        const [canonical] = JSON.parse(Buffer.from(stub.content, 'base64').toString());
        assert.equal(typeof table[canonical], 'function', n);
    }
});

test('every stub names a bundled scriptlet by its canonical name', () => {
    const { table } = load();
    assert.ok(stubs.resources.length > 90);
    for (const r of stubs.resources) {
        const body = JSON.parse(Buffer.from(r.content, 'base64').toString());
        assert.equal(`${body[0]}.js`, r.name);
        assert.equal(r.kind, 'template');
        assert.equal(body.length, 11);
        assert.equal(typeof table[body[0]], 'function', body[0]);
        assert.equal(body[1], '{{1}}');
        assert.equal(body[10], '{{10}}');
    }
});

test('exactly the scriptlets that need trust are marked', () => {
    for (const r of stubs.resources) {
        const trusted = r.name.startsWith('trusted-') || r.name === 'prevent-clipboard-write.js';
        assert.equal(r.permission, trusted ? 1 : undefined, r.name);
    }
    const of = (name) => stubs.resources.find((r) => r.name === name || r.aliases.includes(name));
    assert.equal(of('rpnt.js').permission, 1);
    assert.equal(of('trusted-prevent-xhr.js').permission, 1, 'uBO forgot requiresTrust on this one');
    assert.equal(of('rmnt.js').permission, undefined);
    assert.equal(of('set-cookie.js').permission, undefined);
});

test('the bundle is minified: every frame compiles it', () => {
    const code = bundleText.slice(bundleText.indexOf('*/') + 2);
    assert.ok(!/^\s+\S/m.test(code.trim().replace(/`(?:[^`\\]|\\[\s\S])*`/g, '``')), 'no indentation');
    assert.ok(bundleText.length < 135_000, `${bundleText.length} bytes; measure the compile time before raising this`);
    assert.match(bundleText, /uBlock Origin [\d.]+\n[\s\S]*Raymond Hill[\s\S]*GNU General Public License/);
});

test('scriptlets that leave a global behind are not bundled', () => {
    const { table } = load();
    assert.equal(table['trusted-create-html'], undefined);
    assert.ok(!/\b(?:self|window|globalThis)\.trustedCreateHTML\b/.test(bundleText));
});

test('redirect scripts used as scriptlets are bundled and named by the last line of their resource', () => {
    const { table } = load();
    const resources = JSON.parse(readFileSync(join(ROOT, 'app/src/main/assets/adblock/resources.json'), 'utf8'));
    assert.ok(stubs.redirect_scriptlets.some((r) => r.name === 'noeval.js'));
    for (const { name } of stubs.redirect_scriptlets) {
        const resource = resources.find((r) => r.name === name);
        assert.equal(resource.kind.mime, 'application/javascript', `${name} still works as a redirect`);
        const code = Buffer.from(resource.content, 'base64').toString();
        const calls = code.split('\n').filter((line) => line.startsWith('['));
        assert.deepEqual(calls, [JSON.stringify([name.replace(/\.js$/, '')])], name);
        assert.equal(typeof table[JSON.parse(calls[0])[0]], 'function', name);
        assert.doesNotThrow(() => new vm.Script(code), name);
    }
});

/** A page with the DOM the storage and node scriptlets touch; returns what they changed. */
function runInPage(name, args) {
    const items = new Map();
    const page = {
        items, console,
        document: { cookie: '', baseURI: 'https://example.com/', readyState: 'complete', location: { href: 'https://example.com/' } },
        localStorage: { getItem: (k) => items.get(k) ?? null, setItem: (k, v) => { items.set(k, v); } },
    };
    page.window = page;
    page.self = page;
    for (const type of ['Request', 'XMLHttpRequest', 'EventTarget']) { page[type] = class {}; }
    page.fetch = () => {};
    page.structuredClone = () => {};
    const ctx = vm.createContext(page);
    const before = Object.getOwnPropertyNames(ctx);
    vm.runInContext(bundleText, ctx)()[name](...args);
    assert.deepEqual(Object.getOwnPropertyNames(ctx), before, `${name} adds no global`);
    return page;
}

test('storage and cookie scriptlets work in the page world and add no global', () => {
    assert.equal(runInPage('set-local-storage-item', ['seen', 'true']).items.get('seen'), 'true');
    assert.equal(runInPage('set-local-storage-item', ['seen', 'evil()']).items.size, 0, 'only safe values without trust');
    assert.equal(runInPage('trusted-set-local-storage-item', ['seen', 'v1.2']).items.get('seen'), 'v1.2');
    assert.match(runInPage('set-cookie', ['consent', 'reject']).document.cookie, /^consent=reject; path=\/$/);
    assert.equal(runInPage('set-cookie', ['consent', 'any value']).document.cookie, '');
});

test('unknown scriptlet names are counted, comments and empty exceptions are not', () => {
    const text = ['a.com##+js(aopr, x)', 'a.com##+js(no-such.js, x)', 'a.com#@#+js(no-such)', 'a.com#@#+js()',
        '! a.com##+js(commented)', '||a.com^$script'].join('\n');
    const { total, unknown } = countUnknown(text, new Set(['aopr']));
    assert.equal(total, 3);
    assert.deepEqual([...unknown], [['no-such.js', 1], ['no-such', 1]]);
});
