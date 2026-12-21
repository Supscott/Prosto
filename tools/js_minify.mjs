// Makes a script cheaper to compile: comments and indentation out, local names short.
//
//   node --expose-internals tools/js_minify.mjs < in.js > out.js
//
// V8 reads the whole scriptlet bundle in every frame, so its length is paid for on every page. The
// parser is the acorn inside Node (hence the flag), so the repository needs no npm package.
//
// Strings, templates and regexes stay as they are. Names of functions and classes stay too, and of
// variables that hold one: pages see them in stack traces and in `.name`. The result is parsed again
// and compared with the input (`assertSame`): same tree, and every name bound to the same variable.

import { readFileSync } from 'node:fs';
import { createRequire } from 'node:module';

const RESERVED = ('await break case catch class const continue debugger default delete do else enum export extends false '
    + 'finally for function if implements import in instanceof interface let new null package private protected public '
    + 'return static super switch this throw true try typeof var void while with yield').split(' ');
const FUNCTIONS = new Set(['FunctionDeclaration', 'FunctionExpression', 'ArrowFunctionExpression']);
const FIRST = 'abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ_$';

const isNode = (value) => typeof value?.type === 'string';

const childNodes = (node) => Object.values(node).flat().filter(isNode);

class Scope {
    constructor(parent, isFunction) {
        this.parent = parent;
        this.isFunction = isFunction;
        this.bindings = new Map();
        this.children = [];
        parent?.children.push(this);
    }

    declare(name, keepName) {
        const binding = this.bindings.get(name) ?? { name, keepName: false };
        binding.keepName ||= keepName;
        this.bindings.set(name, binding);
    }

    find(name) {
        return this.bindings.get(name) ?? this.parent?.find(name);
    }
}

/** The names a declaration pattern introduces. */
function patternNames(pattern) {
    switch (pattern?.type) {
        case 'Identifier': return [pattern.name];
        case 'ObjectPattern': return pattern.properties.flatMap((p) => patternNames(p.value ?? p.argument));
        case 'ArrayPattern': return pattern.elements.flatMap(patternNames);
        case 'AssignmentPattern': return patternNames(pattern.left);
        case 'RestElement': return patternNames(pattern.argument);
        default: return [];
    }
}

/** A function or class without a name of its own takes the name of the variable it is put into. */
const takesName = (value) => (FUNCTIONS.has(value?.type) || value?.type === 'ClassExpression') && !value.id;

