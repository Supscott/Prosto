package com.jestk.browser.engine

/** Curated tables of the domains that have a native app, and of the other names of those domains. */
internal object KnownDomainApps {

    val DOMAIN_ALIASES: Map<String, String> = mapOf(
        "vk.ru" to "vk.com",
        "m.vk.com" to "vk.com",
        "vk.me" to "vk.com",
        "redd.it" to "reddit.com",
        "old.reddit.com" to "reddit.com",
        "wb.ru" to "wildberries.ru",
        "ok.ru" to "odnoklassniki.ru",
        "fb.com" to "facebook.com",
        "fb.me" to "facebook.com",
        "t.me" to "telegram.me",
        "telegram.org" to "telegram.me",
        "x.com" to "twitter.com",
        "youtu.be" to "youtube.com",
        "m.youtube.com" to "youtube.com"
    )

    data class KnownDomainApp(
        val domain: String,
        val packageNames: List<String>,
        val displayName: String
    )

    val KNOWN_DOMAIN_APPS: Map<String, KnownDomainApp> = listOf(
        KnownDomainApp("reddit.com", listOf("com.reddit.frontpage", "ml.docilealligator.infinityforreddit", "me.ccrama.redditslide"), "Reddit"),
        KnownDomainApp("vk.com", listOf("com.vkontakte.android", "com.vk.im", "com.vk.video", "com.perm.kate_new_6"), "ВКонтакте"),
        KnownDomainApp("youtube.com", listOf("com.google.android.youtube", "com.google.android.apps.youtube.music"), "YouTube"),
        KnownDomainApp("telegram.me", listOf("org.telegram.messenger", "org.thunderdog.challegram", "org.telegram.plus"), "Telegram"),
        KnownDomainApp("instagram.com", listOf("com.instagram.android"), "Instagram"),
        KnownDomainApp("twitter.com", listOf("com.twitter.android"), "X (Twitter)"),
        KnownDomainApp("wildberries.ru", listOf("com.wildberries.ru"), "Wildberries"),
        KnownDomainApp("ozon.ru", listOf("ru.ozon.app.android"), "Ozon"),
        KnownDomainApp("avito.ru", listOf("com.avito.android"), "Авито"),
        KnownDomainApp("kinopoisk.ru", listOf("ru.kinopoisk"), "Кинопоиск"),
        KnownDomainApp("tiktok.com", listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), "TikTok"),
        KnownDomainApp("discord.com", listOf("com.discord"), "Discord"),
        KnownDomainApp("twitch.tv", listOf("tv.twitch.android.app"), "Twitch"),
        KnownDomainApp("spotify.com", listOf("com.spotify.music"), "Spotify"),
        KnownDomainApp("pinterest.com", listOf("com.pinterest"), "Pinterest"),
        KnownDomainApp("github.com", listOf("com.github.android"), "GitHub"),
        KnownDomainApp("2gis.ru", listOf("ru.dublgis.dgismobile"), "2ГИС"),
        KnownDomainApp("facebook.com", listOf("com.facebook.katana"), "Facebook")
    ).associateBy { it.domain }

    fun areDomainAliases(d1: String?, d2: String?): Boolean {
        if (d1.isNullOrBlank() || d2.isNullOrBlank()) return false
        val clean1 = d1.removePrefix("www.").lowercase()
        val clean2 = d2.removePrefix("www.").lowercase()
        if (clean1 == clean2) return true
        val canonical1 = DOMAIN_ALIASES[clean1] ?: clean1
        val canonical2 = DOMAIN_ALIASES[clean2] ?: clean2
        return canonical1 == canonical2
    }
}
