// A copy of app/src/main/assets/builder/check.js with an export, kept equal by handler_test.ts.
// The check of a generated script, on its syntax tree. Everything is refused unless listed: free
// names, computed keys and the sinks that could send data or run other code. It runs in a blank
// WebView of the app's own, never in the site's page. `checkBuilderCode` returns null or a problem.
function checkBuilderCode(acorn, code) {
  'use strict';
  var set = function (words) { return new Set(words.split(' ')); };
  var GLOBALS = set('prosto document window location Math JSON Number String Boolean Array Object Date RegExp Map Set ' +
    'WeakMap WeakSet Promise MutationObserver IntersectionObserver ResizeObserver Event MouseEvent KeyboardEvent ' +
    'PointerEvent Node Element HTMLElement NodeFilter parseInt parseFloat isNaN isFinite undefined NaN Infinity console ' +
    'setTimeout setInterval clearTimeout clearInterval requestAnimationFrame cancelAnimationFrame queueMicrotask ' +
    'getComputedStyle encodeURIComponent decodeURIComponent');
  var WINDOW = set('innerWidth innerHeight scrollX scrollY pageXOffset pageYOffset scrollTo scrollBy addEventListener ' +
    'removeEventListener getComputedStyle setTimeout setInterval clearTimeout clearInterval requestAnimationFrame matchMedia');
  var LOCATION = set('href pathname search hash host hostname origin protocol');
  // Not values or entries: of `document` they hand out its location.
  var OBJECT = set('keys fromEntries');
  // Checked by their arguments, so they may only be called where they are named: a stored one is not checked.
  var DIRECT = set('createElement setAttribute toggleAttribute setProperty setTimeout setInterval');
  var TIMER = /^set(Timeout|Interval)$/;
  var BANNED = set('cookie localStorage sessionStorage indexedDB caches open submit requestSubmit defaultView constructor ' +
    'prototype __proto__ __defineGetter__ __defineSetter__ __lookupGetter__ __lookupSetter__ contentWindow contentDocument ' +
    'view parent frames opener self globalThis window location navigator fetch XMLHttpRequest WebSocket EventSource ' +
    'sendBeacon postMessage eval Function value elements files innerHTML outerHTML insertAdjacentHTML write writeln ' +
    'execCommand setHTML setHTMLUnsafe parseHTMLUnsafe createContextualFragment parseFromString importNode adoptNode ' +
    'valueAsNumber valueAsDate defaultValue createElementNS createAttribute setAttributeNode setAttributeNodeNS setAttributeNS attributes insertRule addRule ' +
    'replaceSync adoptedStyleSheets styleSheets sheet attributeStyleMap call apply bind prostoBridge');
  var UNWRITABLE = set('src srcset href action formAction srcdoc data poster ping code codeBase search pathname host ' +
    'hostname protocol port hash username password type text');
  // Style properties that can load an address: only a fixed text may be written to them.
  var LOADING = set('style cssText background backgroundImage borderImage borderImageSource listStyle listStyleImage ' +
    'cursor content mask maskImage webkitMask webkitMaskImage shapeOutside offsetPath filter backdropFilter clipPath ' +
    'fill stroke marker markerStart markerMid markerEnd');
  var TAGS = set('div span button p ul ol li h1 h2 h3 h4 h5 h6 b i strong em small section label br hr');
  var ATTRIBUTE = /^(aria-[a-z]+|data-[a-z0-9-]+|title|role|class|id|tabindex|hidden|open|dir|lang)$/;
  var ADDRESS = /url\s*\(|@import|image-set|javascript:|data:text|https?:|^\s*\/\//i;

  function fail(node, message) {
    var line = code.slice(0, node.start).split('\n').length;
    throw new Error('line ' + line + ': ' + message);
  }

  // Backslashes spell `url(` past the pattern.
  function isAddress(text) { return ADDRESS.test(text) || text.indexOf('\\') >= 0; }

  function isCalled(node, parent) { return !!parent && parent.type === 'CallExpression' && parent.callee === node; }

  function fixedText(node) {
    if (!node) return null;
    if (node.type === 'Literal' && (typeof node.value === 'string' || typeof node.value === 'number')) return String(node.value);
    if (node.type === 'TemplateLiteral' && node.expressions.length === 0) return node.quasis[0].value.cooked;
    return null;
  }

  function names(pattern, out) {
    if (!pattern) return out;
    if (pattern.type === 'Identifier') out.push(pattern.name);
    else if (pattern.type === 'ObjectPattern') pattern.properties.forEach(function (p) { names(p.value || p.argument, out); });
    else if (pattern.type === 'ArrayPattern') pattern.elements.forEach(function (e) { names(e, out); });
    else if (pattern.type === 'RestElement') names(pattern.argument, out);
    else if (pattern.type === 'AssignmentPattern') names(pattern.left, out);
    return out;
  }

  function children(node) {
    var out = [];
    Object.keys(node).forEach(function (key) {
      var value = node[key];
      (Array.isArray(value) ? value : [value]).forEach(function (child) {
        if (child && typeof child.type === 'string') out.push(child);
      });
    });
    return out;
  }

  var isFunction = function (node) { return /Function/.test(node.type) && node.body !== undefined; };

  // `var` and function names belong to the whole function.
  function hoisted(node, scope) {
    children(node).forEach(function (child) {
      if (child.type === 'VariableDeclaration' && child.kind === 'var') {
        child.declarations.forEach(function (d) { names(d.id, []).forEach(function (n) { scope.names.add(n); }); });
      }
      if (!isFunction(child)) hoisted(child, scope);
    });
  }

  function declareBlock(statements, scope) {
    statements.forEach(function (s) {
      if (s.type === 'VariableDeclaration') s.declarations.forEach(function (d) { names(d.id, []).forEach(function (n) { scope.names.add(n); }); });
      if ((s.type === 'FunctionDeclaration' || s.type === 'ClassDeclaration') && s.id) scope.names.add(s.id.name);
    });
  }

  function declared(scope, name) {
    for (; scope; scope = scope.up) if (scope.names.has(name)) return scope;
    return null;
  }

  function isNumber(node, scope) {
    if (node.type === 'Literal') return typeof node.value === 'number';
    if (node.type === 'Identifier') { var owner = declared(scope, node.name); return !!owner && !!owner.counters && owner.counters.has(node.name); }
    if (node.type === 'UnaryExpression') return node.operator === '-' || node.operator === '+';
    if (node.type === 'BinaryExpression') {
      if (/^(-|\*|\/|%)$/.test(node.operator)) return true;
      return node.operator === '+' && isNumber(node.left, scope) && isNumber(node.right, scope);
    }
    return node.type === 'MemberExpression' && !node.computed && node.property.name === 'length';
  }

  /** The property a member or pattern key names, or null for a number index. */
  function keyOf(node, key, computed, scope) {
    if (!computed) return key.type === 'PrivateIdentifier' ? null : key.type === 'Identifier' ? key.name : String(key.value);
    var text = fixedText(key);
    if (text !== null) return text;
    if (!isNumber(key, scope)) fail(node, 'a computed key must be a number or a for-loop counter; use dot access, a Map or for...of');
    return null;
  }

  // A for-loop counter that starts at a number and only moves by numbers.
  function counters(node) {
    var found = new Set();
    if (node.init && node.init.type === 'VariableDeclaration') {
      node.init.declarations.forEach(function (d) {
        if (d.id.type === 'Identifier' && d.init && (typeof d.init.value === 'number' || (d.init.type === 'MemberExpression' && d.init.property.name === 'length') || d.init.type === 'BinaryExpression')) found.add(d.id.name);
      });
    }
    var written = function (n) {
      if (n.type === 'AssignmentExpression') names(n.left, []).forEach(function (name) { if (!(/^(\+=|-=)$/.test(n.operator) && typeof n.right.value === 'number')) found.delete(name); });
      children(n).forEach(written);
    };
    written(node.body);
    if (node.update) written(node.update);
    return found;
  }

  function checkWrite(target, operator, value, scope) {
    if (target.type === 'Identifier') {
      if (!declared(scope, target.name)) fail(target, 'assignment to ' + target.name + ', which the script did not declare');
      var owner = declared(scope, target.name);
      if (owner.counters && owner.counters.has(target.name) && !/^(\+=|-=|\+\+|--)$/.test(operator)) fail(target, 'a loop counter may not be reassigned');
      return;
    }
    if (target.type !== 'MemberExpression') return;
    var name = keyOf(target, target.property, target.computed, scope);
    if (name === null) return;
    if (UNWRITABLE.has(name)) fail(target, 'writing .' + name + ' is not allowed');
    // A style answers to `background-image` and `-webkit-mask` too.
    var camel = name.replace(/^-/, '').replace(/-([a-z])/g, function (_, c) { return c.toUpperCase(); });
    var bare = camel.replace(/^webkit([A-Z])/i, function (_, c) { return c.toLowerCase(); });
    if (LOADING.has(camel) || LOADING.has(bare)) {
      var text = fixedText(value);
      if (operator !== '=' || text === null || isAddress(text)) fail(target, '.' + name + ' may only be set to a fixed text without addresses');
    }
  }

  function checkCall(node, scope) {
    var callee = node.callee.type === 'ChainExpression' ? node.callee.expression : node.callee;
    var args = node.arguments;
    var method = callee.type === 'MemberExpression' ? keyOf(callee, callee.property, callee.computed, scope) : null;
    var plain = callee.type === 'Identifier' ? callee.name : method;
    if (TIMER.test(plain || '') && args[0] && !/^(Arrow)?FunctionExpression$/.test(args[0].type)) fail(node, plain + ' takes an inline function, such as () => run()');
    if (method === 'createElement' && !TAGS.has(String(fixedText(args[0])).toLowerCase())) fail(node, 'createElement takes one of: ' + Array.from(TAGS).join(', '));
    if (method === 'setAttribute' || method === 'toggleAttribute') {
      var attribute = String(fixedText(args[0])).toLowerCase();
      var isStyle = attribute === 'style' && args[1] && fixedText(args[1]) !== null && !isAddress(fixedText(args[1]));
      if (!ATTRIBUTE.test(attribute) && !isStyle) fail(node, method + ' is not allowed for this attribute');
    }
    var isStyleCall = method === 'style' && callee.object.type === 'Identifier' && callee.object.name === 'prosto';
    if (method === 'setProperty' || isStyleCall) {
      args.forEach(function (a) { var t = fixedText(a); if (t === null || isAddress(t)) fail(node, method + ' takes fixed texts without addresses'); });
    }
  }

  function member(node, scope, parent) {
    var object = node.object;
    var name = keyOf(node, node.property, node.computed, scope);
    var root = object.type === 'Identifier' && !declared(scope, object.name) ? object.name : null;
    if ((DIRECT.has(name) || root === 'prosto') && !isCalled(node, parent)) fail(node, name + ' may only be called directly');
    if (root === 'prosto') return;
    if (root === 'window') { if (!WINDOW.has(name)) fail(node, 'window.' + name + ' is not allowed'); return; }
    if (root === 'location') { if (!LOCATION.has(name)) fail(node, 'location.' + name + ' is not allowed'); return; }
    if (root === 'Object') { if (!OBJECT.has(name)) fail(node, 'Object.' + name + ' is not allowed'); return; }
    if (name !== null && BANNED.has(name)) fail(node, '.' + name + ' is not allowed');
    walk(object, scope, node);
    if (node.computed) walk(node.property, scope, node);
  }

  function walk(node, scope, parent) {
    if (!node) return;
    switch (node.type) {
      case 'Identifier': {
        if (declared(scope, node.name)) return;
        if (!GLOBALS.has(node.name)) fail(node, node.name + ' is not allowed');
        if (/^(window|location|Object|prosto)$/.test(node.name)) fail(node, node.name + ' may only be used to read its properties');
        if (TIMER.test(node.name) && !isCalled(node, parent)) fail(node, node.name + ' may only be called directly');
        return;
      }
      case 'ImportExpression': case 'ImportDeclaration': case 'MetaProperty': case 'WithStatement': case 'DebuggerStatement':
        fail(node, node.type + ' is not allowed');
        return;
      case 'Literal':
        if (typeof node.value === 'string' && ADDRESS.test(node.value)) fail(node, 'addresses are not allowed in texts');
        return;
      case 'TemplateElement':
        if (ADDRESS.test(node.value.cooked || '')) fail(node, 'addresses are not allowed in texts');
        return;
      case 'MemberExpression':
        member(node, scope, parent);
        return;
      case 'AssignmentExpression':
        checkWrite(node.left, node.operator, node.right, scope);
        if (node.left.type !== 'Identifier') walk(node.left, scope, node);
        walk(node.right, scope, node);
        return;
      case 'UpdateExpression':
        checkWrite(node.argument, node.operator, null, scope);
        walk(node.argument, scope, node);
        return;
      case 'UnaryExpression':
        if (node.operator === 'delete' && node.argument.type === 'MemberExpression') checkWrite(node.argument, 'delete', null, scope);
        walk(node.argument, scope, node);
        return;
      case 'CallExpression': case 'NewExpression':
        checkCall(node, scope);
        break;
      case 'Property': case 'PropertyDefinition': case 'MethodDefinition':
        if (parent && parent.type === 'ObjectPattern') {
          var read = keyOf(node, node.key, node.computed, scope);
          if (read !== null && (BANNED.has(read) || DIRECT.has(read))) fail(node, '.' + read + ' is not allowed');
        }
        if (node.computed) walk(node.key, scope, node);
        walk(node.value, scope, node);
        return;
      case 'LabeledStatement': walk(node.body, scope, node); return;
      case 'BreakStatement': case 'ContinueStatement': return;
      default: break;
    }
    var inner = scope;
    if (isFunction(node)) {
      inner = { up: scope, names: new Set(['arguments']) };
      if (node.id) inner.names.add(node.id.name);
      node.params.forEach(function (p) { names(p, []).forEach(function (n) { inner.names.add(n); }); });
      hoisted(node, inner);
    } else if (node.type === 'BlockStatement' || node.type === 'StaticBlock') {
      inner = { up: scope, names: new Set() };
      declareBlock(node.body, inner);
    } else if (node.type === 'SwitchStatement') {
      inner = { up: scope, names: new Set() };
      node.cases.forEach(function (c) { declareBlock(c.consequent, inner); });
    } else if (node.type === 'CatchClause') {
      inner = { up: scope, names: new Set(names(node.param, [])) };
    } else if (/^For/.test(node.type)) {
      inner = { up: scope, names: new Set() };
      var head = node.init || node.left;
      if (head && head.type === 'VariableDeclaration') declareBlock([head], inner);
      if (node.type === 'ForStatement') inner.counters = counters(node);
      else if (head.type !== 'VariableDeclaration') checkWrite(head, '=', null, inner);
    } else if (node.type === 'ClassExpression' && node.id) {
      inner = { up: scope, names: new Set([node.id.name]) };
    }
    children(node).forEach(function (child) {
      // Declared names are not uses.
      if (child === node.id && child.type === 'Identifier') return;
      walk(child, inner, node);
    });
  }

  try {
    var tree = acorn.parse(code, { ecmaVersion: 2022, sourceType: 'script', allowReturnOutsideFunction: true });
    var top = { up: null, names: new Set() };
    hoisted(tree, top);
    declareBlock(tree.body, top);
    tree.body.forEach(function (statement) { walk(statement, top, tree); });
    return null;
  } catch (e) {
    return String(e.message || e).slice(0, 300);
  }
}
export { checkBuilderCode };
