#!/usr/bin/env node
// Builds the static uBlock Origin scriptlet bundle and the adblock-rust stub resources (CB-09).
//
//   node tools/build_scriptlets.mjs            download the pinned uBO tag, rebuild both outputs
//   node tools/build_scriptlets.mjs --src DIR  same, from an already extracted uBO source tree
//   node tools/build_scriptlets.mjs --check    offline: committed outputs match the recorded hashes, and
//                                              the ubo lists name (almost) no scriptlet we do not have
//   node tools/build_scriptlets.mjs --update-hashes   rebuild and rewrite the hash constants below
//
// Outputs (never edit by hand):
//   app/src/main/assets/scripts/scriptlets.js     function expression returning a frozen name map
//   tools/filterlists/scriptlet_stubs.json        adblock-rust template resources (data, not code)

import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { mkdtempSync, mkdirSync, readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const UBO_TAG = '1.76.2';
const UBO_TARBALL_SHA256 = '10d9a1f2436dc9fd56468dafe607fbb714198dd5b68196df445c604abf7d8171';
const BUNDLE_SHA256 = 'f8082cc921ffb6730d4065e9e2a2e2d54bf671ec3822463832f7a9c290bc1a0a';
const STUBS_SHA256 = 'e7c4e0a438d1792da9c8aaff1ec7267b3499c70273b6462d7b3c1e9a60c46cc9';

const MAX_ARGS = 10;
const TRUSTED_PERMISSION = 1;

// uBO scriptlets left out of the bundle, each with its reason. uBO runs scriptlets of its ISOLATED
// world apart from the page; here every scriptlet runs in the page's own world, so a new uBO release
// needs a look at them: no global left behind, nothing that needs an extension API.
const SKIPPED = new Map([
    ['trusted-create-html.js', 'marks its frame with window.trustedCreateHTML, which the page would see'],
]);

// Redirect resources that lists also run as scriptlets (`##+js(noeval)`), as uBO allows. The engine
// answers such a rule with the resource's text, so tools/build_adblock_resources.py ends that text
// with a line naming the bundle entry (`["noeval"]`), as if it were a stub.
// Left out: google-ima.js (one rule, 15 KB in every frame).
const REDIRECT_SCRIPTLETS = ['fingerprint2.js', 'noeval.js', 'nofab.js', 'popads-dummy.js', 'popads.js'];

// Most scriptlet rules of uBlock's own lists that may name a scriptlet we do not have.
const MAX_UNKNOWN_SHARE = 0.01;

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const LISTS_DIR = join(ROOT, 'tools/filterlists');
const BUNDLE_PATH = join(ROOT, 'app/src/main/assets/scripts/scriptlets.js');
const STUBS_PATH = join(ROOT, 'tools/filterlists/scriptlet_stubs.json');
const SELF_PATH = fileURLToPath(import.meta.url);
const MINIFIER = join(ROOT, 'tools/js_minify.mjs');

const sha256 = (data) => createHash('sha256').update(data).digest('hex');
const die = (msg) => { console.error(`build_scriptlets: ${msg}`); process.exit(1); };

const bareName = (n) => (n.endsWith('.js') ? n.slice(0, -3) : n);

/** uBO forgot the flag on trusted-prevent-xhr; every trusted-* name is trusted-only. */
export const needsTrust = (s) => s.requiresTrust === true || s.name.startsWith('trusted-');

/** Selects the scriptlets we can run from a document-start script and orders them. */
export function selectScriptlets(all) {
    const byName = new Map(all.map((s) => [s.name, s]));
    const skipped = [];
    const kept = [];
    for (const s of all) {
        if (s.name.endsWith('.fn')) { continue; }
        if (SKIPPED.has(s.name)) { skipped.push([s.name, SKIPPED.get(s.name)]); continue; }
        kept.push(s);
    }
    kept.sort((a, b) => a.name.localeCompare(b.name));
    // Transitive dependency closure, each helper emitted once.
    const helpers = new Map();
    const visit = (name, owner) => {
        const d = byName.get(name);
        if (d === undefined) { die(`${owner} depends on unknown ${name}`); }
        if (helpers.has(name)) { return; }
        helpers.set(name, d);
        for (const dep of d.dependencies ?? []) { visit(dep, d.name); }
    };
    for (const s of kept) {
        helpers.set(s.name, s);
        for (const dep of s.dependencies ?? []) { visit(dep, s.name); }
    }
    return { kept, skipped, functions: [...helpers.values()].sort((a, b) => a.name.localeCompare(b.name)) };
}

/** All names a rule may use for a scriptlet: canonical (no `.js`), `.js` form, and uBO aliases. */
export function keysOf(s) {
    const keys = new Set([bareName(s.name), s.name]);
    for (const a of s.aliases ?? []) { keys.add(bareName(a)); keys.add(a); }
    return [...keys];
}

/** A redirect resource's script as a function; its licence comment is the one in the bundle's header. */
function redirectFunction({ name, code }) {
    const fnName = `redirect_${bareName(name).replace(/\W/g, '_')}`;
    return { fnName, decl: `function ${fnName}() {\n${code.replace(/^\s*\/\*[\s\S]*?\*\//, '').trim()}\n}` };
}

export function buildBundle(all, redirects, tag) {
    const { kept, skipped, functions } = selectScriptlets(all);
    const seenFnNames = new Map();
    const decls = functions.map((s) => {
        const code = s.fn.toString().trim();
        if (!/^(async\s+)?function\b|^class\b/.test(code)) { die(`${s.name}: unsupported declaration shape`); }
        if (!s.fn.name) { die(`${s.name}: anonymous function`); }
        if (seenFnNames.has(s.fn.name)) { die(`function name clash: ${s.fn.name} (${s.name}, ${seenFnNames.get(s.fn.name)})`); }
        seenFnNames.set(s.fn.name, s.name);
        return code;
    });
    // Only canonical names: the stubs turn an alias into its scriptlet's canonical name.
    const owners = new Map();
    const entries = [];
    for (const redirect of redirects) {
        const { fnName, decl } = redirectFunction(redirect);
        if (seenFnNames.has(fnName)) { die(`function name clash: ${fnName}`); }
        decls.push(decl);
        owners.set(bareName(redirect.name), redirect.name);
        entries.push(`    ${JSON.stringify(bareName(redirect.name))}: ${fnName},`);
    }
    for (const s of kept) {
        for (const key of keysOf(s)) {
            if (owners.has(key) && owners.get(key) !== s.name) { die(`alias clash: ${key}`); }
            owners.set(key, s.name);
        }
        entries.push(`    ${JSON.stringify(bareName(s.name))}: ${s.fn.name},`);
    }
    const header = `/*
 * Prosto scriptlet bundle. GENERATED by tools/build_scriptlets.mjs, do not edit.
 *
 * Contains scriptlet code from uBlock Origin ${tag}
 * https://github.com/gorhill/uBlock
 * Copyright (C) 2014-present Raymond Hill
 * Licensed under the GNU General Public License v3.0 or later.
 *
 * Changed for size only, as every frame compiles it: comments and indentation are removed and local
 * variables have short names (tools/js_minify.mjs). The readable source is the uBlock release above.
 *
 * This file is one function expression and runs nothing by itself. Use it as
 *     const scriptlets = (<contents of this file>)();
 * It returns a frozen map without a prototype: canonical scriptlet name (no ".js") -> function(...args).
 * The engine supplies only names and string arguments; no code is ever evaluated from a string.
 * Everything lives in the closure, no global is defined or read except ones the scriptlets
 * themselves touch when they run (as in uBO).
 */
`;
    const code = `(function prostoScriptlets() {
const scriptletGlobals = {};

${decls.join('\n\n')}

return Object.freeze({
    __proto__: null,
${entries.join('\n')}
});
})
`;
    return { header, code, kept, skipped };
}

/** Comments and indentation out, local names short; the parser needs the flag, hence a process of its own. */
export const minify = (code) => execFileSync(process.execPath, ['--expose-internals', MINIFIER], { input: code, encoding: 'utf8' });

export function buildStubs(kept, redirects, tag) {
    const resources = kept.map((s) => {
        const canonical = bareName(s.name);
        const args = Array.from({ length: MAX_ARGS }, (_, i) => `"{{${i + 1}}}"`).join(',');
        const body = `["${canonical}",${args}]`;
        const aliases = keysOf(s).filter((k) => k !== s.name);
        const stub = { name: s.name, aliases, kind: 'template', content: Buffer.from(body).toString('base64') };
        return needsTrust(s) ? { ...stub, permission: TRUSTED_PERMISSION } : stub;
    });
    const doc = {
        _format: [
            'GENERATED by tools/build_scriptlets.mjs from uBlock Origin ' + tag + '. Do not edit.',
            'Each entry is an adblock-rust Resource: {name, aliases, kind, content}.',
            'kind "template": content is base64 of a JSON array body',
            `["<canonical scriptlet name>","{{1}}","{{2}}",...,"{{${MAX_ARGS}}}"] with ${MAX_ARGS} argument slots.`,
            'The engine fills {{n}} with the filter arguments of ##+js(name, a1, a2, ...) and the native',
            'wrapper parses the resulting injected_script text back into [name, arg1, ...], dropping',
            'unfilled {{n}} slots. The name is the key into the scriptlets.js bundle map.',
            '"permission": 1 marks a scriptlet only a trusted list may use (TRUSTED in native core.rs).',
            '"redirect_scriptlets": redirect resources the bundle also runs as scriptlets.',
            'Format pinned by native/adblock-jni/tests/engine.rs (CB-01).',
        ],
        redirect_scriptlets: redirects.map(({ name, aliases }) => ({ name, aliases })),
        resources,
    };
    return JSON.stringify(doc, null, 2) + '\n';
}

/** How many scriptlet rules (`##+js(name, …)` and exceptions) of `text` there are, and the names not in `known`. */
export function countUnknown(text, known) {
    let total = 0;
    const unknown = new Map();
    for (const line of text.split('\n')) {
        if (line.startsWith('!')) { continue; }
        const name = /#@?#\+js\(\s*([^,)]+)/.exec(line)?.[1].trim();
        if (!name) { continue; }
        total++;
        if (!known.has(bareName(name))) { unknown.set(name, (unknown.get(name) ?? 0) + 1); }
    }
    return { total, unknown };
}

/** Prints and checks the share of rules in uBlock's own lists whose scriptlet we do not have. */
function checkCoverage(stubsText) {
    const { resources, redirect_scriptlets: redirects } = JSON.parse(stubsText);
    const known = new Set([...resources, ...redirects].flatMap((r) => [r.name, ...r.aliases]).map(bareName));
    const lists = readdirSync(LISTS_DIR).filter((f) => /^ubo-.*\.txt$/.test(f));
    const { total, unknown } = countUnknown(lists.map((f) => readFileSync(join(LISTS_DIR, f), 'utf8')).join('\n'), known);
    const missing = [...unknown.values()].reduce((a, b) => a + b, 0);
    const names = [...unknown].sort((a, b) => b[1] - a[1]).slice(0, 10).map(([n, c]) => `${n} ${c}`).join(', ');
    console.log(`ubo lists: ${missing} of ${total} scriptlet rules name an unknown scriptlet (${(100 * missing / total).toFixed(2)}%): ${names || 'none'}`);
    if (total === 0 || missing / total > MAX_UNKNOWN_SHARE) {
        die(`over ${MAX_UNKNOWN_SHARE * 100}%: move UBO_TAG to a release that has them, or extend REDIRECT_SCRIPTLETS`);
    }
}

async function loadUbo(srcDir) {
    const load = (path) => import(pathToFileURL(join(srcDir, path)).href);
    const all = (await load('src/js/resources/scriptlets.js')).builtinScriptlets;
    const details = (await load('src/js/redirect-resources.js')).default;
    const redirects = REDIRECT_SCRIPTLETS.map((name) => {
        if (!details.has(name)) { die(`no redirect resource ${name}`); }
        const code = readFileSync(join(srcDir, 'src/web_accessible_resources', name), 'utf8');
        return { name, aliases: [details.get(name).alias ?? []].flat(), code };
    });
    return { all, redirects };
}

async function downloadUbo() {
    const url = `https://github.com/gorhill/uBlock/archive/refs/tags/${UBO_TAG}.tar.gz`;
    const res = await fetch(url);
    if (!res.ok) { die(`download failed: ${res.status} ${url}`); }
    const buf = Buffer.from(await res.arrayBuffer());
    const got = sha256(buf);
    if (got !== UBO_TARBALL_SHA256) { die(`tarball sha256 mismatch: ${got}`); }
    const dir = mkdtempSync(join(tmpdir(), 'ubo-'));
    const tgz = join(dir, 'ubo.tar.gz');
    const src = join(dir, 'src');
    mkdirSync(src);
    writeFileSync(tgz, buf);
    execFileSync('tar', ['xzf', tgz, '-C', src, '--strip-components=1']);
    return src;
}

function check() {
    let bad = 0;
    for (const [path, want] of [[BUNDLE_PATH, BUNDLE_SHA256], [STUBS_PATH, STUBS_SHA256]]) {
        let got;
        try { got = sha256(readFileSync(path)); } catch { got = 'missing'; }
        if (got !== want) { console.error(`stale or missing: ${path}`); bad++; }
    }
    if (bad) { die('run: node tools/build_scriptlets.mjs --update-hashes'); }
    console.log(`scriptlets bundle and stubs match uBO ${UBO_TAG}`);
    checkCoverage(readFileSync(STUBS_PATH, 'utf8'));
}

async function main() {
    const args = process.argv.slice(2);
    if (args.includes('--check')) { return check(); }
    const si = args.indexOf('--src');
    const src = si >= 0 ? resolve(args[si + 1]) : await downloadUbo();
    const { all, redirects } = await loadUbo(src);
    const { header, code, kept, skipped } = buildBundle(all, redirects, UBO_TAG);
    const text = `${header}${minify(code)}\n`;
    const stubs = buildStubs(kept, redirects, UBO_TAG);
    writeFileSync(BUNDLE_PATH, text);
    writeFileSync(STUBS_PATH, stubs);
    const hashes = { BUNDLE_SHA256: sha256(text), STUBS_SHA256: sha256(stubs) };
    console.log(`uBO ${UBO_TAG}: ${kept.length} scriptlets, ${skipped.length} skipped, bundle ${text.length} bytes`);
    for (const [n, why] of skipped) { console.log(`  skipped ${n}: ${why}`); }
    checkCoverage(stubs);
    if (args.includes('--update-hashes')) {
        let self = readFileSync(SELF_PATH, 'utf8');
        for (const [k, v] of Object.entries(hashes)) {
            self = self.replace(new RegExp(`const ${k} = '[0-9a-f]{64}';`), `const ${k} = '${v}';`);
        }
        writeFileSync(SELF_PATH, self);
    } else if (hashes.BUNDLE_SHA256 !== BUNDLE_SHA256 || hashes.STUBS_SHA256 !== STUBS_SHA256) {
        die('outputs differ from the recorded hashes; rerun with --update-hashes if intended');
    }
}

if (process.argv[1] && resolve(process.argv[1]) === SELF_PATH) { await main(); }
