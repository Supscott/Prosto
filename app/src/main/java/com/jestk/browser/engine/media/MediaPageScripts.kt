package com.jestk.browser.engine.media

/**
 * One-shot scripts for background playback. They run only on demand, define no `window.*` names
 * and leave nothing a page can enumerate behind.
 */
internal object MediaPageScripts {
    /** Chrome's rule: audible and at least 5 s long; a live stream's duration is Infinity. */
    private fun audible(ignoreMute: Boolean) =
        "function a(e){return ${if (ignoreMute) "" else "!e.muted&&"}e.volume>0&&e.duration>=5}"

    private fun scan(ignoreMute: Boolean) =
        audible(ignoreMute) +
            "var m=document.querySelectorAll('video,audio'),p=false,h=false;" +
            "for(var i=0;i<m.length;i++){var e=m[i];if(e.ended||!a(e))continue;" +
            "if(!e.paused){p=true}else if(e.currentTime>0){h=true}}"

    private fun probe(ignoreMute: Boolean) = "(function(){${scan(ignoreMute)} return p?'playing':h?'paused':'none'})()"

    /** Reports `playing`, `paused` or `none` without touching the page. */
    val PROBE = probe(ignoreMute = false)

    /** As [PROBE], but media the tab menu muted still counts: muting a tab silences it, it does not stop it. */
    val PROBE_IGNORING_MUTE = probe(ignoreMute = true)

    const val PAUSE =
        "(function(){var m=document.querySelectorAll('video,audio');" +
            "for(var i=0;i<m.length;i++){if(!m[i].paused)m[i].pause()}})()"

    val PLAY =
        "(function(){${audible(ignoreMute = false)} var m=document.querySelectorAll('video,audio');" +
            "for(var i=0;i<m.length;i++){var e=m[i];if(e.paused&&!e.ended&&e.currentTime>0&&a(e)){e.play();return}}})()"
}