/** Resolves every name of the tree: `refs` is a list of [identifier node, its scope], `root` the top scope. */
function analyse(ast) {
    const root = new Scope(null, true);
    const refs = [];
    const named = [];

    const declareVariables = (node, scope) => {
        let target = scope;
        while (node.kind === 'var' && !target.isFunction) {
            const { parent } = target;
            for (const { id } of node.declarations) {
                if (patternNames(id).some((name) => target.isCatch && target.bindings.has(name))) {
                    throw new Error('a var with the name of the catch parameter around it is not supported');
                }
            }
            target = parent;
        }
        for (const { id } of node.declarations) {
            for (const name of patternNames(id)) {
                // `function f(a) { var a; }`: one variable.
                (target.parameters?.bindings.has(name) ? target.parameters : target).declare(name, false);
            }
        }
    };

    /** Declares what a statement list introduces before any of its names is resolved. */
    const hoist = (node, scope) => {
        if (node.type === 'VariableDeclaration') { declareVariables(node, scope); }
        if (node.type === 'FunctionDeclaration' || node.type === 'ClassDeclaration') {
            scope.declare(node.id.name, true);
            // Outside strict mode a function in a block also sets a `var` of its name around the block.
            if (!scope.isFunction && scope.parent) { named.push([node.id.name, scope.parent]); }
        }
    };

    const visitFunction = (node, scope) => {
        const outer = new Scope(scope, true);
        if (node.type === 'FunctionExpression' && node.id) {
            outer.declare(node.id.name, true);
        }
        const parameters = new Scope(outer, true);
        for (const param of node.params) { patternNames(param).forEach((name) => parameters.declare(name, false)); }
        if (node.type !== 'ArrowFunctionExpression') { parameters.declare('arguments', true); }
        node.params.forEach((param) => visit(param, parameters));
        const body = new Scope(parameters, true);
        body.parameters = parameters;
        if (node.body.type === 'BlockStatement') {
            node.body.body.forEach((child) => hoist(child, body));
            node.body.body.forEach((child) => visit(child, body));
        } else {
            visit(node.body, body);
        }
    };

    const visit = (node, scope) => {
        switch (node.type) {
            case 'Identifier':
                if (node.name === 'eval') { throw new Error('eval sees local names'); }
                refs.push([node, scope]);
                return;
            case 'WithStatement': throw new Error('with is not supported');
            case 'FunctionDeclaration':
                visit(node.id, scope);
                visitFunction(node, scope);
                return;
            case 'FunctionExpression':
            case 'ArrowFunctionExpression':
                visitFunction(node, scope);
                return;
            case 'ClassDeclaration':
            case 'ClassExpression': {
                const inner = new Scope(scope, false);
                if (node.id) { inner.declare(node.id.name, true); }
                if (node.superClass) { visit(node.superClass, inner); }
                visit(node.body, inner);
                return;
            }
            case 'StaticBlock': throw new Error('static blocks are not supported');
            case 'MethodDefinition':
            case 'PropertyDefinition':
            case 'Property':
                if (node.computed) { visit(node.key, scope); }
                if (node.value) { visit(node.value, scope); }
                return;
            case 'MemberExpression':
                visit(node.object, scope);
                if (node.computed) { visit(node.property, scope); }
                return;
            case 'LabeledStatement':
                visit(node.body, scope);
                return;
            case 'BreakStatement':
            case 'ContinueStatement':
            case 'MetaProperty':
                return;
            case 'VariableDeclarator':
                if (takesName(node.init)) { named.push([node.id.name, scope]); }
                break;
            case 'AssignmentExpression':
            case 'AssignmentPattern':
                if (takesName(node.right) && node.left.type === 'Identifier') { named.push([node.left.name, scope]); }
                break;
            case 'VariableDeclaration':
                // Those nested in another statement were not hoisted by it.
                declareVariables(node, scope);
                break;
            case 'BlockStatement':
            case 'ForStatement':
            case 'ForInStatement':
            case 'ForOfStatement':
            case 'SwitchStatement':
            case 'CatchClause': {
                const block = new Scope(scope, false);
                if (node.type === 'CatchClause') {
                    block.isCatch = true;
                    patternNames(node.param).forEach((name) => block.declare(name, false));
                }
                const statements = node.type === 'SwitchStatement' ? node.cases.flatMap((c) => c.consequent) : childNodes(node);
                if (node.type !== 'CatchClause') { statements.forEach((child) => hoist(child, block)); }
                childNodes(node).forEach((child) => visit(child, block));
                return;
            }
            default:
        }
        childNodes(node).forEach((child) => visit(child, scope));
    };
    ast.body.forEach((child) => hoist(child, root));
    ast.body.forEach((child) => visit(child, root));
    // Only now is every `var` known, also one declared below its use.
    for (const [name, scope] of named) {
        const binding = scope.find(name);
        if (binding) { binding.keepName = true; }
    }
    return { root, refs: refs.map(([node, scope]) => ({ node, binding: scope.find(node.name) })) };
}

function* shortNames(taken) {
    const next = FIRST + '0123456789';
    for (const a of FIRST) { if (!taken.has(a)) { yield a; } }
    for (const a of FIRST) { for (const b of next) { if (!taken.has(a + b)) { yield a + b; } } }
    throw new Error('out of names');
}

/**
 * Gives every variable a name that no variable around it, no kept name and no global used anywhere
 * has, so no name can come to mean another variable. Scopes side by side reuse the same names.
 */
function rename({ root, refs }) {
    const kept = new Set(RESERVED);
    refs.forEach(({ node, binding }) => { if (!binding || binding.keepName) { kept.add(node.name); } });
    const visit = (scope, names) => {
        const own = [...scope.bindings.values()].filter((b) => !b.keepName);
        const free = shortNames(names);
        for (const binding of own) { binding.short = free.next().value; }
        const inner = own.length ? new Set([...names, ...own.map((b) => b.short)]) : names;
        scope.children.forEach((child) => visit(child, inner));
    };
    // The top scope is the page's: its names stay.
    for (const binding of root.bindings.values()) { binding.keepName = true; kept.add(binding.name); }
    visit(root, kept);
}

