package com.jestk.browser.engine.media

import com.jestk.browser.domain.model.TabMediaCommand
import org.json.JSONArray

/**
 * One-shot scripts behind the tab menu's mini-player. Like [MediaPageScripts] they run only on demand, define no
 * `window.*` names, replace no natives and leave nothing a page can enumerate. They only read the page
 * (`navigator.mediaSession.metadata` is read, never wrapped) or call methods of its own media elements.
 *
 * Previous/next press the site's own buttons, found by [SKIP_BUTTONS]; a site without an entry has no such buttons.
 */
internal object TabMediaScripts {
    /** Host pattern, previous selector, next selector. The first matching host wins. */
    private val SKIP_BUTTONS =
        listOf(
            Triple("(^|\\.)music\\.youtube\\.com$", ".previous-button", ".next-button"),
            Triple("(^|\\.)youtube\\.com$", ".ytp-prev-button", ".ytp-next-button"),
            Triple("(^|\\.)soundcloud\\.com$", ".skipControl__previous", ".skipControl__next"),
            Triple(
                "(^|\\.)spotify\\.com$",
                "[data-testid=\"control-button-skip-back\"]",
                "[data-testid=\"control-button-skip-forward\"]",
            ),
        )

    private val skipTable: String =
        JSONArray(SKIP_BUTTONS.map { (host, prev, next) -> JSONArray(listOf(host, prev, next)) }).toString()

    /**
     * Helpers shared by every script: `p()` picks the media element (audible and playing first, then a muted one that
     * plays, then a paused one that was started; Chrome's 5 s minimum, a live stream's duration is Infinity), `u(i)`
     * finds the usable skip button (0 previous, 1 next).
     */
    private val PRELUDE =
        "function p(){var m=document.querySelectorAll('video,audio'),a=null,b=null,c=null;" +
            "for(var i=0;i<m.length;i++){var e=m[i];if(e.ended||!(e.duration>=5))continue;" +
            "if(!e.paused){if(!e.muted&&e.volume>0){a=a||e}else{b=b||e}}else if(e.currentTime>0){c=c||e}}" +
            "return a||b||c}" +
            "function u(i){var t=$skipTable,h=location.hostname;" +
            "for(var k=0;k<t.length;k++){if(new RegExp(t[k][0]).test(h)){var s=t[k][i+1],x=document.querySelector(s);" +
            "return x&&!x.disabled&&x.getAttribute('aria-disabled')!=='true'&&x.getClientRects().length>0?x:null}}" +
            "return null}"

    /** The picked element's state as a JSON string, or null when the page has no media worth a player. */
    val STATE =
        "(function(){$PRELUDE var e=p();if(!e)return null;" +
            "var d=navigator.mediaSession,md=d&&d.metadata,ar=md&&md.artwork&&md.artwork.length?md.artwork[md.artwork.length-1].src:null;" +
            "return JSON.stringify({playing:!e.paused,muted:!!e.muted,t:e.currentTime,d:isFinite(e.duration)?e.duration:null," +
            "title:md?md.title:null,artist:md?md.artist:null,art:ar,prev:!!u(0),next:!!u(1)})})()"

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
            TabMediaCommand.Previous -> "(function(){$PRELUDE var x=u(0);if(x)x.click()})()"
            TabMediaCommand.Next -> "(function(){$PRELUDE var x=u(1);if(x)x.click()})()"
        }
}
