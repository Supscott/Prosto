package com.jestk.browser.engine.builder

import android.content.Context

/** Builds that do not come from Google Play carry none of its libraries and prove nothing. */
@Suppress("UNUSED_PARAMETER", "RedundantSuspendModifier")
internal suspend fun appProof(context: Context, requestHash: String): String? = null