/** What has to stand between two tokens that had `gap` between them. A line break stays: it may end a statement. */
function separator(before, gap, after) {
    if (gap === '' || before === '') { return ''; }
    if (/[\n\r\u2028\u2029]/.test(gap)) { return /[{([,;]$/.test(before) || /^[})\]]/.test(after) ? '' : '\n'; }
    const pair = before.at(-1) + after[0];
    return /[\w$/\u0080-\uffff][\w$.\u0080-\uffff]|\+\+|--|\/[/*]|->|<!/.test(pair) ? ' ' : '';
}

function print(code, tokens, ast, refs) {
    const names = new Map(refs.filter(({ binding }) => binding?.short).map(({ node, binding }) => [node.start, binding.short]));
    const shorthand = new Set();
    const collect = (node) => {
        if (node.type === 'Property' && node.shorthand) { shorthand.add(node.key.start); }
        childNodes(node).forEach(collect);
    };
    collect(ast);
    let out = '';
    let last = '';
    let end = 0;
    for (const token of tokens) {
        const source = code.slice(token.start, token.end);
        const short = names.get(token.start);
        const text = short === undefined ? source : (shorthand.has(token.start) ? `${source}:${short}` : short);
        const between = separator(last, code.slice(end, token.start), text);
        out += between + text;
        if (text !== '') { last = text; }
        end = token.end;
    }
    return out;
}

/** Fails unless both trees are equal but for the names of variables, and those pair up one to one. */
function assertSame(before, after) {
    const partner = [new Map(before.refs.map((r) => [r.node, r])), new Map(after.refs.map((r) => [r.node, r]))];
    const pairs = [new Map(), new Map()];
    const fail = (node) => { throw new Error(`the output differs at ${node?.type} ${node?.start}`); };
    const compare = (a, b) => {
        if (Array.isArray(a)) {
            if (!Array.isArray(b) || a.length !== b.length) { fail(a[0]); }
            a.forEach((item, i) => compare(item, b[i]));
        } else if (isNode(a)) {
            if (a.type !== b?.type) { fail(a); }
            const [refA, refB] = [partner[0].get(a), partner[1].get(b)];
            if (!refA !== !refB) { fail(a); }
            if (refA) {
                if (!refA.binding !== !refB.binding) { fail(a); }
                if (!refA.binding || refA.binding.keepName) { if (a.name !== b.name) { fail(a); } }
                if (refA.binding) {
                    if ((pairs[0].get(refA.binding) ?? refB.binding) !== refB.binding) { fail(a); }
                    if ((pairs[1].get(refB.binding) ?? refA.binding) !== refA.binding) { fail(a); }
                    pairs[0].set(refA.binding, refB.binding);
                    pairs[1].set(refB.binding, refA.binding);
                }
                return;
            }
            for (const key of Object.keys(a)) {
                if (!['start', 'end', 'shorthand'].includes(key)) { compare(a[key], b[key]); }
            }
        } else if (a instanceof RegExp || (a !== null && typeof a === 'object')) {
            if (JSON.stringify([String(a), a]) !== JSON.stringify([String(b), b])) { fail(b); }
        } else if (a !== b) {
            fail(b);
        }
    };
    compare(before.ast, after.ast);
}

export function minify(code, acorn) {
    const parse = (text, tokens) => {
        const ast = acorn.parse(text, { ecmaVersion: 'latest', sourceType: 'script', onToken: tokens });
        return { ast, ...analyse(ast) };
    };
    const tokens = [];
    const input = parse(code, tokens);
    rename(input);
    const output = print(code, tokens, input.ast, input.refs);
    assertSame(input, parse(output));
    return output;
}

if (import.meta.main ?? process.argv[1]?.endsWith('js_minify.mjs')) {
    const acorn = createRequire(import.meta.url)('internal/deps/acorn/acorn/dist/acorn');
    process.stdout.write(minify(readFileSync(0, 'utf8'), acorn));
}
