// Run with: node --test tools/js_minify.test.mjs
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { dirname, join } from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';
import vm from 'node:vm';

const MINIFIER = join(dirname(fileURLToPath(import.meta.url)), 'js_minify.mjs');

const minify = (code) => execFileSync(process.execPath, ['--expose-internals', MINIFIER], { input: code, encoding: 'utf8', stdio: 'pipe' });

/** The value of the function expression `code`, before and after; both must agree. */
function same(code, expected) {
    const text = minify(code);
    const [before, after] = [code, text].map((source) => vm.runInNewContext(`(${source.trim().replace(/;$/, '')})()`));
    assert.equal(JSON.stringify(before), JSON.stringify(expected), code);
    assert.equal(JSON.stringify(after), JSON.stringify(expected), text);
    return text;
}

test('comments and indentation go, strings, templates and regexes stay', () => {
    const text = same(`(function () {
        // a line comment
        const url = 'http://a//b'; /* a block */
        const template = \`  two  // spaces \${ url /* gone */ + "/*kept*/" }
          kept indentation\`;
        const regex = /[/*"']  \\/\\/x/g;
        return [url, template, regex.source, 6 / 2 / 1];
    })`, ['http://a//b', '  two  // spaces http://a//b/*kept*/\n          kept indentation', '[/*"\']  \\/\\/x', 3]);
    assert.ok(!text.includes('comment') && !text.includes('gone') && !text.includes('block */'), text);
});

test('operators and words never run together, line breaks still end statements', () => {
    same(`(function () {
        let count = 1, other = 2
        const sum = count + +other, difference = count - -other
        let result = count
        ++other
        const found = /a/ in { '/a/': 1 }
        return [sum, difference, result, other, found, typeof count, void 0 === undefined]
    })`, [3, 3, 1, 3, true, 'number', true]);
});

test('shorthand properties and destructuring keep their keys', () => {
    same(`(function () {
        const first = 1, second = { deep: 3, list: [4, 5] };
        const { deep, list: [head, ...tail], missing = first } = second;
        const make = ({ deep: renamed, extra = renamed } = {}, ...rest) => ({ renamed, extra, rest });
        return { first, deep, head, tail, missing, made: make({ deep }, 7), second: second.list.length };
    })`, { first: 1, deep: 3, head: 4, tail: [5], missing: 1, made: { renamed: 3, extra: 3, rest: [7] }, second: 2 });
});

test('a variable never hides another one or a global', () => {
    same(`(function () {
        const outer = 'outer', a = 'a';
        var hoisted = 'before';
        function inner(value, b) { { let outer = value; var late = outer + a; } hoisted = late; return [outer, b, typeof c, late]; }
        const list = [];
        for (let i = 0; i < 2; i++) { list.push(() => i); }
        for (const outer of ['x']) { list.push(() => outer); }
        try { throw 'thrown'; } catch (error) { list.push(() => error); }
        switch (a) { case 'a': { let outer = 'case'; list.push(() => outer); } }
        return [inner('v', 'b'), hoisted, list.map((f) => f()), outer];
    })`, [['outer', 'b', 'undefined', 'va'], 'va', [0, 1, 'x', 'thrown', 'case'], 'outer']);
    same('(function () { function f(x, y = () => x) { var x; x = 2; return [x, y()]; } return f(1); })', [2, 1]);
});

test('names of functions and classes stay, a page can see them', () => {
    const text = same(`(function () {
        function declared(longParameter) { return longParameter; }
        class Named { #secret = 1; read() { return this.#secret; } }
        const arrow = () => 1, expression = function () {}, plain = declared('v');
        let assigned; assigned = () => 2;
        if (plain) { function inBlock() {} }
        return [declared.name, Named.name, arrow.name, expression.name, assigned.name, inBlock.name, new Named().read(), plain];
    })`, ['declared', 'Named', 'arrow', 'expression', 'assigned', 'inBlock', 1, 'v']);
    assert.ok(!text.includes('longParameter') && !text.includes('plain'), text);
});

test('code whose names cannot be followed is refused', () => {
    for (const code of ['(function (a) { return eval("a"); })', '(function (a) { with (a) { return b; } })',
        '(function () { try {} catch (e) { var e = 1; } })']) {
        assert.throws(() => minify(code), code);
    }
});
