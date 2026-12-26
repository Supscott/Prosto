package com.jestk.browser.engine.builder

import com.jestk.browser.engine.userscript.UserScriptSource
import org.json.JSONArray
import org.json.JSONObject

/**
 * One-off scripts the app evaluates to read the page and to check an answer against it. They leave
 * nothing on `window`, and they read no field values, links, script contents or body text.
 */
internal object PageScripts {
    /**
     * `isSensitivePage()`: a password or card field the user can see, in open shadow trees too. Sites keep hidden sign-in forms
     * on ordinary pages, so a hidden one counts only on a sign-in or payment path.
     */
    val SENSITIVE_PAGE = """
        function isSensitivePage() {
          var fields = [];
          (function collect(root) {
            var found = root.querySelectorAll('${UserScriptSource.SECRET_FIELDS}, input[autocomplete="one-time-code"]');
            Array.prototype.push.apply(fields, found);
            Array.prototype.forEach.call(root.querySelectorAll('*'), function (el) { if (el.shadowRoot) collect(el.shadowRoot); });
          })(document);
          if (!fields.length) return false;
          if (/(^|\/)(log-?in|sign-?in|sign_in|checkout|payments?)(\/|\.|$)/i.test(location.pathname)) return true;
          return Array.prototype.some.call(fields, function (el) {
            var box = el.getBoundingClientRect();
            return box.width > 1 && box.height > 1 && el.checkVisibility({ checkOpacity: true, checkVisibilityCSS: true });
          });
        }
    """.trimIndent()

    /** `{sensitive, tree}`; a node is `{t, i, c, r, a, x, n, k}` (see [DomOutline]). */
    val COLLECT = """
        (function () {
          $SENSITIVE_PAGE
          var skip = {SCRIPT:1, STYLE:1, NOSCRIPT:1, TEMPLATE:1, SVG:1, PATH:1, META:1, LINK:1, BR:1, IFRAME:1};
          var left = 1500;
          var labelOf = function (el) {
            var tag = el.tagName;
            var isLabelled = /^(H[1-6]|BUTTON|SUMMARY)$/.test(tag) || el.getAttribute('role') === 'button' || el.getAttribute('role') === 'tab';
            // Text the user is typing is not a label.
            var isTyped = el.isContentEditable || !!el.querySelector('textarea, [contenteditable]:not([contenteditable="false"])');
            return isLabelled && !isTyped ? (el.textContent || '').slice(0, 200) : '';
          };
          var walk = function (el, depth) {
            left--;
            var node = { t: el.tagName.toLowerCase() };
            if (el.id) node.i = el.id;
            if (el.classList.length) node.c = Array.prototype.slice.call(el.classList, 0, 6);
            var role = el.getAttribute('role'); if (role) node.r = role;
            var aria = el.getAttribute('aria-label'); if (aria) node.a = aria.slice(0, 200);
            var label = labelOf(el); if (label) node.x = label;
            var kids = [], seen = {};
            for (var child = el.firstElementChild; child && left > 0 && depth < 40; child = child.nextElementSibling) {
              if (skip[child.tagName.toUpperCase()]) continue;
              var key = child.tagName + '|' + child.className + '|' + child.getAttribute('role');
              var twin = seen[key];
              if (twin && twin.count >= 2) { twin.first.n = (twin.first.n || 1) + 1; continue; }
              var made = walk(child, depth + 1);
              if (twin) twin.count++; else seen[key] = { count: 1, first: made };
              kids.push(made);
            }
            if (kids.length) node.k = kids;
            return node;
          };
          return { sensitive: isSensitivePage(), tree: walk(document.body || document.documentElement, 0) };
        })()
    """.trimIndent()

    /**
     * For each script's [selectors], whether the page holds any of them; a script with none counts
     * as holding them. Null when the page is not the site's own content.
     */
    fun health(origin: String, selectors: List<List<String>>): String = """
        (function (origin, lists) {
          $SENSITIVE_PAGE
          if (location.origin !== origin || document.title === 'Just a moment...' || isSensitivePage()) return null;
          if (!document.body || !document.body.firstElementChild) return null;
          return lists.map(function (list) {
            return !list.length || list.some(function (s) { try { return !!document.querySelector(s); } catch (e) { return false; } });
          });
        })(${JSONObject.quote(origin)}, ${JSONArray(selectors.map { JSONArray(it) })})
    """.trimIndent()

    /** The [selectors] that match nothing on the page. */
    fun missing(selectors: List<String>): String = """
        (function (selectors) {
          return selectors.filter(function (s) { try { return !document.querySelector(s); } catch (e) { return true; } });
        })(${JSONArray(selectors)})
    """.trimIndent()

    /** The element at a point given as fractions of the visible page, with its ancestors. */
    fun pick(x: Float, y: Float): String = """
        (function (fx, fy) {
          var view = window.visualViewport;
          var px = view ? view.offsetLeft + fx * view.width : fx * window.innerWidth;
          var py = view ? view.offsetTop + fy * view.height : fy * window.innerHeight;
          var el = document.elementFromPoint(px, py);
          if (!el) return null;
          var chain = [];
          for (; el && el !== document.documentElement && chain.length < 8; el = el.parentElement) {
            var node = { t: el.tagName.toLowerCase() };
            if (el.id) node.i = el.id;
            if (el.classList.length) node.c = Array.prototype.slice.call(el.classList, 0, 6);
            var role = el.getAttribute('role'); if (role) node.r = role;
            var aria = el.getAttribute('aria-label'); if (aria) node.a = aria.slice(0, 200);
            chain.push(node);
          }
          return chain;
        })($x, $y)
    """.trimIndent()

    /**
     * Parses [css] with the engine's own parser and looks the selectors up:
     * `{rules, found}`, the number of rules it kept and whether any selector matches an element.
     */
    fun verify(css: String, selectors: List<String>): String = """
        (function (css, selectors) {
          var sheet = new CSSStyleSheet();
          try { sheet.replaceSync(css); } catch (e) { return { rules: 0, found: false }; }
          var found = selectors.some(function (s) { try { return !!document.querySelector(s); } catch (e) { return false; } });
          return { rules: sheet.cssRules.length, found: found };
        })(${JSONObject.quote(css)}, ${JSONArray(selectors)})
    """.trimIndent()
}
