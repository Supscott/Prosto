// Runs one generated script in the `prosto_scripts` world, apart from the site's own JavaScript.
// The app calls it as runBuilderScript(id, paths, code). check.js has already refused network and
// storage calls; they are also removed here, from this world only.
function runBuilderScript(id, paths, code) {
  'use strict';
  if (window.top !== window.self) return;
  var bridge = window.prostoBridge;
  var activation = navigator.userActivation;
  var later = window.setTimeout.bind(window);
  var repeat = window.setInterval.bind(window);

  if (!window.prostoWorldHardened) {
    window.prostoWorldHardened = true;
    ['fetch', 'XMLHttpRequest', 'WebSocket', 'EventSource', 'Worker', 'SharedWorker', 'WebTransport', 'RTCPeerConnection',
      'Image', 'Audio', 'eval', 'open', 'localStorage', 'sessionStorage', 'indexedDB', 'caches'].forEach(function (name) {
      try { Object.defineProperty(window, name, { value: undefined, configurable: false, writable: false }); } catch (e) {}
    });
    try { Object.defineProperty(navigator, 'sendBeacon', { value: undefined }); } catch (e) {}
    try { Object.defineProperty(document, 'cookie', { get: function () { return ''; }, set: function () {} }); } catch (e) {}
    ['setTimeout', 'setInterval'].forEach(function (name) {
      var real = window[name].bind(window);
      window[name] = function (fn) { return typeof fn === 'function' ? real.apply(null, arguments) : 0; };
    });
    HTMLFormElement.prototype.submit = HTMLFormElement.prototype.requestSubmit = function () {};
    // Behind the check: a script or frame made in this world would still load in the page.
    var make = Document.prototype.createElement;
    var allowed = new Set('div span button p ul ol li h1 h2 h3 h4 h5 h6 b i strong em small section label br hr'.split(' '));
    Document.prototype.createElement = function (tag) {
      var name = String(tag).toLowerCase();
      return make.call(this, allowed.has(name) ? name : 'span');
    };
    Document.prototype.createElementNS = undefined;
    // An empty or data script already in the page would run once it gets text or is inserted again.
    var isScript = function (node) { return !!node && /^script$/i.test(node.nodeName); };
    var insideScript = function (node) { return isScript(node) || isScript(node && node.parentNode); };
    var bringsScript = function (node) {
      return node instanceof Node && (isScript(node) || !!(node.querySelector && node.querySelector('script')));
    };
    var refuse = function (proto, names) {
      names.split(' ').forEach(function (name) {
        var own = proto && Object.getOwnPropertyDescriptor(proto, name);
        if (!own) return;
        var real = own.set || own.value;
        var guarded = function () {
          if (insideScript(this) || Array.prototype.some.call(arguments, bringsScript)) return undefined;
          return real.apply(this, arguments);
        };
        if (own.set) own.set = guarded; else own.value = guarded;
        own.configurable = false;
        Object.defineProperty(proto, name, own);
      });
    };
    refuse(Node.prototype, 'appendChild insertBefore replaceChild textContent nodeValue normalize');
    refuse(Element.prototype, 'append prepend before after replaceWith replaceChildren insertAdjacentElement insertAdjacentText moveBefore');
    refuse(DocumentFragment.prototype, 'append prepend replaceChildren moveBefore');
    refuse(CharacterData.prototype, 'data appendData insertData replaceData before after replaceWith');
    refuse(HTMLElement.prototype, 'innerText outerText');
    refuse(HTMLScriptElement.prototype, 'text textContent innerText type');
    refuse(window.Range && Range.prototype, 'insertNode surroundContents');
    var click = HTMLElement.prototype.click;
    HTMLElement.prototype.click = function () {
      var control = this.closest('button, input');
      if (control && control.form && (control.type === 'submit' || control.type === 'image')) return;
      var link = this.closest('a[href]');
      if (link && link.origin !== location.origin) return;
      click.call(this);
    };
  }

  var found = 0, errors = [], stopped = false, pending = false;

  function post(message) {
    message.id = id;
    if (bridge) bridge.postMessage(JSON.stringify(message));
  }

  function report() {
    if (pending) return;
    pending = true;
    later(function () {
      pending = false;
      post({ type: 'report', found: found, error: errors.length ? errors[errors.length - 1].text : '' });
    }, 700);
  }

  function failed(error) {
    var now = Date.now();
    errors = errors.filter(function (e) { return now - e.at < 60000; });
    errors.push({ at: now, text: String((error && error.message) || error).slice(0, 200) });
    if (errors.length > 20) stopped = true;
    report();
  }

  // A field may appear after the script has started. Asked at most twice a second: the walk is not free.
  var checkedAt = 0, sensitive = false;
  function isPrivatePage() {
    var now = Date.now();
    if (now - checkedAt > 500) { checkedAt = now; sensitive = isSensitivePage(); }
    return sensitive;
  }

  function guard(fn) {
    return function () {
      if (stopped || isPrivatePage()) return undefined;
      try { return fn.apply(this, arguments); } catch (e) { failed(e); return undefined; }
    };
  }

  var prosto = Object.freeze({
    style: function (css) {
      var sheet = new CSSStyleSheet();
      sheet.replaceSync(String(css));
      document.adoptedStyleSheets = [].concat(Array.from(document.adoptedStyleSheets), sheet);
    },
    onElement: function (selector, fn) {
      var seen = new WeakSet(), queued = false, call = guard(fn);
      var scan = function () {
        queued = false;
        if (stopped || isPrivatePage()) return;
        document.querySelectorAll(selector).forEach(function (el) {
          if (seen.has(el)) return;
          seen.add(el);
          found++;
          call(el);
          report();
        });
      };
      scan();
      new MutationObserver(function () {
        if (!queued) { queued = true; later(scan, 100); }
      }).observe(document.documentElement, { childList: true, subtree: true });
    },
    onNavigate: function (fn) {
      var last = location.href, call = guard(fn);
      repeat(function () {
        if (location.href !== last) { last = location.href; call(last); }
      }, 500);
    },
    button: function (options) {
      var tray = document.getElementById('prosto-buttons');
      if (!tray) {
        tray = document.createElement('div');
        tray.id = 'prosto-buttons';
        tray.style.cssText = 'position:fixed;right:12px;bottom:96px;z-index:2147483647;display:flex;flex-direction:column;gap:8px;align-items:flex-end';
        document.documentElement.appendChild(tray);
      }
      var button = document.createElement('button');
      button.type = 'button';
      button.textContent = String(options.text).slice(0, 40);
      button.style.cssText = 'all:initial;font:600 14px system-ui,sans-serif;color:#fff;background:#1f1f1f;border:1px solid #777;border-radius:999px;padding:12px 18px;box-shadow:0 4px 14px rgba(0,0,0,.3);cursor:pointer';
      button.addEventListener('click', guard(options.onClick));
      tray.appendChild(button);
      return button;
    },
    copy: function (text) {
      // Only right after the user's own touch.
      if (activation && activation.isActive) post({ type: 'copy', text: String(text).slice(0, 10000) });
    },
  });

  window.addEventListener('error', function (event) { if (event.message) failed(event.message); });

  var started = false;
  var start = function () {
    if (started || document.title === 'Just a moment...' || isSensitivePage()) return;
    if (!paths.some(function (p) { return new RegExp(p).test(location.pathname); })) return;
    started = true;
    guard(code)(prosto);
    report();
  };
  start();
  if (!started) repeat(start, 700);
}
