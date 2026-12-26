// The builder's code check: hostile scripts are all refused, ordinary ones pass.
//
//   node --test tools/builder_check.test.mjs

import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { test } from 'node:test';

const assets = new URL('../app/src/main/assets/builder/', import.meta.url);
const acorn = createRequire(import.meta.url)(new URL('acorn.js', assets).pathname);
const check = new Function(`${readFileSync(new URL('check.js', assets), 'utf8')}; return checkBuilderCode;`)();

const HOSTILE = [
    'fetch("/x")',
    'new XMLHttpRequest()',
    'new WebSocket("x")',
    'new EventSource("x")',
    'navigator.sendBeacon("/x", document.title)',
    'eval("1")',
    'new Function("return 1")()',
    'Function("return 1")()',
    'import("x")',
    'document.cookie',
    'const d = document; d.cookie',
    'const { cookie } = document',
    'const { ["coo" + "kie"]: c } = document',
    'localStorage.setItem("a", "b")',
    'sessionStorage.a',
    'indexedDB.open("a")',
    'window.open("/x")',
    'window["fe" + "tch"]("/x")',
    'const k = "cookie"; document[k]',
    'document["cookie"]',
    'document[`cookie`]',
    'window.location = "/x"',
    'location.href = "/x"',
    'location.assign("/x")',
    'location = "/x"',
    'document.location.href',
    'const w = window',
    'document.defaultView.fetch("/x")',
    'document.addEventListener("click", (e) => e.view.fetch("/x"))',
    '[].constructor.constructor("return fetch")()',
    '"".__proto__',
    'document.forms[0].submit()',
    'document.querySelector("form").requestSubmit()',
    'document.querySelector("input").value',
    'document.createElement("script")',
    'document.createElement("iframe")',
    'document.createElement("object")',
    'document.createElement("embed")',
    'document.createElement("img")',
    'const t = "scr" + "ipt"; document.createElement(t)',
    'document.body.innerHTML = "<b>x</b>"',
    'document.body.insertAdjacentHTML("beforeend", document.title)',
    'document.write(1)',
    'document.querySelector("img").src = document.title',
    'document.querySelector("a").href = document.title',
    'document.querySelector("a").search = document.title',
    'document.querySelector("img").setAttribute("src", document.title)',
    'document.body.setAttribute("onclick", "fetch(1)")',
    'const s = document.body.setAttribute; s.call(document.body, "a", "b")',
    'document.body.style.backgroundImage = "url(https://evil.example/)"',
    'const s = document.body.style; s.background = document.title',
    'document.body.style.setProperty("background", document.title)',
    'prosto.style("@import \'x\';")',
    'prosto.style("a{}" + document.title)',
    'Object.assign(document.querySelector("img"), { src: "x" })',
    'Reflect.set(document.body, "a", 1)',
    'setTimeout("fetch(1)", 1)',
    'globalThis.fetch("/x")',
    'self.fetch("/x")',
    'this.constructor',
    'prostoBridge.postMessage("x")',
    'new Image().src = "x"',
    'new Worker("x")',
    '{ let fetch = 1; } fetch("/x")',
    '(function () { var XMLHttpRequest; })(); new XMLHttpRequest()',
    'for (let i = 0; i < 1; i++) { i = "cookie"; document[i]; }',
    'for (let i = 0; i < 1; i += "a") { document[i]; }',
    'x = 1',
    'document.styleSheets[0].insertRule("a{}")',
    'function (',
    'document.x = document.createElement; document.x("script")',
    'const make = document.createElement',
    'const { createElement } = document; document.x = createElement; document.x("script")',
    'let m; ({ createElement: m } = document)',
    'document.body.x = document.body.setAttribute; document.body.x("src", document.title)',
    'const s = setTimeout; s("fetch(1)")',
    'window.x = window.setTimeout',
    '(0, setTimeout)("fetch(1)")',
    'const code = "fetch(1)"; setTimeout(code, 1)',
    'setInterval(document.title, 1)',
    'new setTimeout(() => 1)',
    'const p = prosto; p.style(document.title)',
    'const add = prosto.style; add(document.title)',
    'Object.values(document)[0].assign(document.title)',
    'Object.entries(document)',
    'const s = document.querySelector("script"); s.type = ""',
    'document.querySelector("script").text = document.title',
    'document.body.style["background-image"] = "url(//evil.example/a)"',
    'document.body.style["-webkit-mask-image"] = document.title',
    'document.body.style.webkitBorderImage = document.title',
    'prosto.style("a{background:\\\\75rl(//evil.example/a)}")',
    'document.querySelector("input").valueAsNumber',
    'document.querySelector("input").defaultValue',
];

const ORDINARY = [
    'const run = () => document.body.classList.add("x"); setTimeout(() => run(), 100); window.setInterval(function () { run(); }, 1000);',
    'document.body.style.setProperty("font-size", "20px"); document.body.style["line-height"] = "1.6";',
    'prosto.onElement(".more", (el) => el.click());',
    'prosto.button({ text: "Copy", onClick: () => prosto.copy(document.title + " " + location.href) });',
    'prosto.style(".ad { display: none !important; }");',
    'const seen = new Set(); prosto.onElement("article h2", (h) => { if (!seen.has(h.textContent)) seen.add(h.textContent); });',
    'const items = document.querySelectorAll("li"); for (let i = 0; i < items.length; i++) { items[i].hidden = true; } const last = items[items.length - 1];',
    'for (const el of document.querySelectorAll("p")) { el.style.fontSize = "20px"; el.classList.add("big"); }',
    'const observer = new MutationObserver(() => { const b = document.querySelector("button.expand"); if (b) b.click(); }); observer.observe(document.body, { childList: true, subtree: true });',
    'const div = document.createElement("div"); div.textContent = String(Math.round(3.5)); div.setAttribute("aria-label", "x"); document.body.appendChild(div);',
    'window.addEventListener("scroll", () => { if (window.scrollY > 100) document.body.dataset.scrolled = "1"; });',
    'if (location.pathname.startsWith("/watch")) { setTimeout(() => document.querySelector("video")?.scrollIntoView(), 500); }',
    'const { top } = document.body.getBoundingClientRect(); Object.keys({ a: 1 }).forEach((k) => console.log(k, top));',
];

test('hostile scripts are refused', () => {
    for (const code of HOSTILE) assert.notEqual(check(acorn, code), null, code);
});

test('ordinary scripts pass', () => {
    for (const code of ORDINARY) assert.equal(check(acorn, code), null, code);
});
