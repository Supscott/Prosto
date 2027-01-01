// Lets a pinch zoom a page whose viewport forbids it. Registered at document start only while the user
// has the switch on; it adds no globals and replaces nothing.
(function() {
    if (window.top !== window) return;
    var host = location.hostname;
    if (/(^|\.)(challenges\.cloudflare\.com|cloudflarecaptcha\.com)$/.test(host)) return;

    var allow = function(meta) {
        var content = meta.getAttribute('content') || '';
        var kept = content.split(/[,;]/).map(function(part) { return part.trim(); }).filter(function(part) {
            return part && !/^(user-scalable|maximum-scale)\s*(=|$)/i.test(part);
        });
        var open = kept.concat('user-scalable=yes', 'maximum-scale=10').join(', ');
        if (open !== content) meta.setAttribute('content', open);
    };
    var apply = function() {
        // Cloudflare serves its interstitial on the protected site's own address.
        if (window._cf_chl_opt || document.title === 'Just a moment...') return;
        var metas = document.querySelectorAll('meta[name="viewport" i]');
        for (var i = 0; i < metas.length; i++) allow(metas[i]);
    };

    var observer = new MutationObserver(apply);
    observer.observe(document, { childList: true, subtree: true });
    var narrow = function() {
        apply();
        observer.disconnect();
        // A page may put its viewport back later; that happens in the head.
        if (document.head) {
            observer.observe(document.head, { childList: true, subtree: true, attributes: true, attributeFilter: ['content'] });
        }
    };
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', narrow);
    else narrow();
})();
