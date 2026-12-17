package com.jestk.browser.engine.media

import com.jestk.browser.domain.model.TabMediaCommand
import org.json.JSONArray
import org.json.JSONObject

/**
 * One-shot scripts behind the tab menu's mini-player. Like [MediaPageScripts] they run only on demand, define no
 * `window.*` names, replace no natives and leave nothing a page can enumerate. They only read the page or call
 * methods of its own media elements and buttons.
 *
 * Android WebView has no `navigator.mediaSession`, so the track data and the previous/next buttons come from the
 * site's own page: [SITES] lists, per site, the selectors of its buttons and of the title, artist and artwork. A site
 * without an entry has no track buttons and takes its title from the tab.
 */
internal object TabMediaScripts {
    /**
     * A site of [SITES]: [host] is a regex for `location.hostname`. [previous] and [next] hold selectors tried in
     * order (`css@n` takes the n-th match, 0 by default; a button is usable when shown and not disabled), the rest
     * is where the page shows the track ([artist] is cut at the first " • ").
     */
    private class Site(
        val host: String,
        val previous: List<String>,
        val next: List<String>,
        val title: String? = null,
        val artist: String? = null,
        val artwork: String? = null,
    )

    private val SITES =
        listOf(
            // The mobile page has a big control row in the player page and only a mini bar (play, next) elsewhere.
            Site(
                host = "(^|\\.)music\\.youtube\\.com$",
                previous = listOf("ytmusic-player-controls .previous-button", "ytmusic-player-bar .previous-button"),
                next = listOf("ytmusic-player-controls .next-button", "ytmusic-player-bar .next-button"),
                title = "ytmusic-player-bar .title",
                artist = "ytmusic-player-bar .byline",
                artwork = "ytmusic-player-bar img",
            ),
            // The mobile player builds its controls after the first tap on the video; prev and next are the two of this class.
            Site(
                host = "(^|\\.)youtube\\.com$",
                previous = listOf(".ytp-prev-button", "button.player-middle-controls-prev-next-button@0"),
                next = listOf(".ytp-next-button", "button.player-middle-controls-prev-next-button@1"),
            ),
            Site("(^|\\.)soundcloud\\.com$", listOf(".skipControl__previous"), listOf(".skipControl__next")),
            Site(
                "(^|\\.)spotify\\.com$",
                listOf("[data-testid='control-button-skip-back']"),
                listOf("[data-testid='control-button-skip-forward']"),
            ),
        )

    /**
     * Labels of the skip buttons of a site without an entry in [SITES]. A bare "Next" is left out on purpose: carousels
     * and result pages use it too, so the label has to name a track, song, video or episode (or start with "skip to").
     */
    private const val GENERIC_PREVIOUS =
        "/^skip to prev(ious)?( (track|song|video|episode))?$|^prev(ious)? (track|song|video|episode)\\b|^предыдущ\\S* (трек|песня|видео|композиция|эпизод)/i"
    private const val GENERIC_NEXT =
        "/^skip to next( (track|song|video|episode))?$|^next (track|song|video|episode)\\b|^следующ\\S* (трек|песня|видео|композиция|эпизод)/i"

    private val siteTable: String =
        JSONArray(
            SITES.map { site ->
                JSONObject()
                    .put("h", site.host)
                    .put("p", JSONArray(site.previous))
                    .put("n", JSONArray(site.next))
                    .apply {
                        site.title?.let { put("t", it) }
                        site.artist?.let { put("a", it) }
                        site.artwork?.let { put("i", it) }
                    }
            },
        ).toString()

    /**
     * Helpers shared by every script: `p()` picks the media element (audible and playing first, then a muted one that
     * plays, then a paused one that was started; Chrome's 5 s minimum, a live stream's duration is Infinity), `s()`
     * the [SITES] entry of this page, `u(i)` its usable skip button (0 previous, 1 next), `d(k)` a text or image
     * source the site shows (`t` title, `a` artist, `i` artwork).
     */
    private val PRELUDE =
        "function p(){var m=document.querySelectorAll('video,audio'),a=null,b=null,c=null;" +
            "for(var i=0;i<m.length;i++){var e=m[i];if(e.ended||!(e.duration>=5))continue;" +
            "if(!e.paused){if(!e.muted&&e.volume>0){a=a||e}else{b=b||e}}else if(e.currentTime>0){c=c||e}}" +
            "return a||b||c}" +
            "function s(){var t=$siteTable,h=location.hostname;for(var k=0;k<t.length;k++){if(new RegExp(t[k].h).test(h))return t[k]}return null}" +
            "function k(x){return x&&x.getClientRects().length>0&&!x.disabled&&!x.hasAttribute('disabled')" +
            "&&x.getAttribute('aria-disabled')!=='true'&&!/disabled/i.test(x.className)}" +
            "function u(i){var o=s(),l=o?(i?o.n:o.p):[];" +
            "for(var j=0;j<l.length;j++){var q=l[j].split('@'),x=document.querySelectorAll(q[0])[+q[1]||0];if(k(x))return x}" +
            "var r=i?$GENERIC_NEXT:$GENERIC_PREVIOUS,b=document.querySelectorAll('button[aria-label],[role=button][aria-label],button[title]');" +
            "for(j=0;j<b.length;j++){if(r.test(b[j].getAttribute('aria-label')||b[j].title)&&k(b[j]))return b[j]}return null}" +
            "function d(k){var o=s(),q=o&&o[k],x=q&&document.querySelector(q);if(!x)return null;" +
            "return k==='i'?x.currentSrc||x.src||null:(x.textContent||'').trim().split(' \u2022 ')[0]||null}"

    /** The picked element's state as a JSON string, or null when the page has no media worth a player. */
    val STATE =
        "(function(){$PRELUDE var e=p();if(!e)return null;" +
            "var ms=navigator.mediaSession,md=ms&&ms.metadata,ar=md&&md.artwork&&md.artwork.length?md.artwork[md.artwork.length-1].src:null;" +
            "return JSON.stringify({playing:!e.paused,muted:!!e.muted,t:e.currentTime,d:isFinite(e.duration)?e.duration:null," +
            "title:md?md.title:d('t'),artist:md?md.artist:d('a'),art:ar||d('i'),prev:!!u(0),next:!!u(1)})})()"

    fun command(command: TabMediaCommand): String? =
        when (command) {
            is TabMediaCommand.SetPlaying ->
                if (command.playing) {
                    "(function(){$PRELUDE var e=p();if(e){var r=e.play();if(r&&r.catch)r.catch(function(){})}})()"
                } else {
                    "(function(){$PRELUDE var e=p();if(e)e.pause()})()"
                }
            is TabMediaCommand.SeekTo ->
                command.seconds.takeIf { it.isFinite() && it >= 0 }?.let {
                    "(function(){$PRELUDE var e=p();if(e&&isFinite(e.duration))e.currentTime=Math.min($it,e.duration)})()"
                }
            is TabMediaCommand.SetMuted ->
                "(function(){var m=document.querySelectorAll('video,audio');" +
                    "for(var i=0;i<m.length;i++){m[i].muted=${command.muted}}})()"
            TabMediaCommand.Previous -> "(function(){$PRELUDE var x=u(0);if(x)(x.querySelector('button')||x).click()})()"
            TabMediaCommand.Next -> "(function(){$PRELUDE var x=u(1);if(x)(x.querySelector('button')||x).click()})()"
        }
}
