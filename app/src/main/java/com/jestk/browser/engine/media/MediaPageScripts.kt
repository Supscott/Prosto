package com.jestk.browser.engine.media

/**
 * One-shot scripts for background playback. They run only on demand, define no `window.*` names
 * and leave nothing a page can enumerate behind.
 */
internal object MediaPageScripts {
    /** Chrome's rule: audible and at least 5 s long; a live stream's duration is Infinity. */
    private const val AUDIBLE = "function a(e){return !e.muted&&e.volume>0&&e.duration>=5}"

    private const val SCAN =
        AUDIBLE +
            "var m=document.querySelectorAll('video,audio'),p=false,h=false;" +
            "for(var i=0;i<m.length;i++){var e=m[i];if(e.ended||!a(e))continue;" +
            "if(!e.paused){p=true}else if(e.currentTime>0){h=true}}"

    /**
     * Reports `playing`, `paused` or `none` without touching the page. A tab muted from its menu still reports
     * `playing`: [TabAudioMute] leaves the page's elements alone.
     */
    const val PROBE = "(function(){$SCAN return p?'playing':h?'paused':'none'})()"

    const val PAUSE =
        "(function(){var m=document.querySelectorAll('video,audio');" +
            "for(var i=0;i<m.length;i++){if(!m[i].paused)m[i].pause()}})()"

    const val PLAY =
        "(function(){$AUDIBLE var m=document.querySelectorAll('video,audio');" +
            "for(var i=0;i<m.length;i++){var e=m[i];if(e.paused&&!e.ended&&e.currentTime>0&&a(e)){e.play();return}}})()"
}
