function prostoCollapse(ask) {
    // Hides the images and frames whose request the app blocked, so the page closes up as it does with
    // uBlock Origin. Inlined into content_bootstrap.js as a function expression and called before any
    // scriptlet or page script: the natives it needs later are taken here. `ask` gets addresses, one per
    // line, and answers with one character for each, '1' for a blocked one, or with '' when blocking is
    // off for this page. A capturing load/error listener sees every element, late, lazy or changed ones
    // too, without scanning the page. The only traces are a random attribute on a hidden element and its
    // rule in an adopted stylesheet.
    var TINY_PX = 32; // a blocked image is answered with 1x1 pixel, or a list's stand-in of up to 32x32
    var MAX_BATCH = 200, DELAY_MS = 20;
    var apply = Reflect.apply, setTimer = window.setTimeout;
    var hasAttribute = Element.prototype.hasAttribute, setAttribute = Element.prototype.setAttribute;
    var removeAttribute = Element.prototype.removeAttribute, removeListener = document.removeEventListener;
    var indexOf = String.prototype.indexOf;
    var getter = function(type, name) { return Object.getOwnPropertyDescriptor(type.prototype, name).get; };
    var width = getter(HTMLImageElement, 'naturalWidth'), height = getter(HTMLImageElement, 'naturalHeight');
    var sources = {
        __proto__: null,
        img: getter(HTMLImageElement, 'currentSrc'),
        iframe: getter(HTMLIFrameElement, 'src'),
        embed: getter(HTMLEmbedElement, 'src'),
        object: getter(HTMLObjectElement, 'data')
    };
    var mark = 'a' + Math.random().toString(36).slice(2, 10);
    var sheet = new CSSStyleSheet();
    sheet.replaceSync('[' + mark + ']{display:none!important}');
    var observer = new MutationObserver(onSourceChange), observe = observer.observe;
    var watched = { attributes: true, attributeFilter: ['src', 'srcset', 'srcdoc', 'data'] };
    var queue = [], head = 0, scheduled = false;

    // The http(s) address the element loads, else ''. An address that does not parse may hold a line break.
    function address(el) {
        if (apply(hasAttribute, el, ['srcdoc'])) return '';
        var url = apply(sources[el.localName], el, []);
        return apply(indexOf, url, ['http']) === 0 && apply(indexOf, url, ['\n']) === -1 ? url : '';
    }

    function isHidden(el) { return apply(hasAttribute, el, [mark]); }

    function hide(el) {
        if (document.adoptedStyleSheets.indexOf(sheet) === -1) {
            document.adoptedStyleSheets = document.adoptedStyleSheets.concat([sheet]);
        }
        apply(setAttribute, el, [mark, '']);
        apply(observe, observer, [el, watched]);
    }

    function show(el) { apply(removeAttribute, el, [mark]); }

    // A hidden element got another address. An eager image or frame loads it while hidden and is judged
    // again then; a lazy one, an object and an embed load nothing until they are shown.
    function onSourceChange(records) {
        for (var i = 0; i < records.length; i++) {
            if (records[i].target.loading !== 'eager') show(records[i].target);
        }
    }

    function schedule() {
        if (scheduled) return;
        scheduled = true;
        setTimer(judge, DELAY_MS); // the page's own load and error handlers run first
    }

    function judge() {
        scheduled = false;
        try {
            var end = queue.length - head > MAX_BATCH ? head + MAX_BATCH : queue.length, urls = '', i;
            for (i = head; i < end; i++) urls += (i > head ? '\n' : '') + address(queue[i]);
            var answer = ask(urls);
            if (!answer) {
                queue = [];
                apply(removeListener, document, ['load', onSettled, true]);
                apply(removeListener, document, ['error', onSettled, true]);
                return;
            }
            for (i = head; i < end; i++) {
                if (answer[i - head] === '1') hide(queue[i]);
                else if (isHidden(queue[i])) show(queue[i]);
            }
            head = end;
        } catch (e) { head = queue.length; }
        if (head < queue.length) {
            schedule();
        } else {
            queue = [];
            head = 0;
        }
    }

    function onSettled(event) {
        var el = event.target;
        if (!event.isTrusted || !sources[el.localName]) return;
        try {
            if (!isHidden(el)) {
                if (event.type === 'load' && el.localName === 'img' &&
                    (apply(width, el, []) > TINY_PX || apply(height, el, []) > TINY_PX)) return;
                if (!address(el)) return;
            }
            queue[queue.length] = el;
            schedule();
        } catch (e) {}
    }

    document.addEventListener('load', onSettled, true);
    document.addEventListener('error', onSettled, true);
}
