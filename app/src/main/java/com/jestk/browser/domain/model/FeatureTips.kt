package com.jestk.browser.domain.model

/** A feature Home can point out. Tips are offered in this order; the names are stored, so do not rename them. */
enum class FeatureTip {
    WORKSPACES,
    MINI_PLAYER,
    DOCK,
    TAB_PREVIEWS,
    WALLPAPERS,
    SITE_SHORTCUTS,
    OWN_FILTERS,
}

/** At most one new tip a day, and each tip once. */
data class FeatureTips(
    /** Never to be offered again: already shown, or the feature was used. */
    val done: Set<FeatureTip> = emptySet(),
    /** The tip offered on [day], until it is answered. */
    val current: FeatureTip? = null,
    /** The epoch day a tip was last offered. */
    val day: Long? = null,
) {
    /** The tip Home shows on [today]; a feature that [isUsed] already needs none. */
    fun due(today: Long, isUsed: (FeatureTip) -> Boolean): FeatureTip? =
        if (day == today) {
            current?.takeUnless(isUsed)
        } else {
            FeatureTip.entries.firstOrNull { it !in done && !isUsed(it) }
        }

    fun shown(tip: FeatureTip, today: Long): FeatureTips = FeatureTips(done = done + tip, current = tip, day = today)

    /** Closed or tried: the next one waits for another day. */
    fun answered(tip: FeatureTip): FeatureTips = if (current == tip) copy(current = null) else this

    fun used(tip: FeatureTip): FeatureTips = answered(tip).copy(done = done + tip)

    fun encode(): String = "${current?.name.orEmpty()}|${day ?: ""}|${done.joinToString(",") { it.name }}"

    companion object {
        fun parse(stored: String?): FeatureTips {
            val parts = stored?.split('|')?.takeIf { it.size == 3 } ?: return FeatureTips()
            fun tip(name: String) = FeatureTip.entries.firstOrNull { it.name == name }
            return FeatureTips(
                done = parts[2].split(',').mapNotNull(::tip).toSet(),
                current = tip(parts[0]),
                day = parts[1].toLongOrNull(),
            )
        }
    }
}
