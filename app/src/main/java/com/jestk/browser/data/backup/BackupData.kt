package com.jestk.browser.data.backup

import com.jestk.browser.data.local.entity.FavoriteEntity
import com.jestk.browser.data.local.entity.HistoryEntity
import com.jestk.browser.data.local.entity.SearchEngineEntity
import com.jestk.browser.data.local.entity.SettingKeys
import com.jestk.browser.data.local.entity.SiteAllowlistEntity
import com.jestk.browser.data.local.entity.TabEntity
import com.jestk.browser.data.local.entity.TabFolderEntity
import com.jestk.browser.data.local.entity.UserScriptEntity
import com.jestk.browser.data.local.entity.WorkspaceEntity
import com.jestk.browser.domain.model.ProtectionLevel

/** What an export holds, in display order; also the app's own data while the two are compared. */
internal data class BackupData(
    val workspaces: List<WorkspaceEntity> = emptyList(),
    val folders: List<TabFolderEntity> = emptyList(),
    val tabs: List<TabEntity> = emptyList(),
    val favorites: List<FavoriteEntity> = emptyList(),
    val history: List<HistoryEntity> = emptyList(),
    val searchEngines: List<SearchEngineEntity> = emptyList(),
    val allowedSites: List<SiteAllowlistEntity> = emptyList(),
    val userScripts: List<UserScriptEntity> = emptyList(),
    val settings: Map<String, String> = emptyMap(),
    val protectionLevel: ProtectionLevel? = null,
    /** The filter languages the user chose; null while the phone's own languages decide. Not in the database. */
    val filterLanguages: Set<String>? = null,
    /** The filter lists the user added by address: the choice only, the rules are downloaded again. */
    val filterLists: List<BackupFilterList> = emptyList(),
    /** The Home photos of a workspace, in order: only in a file written with them, never in the database. */
    val wallpaperImages: Map<String, List<ByteArray>> = emptyMap(),
)

internal data class BackupFilterList(val url: String, val title: String?, val isOn: Boolean)

/** The settings an export carries. A new key goes here or to [SERVICE_SETTINGS]; a test checks it. */
internal val PORTABLE_SETTINGS =
    setOf(
        SettingKeys.THEME_MODE,
        SettingKeys.SEARCH_ENGINE,
        SettingKeys.AD_BLOCKER_ENABLED,
        SettingKeys.HIDDEN_SEARCH_PAGE_ENGINES,
        SettingKeys.OPEN_IN_APPS_ENABLED,
        SettingKeys.OPEN_IN_APP_EXCLUDED_SITES,
        SettingKeys.VIBRATION_ENABLED,
        SettingKeys.GRAY_UNLOADED_TABS_ENABLED,
        SettingKeys.TRACKING_PROTECTION_ENABLED,
        SettingKeys.AD_REDIRECT_PROTECTION_ENABLED,
        SettingKeys.AUTO_CONSENT_ENABLED,
        SettingKeys.CLEAN_YOUTUBE_PLAYER_ENABLED,
        SettingKeys.HOME_PRIVACY_CARD_ENABLED,
        SettingKeys.HOME_SEARCH_FIELD_ENABLED,
        SettingKeys.BACKGROUND_PLAYBACK_ENABLED,
        SettingKeys.ASK_BEFORE_DOWNLOAD_ENABLED,
        SettingKeys.FESTIVE_THEME_ENABLED,
        SettingKeys.DOCK_LAYOUT,
        SettingKeys.TAB_SWITCH_ANIMATION,
        SettingKeys.DOCK_SEARCH_BUTTON_ENABLED,
        SettingKeys.DOCK_CLOSE_BUTTON_ENABLED,
        SettingKeys.DOCK_ADDRESS_ENABLED,
        SettingKeys.DOCK_PREVIEWS_ENABLED,
        SettingKeys.DOCK_TABS_BUTTON_ENABLED,
        SettingKeys.HINTS_ENABLED,
        SettingKeys.SEARCH_SUGGESTIONS,
        SettingKeys.HIDDEN_HINTS,
        SettingKeys.PAGE_TEXT_ZOOM,
        SettingKeys.SITE_DARKENING_ENABLED,
        SettingKeys.DARKENING_OFF_SITES,
        SettingKeys.FORCE_ZOOM,
        SettingKeys.CLEAR_SITE_DATA_ON_EXIT,
        SettingKeys.CLEAR_HISTORY_ON_EXIT,
    )

/** Counters and "already shown" marks of this install; they stay out of an export. */
internal val SERVICE_SETTINGS =
    setOf(
        SettingKeys.KEY_BLOCKED_ADS_COUNT,
        SettingKeys.KEY_BLOCKED_TRACKERS_COUNT,
        SettingKeys.OPEN_IN_APP_DISMISS_COUNTS,
        SettingKeys.CLEAN_PLAYER_FORCED_OFF_V1,
        SettingKeys.FEEDBACK_PROMPT_STATE,
        SettingKeys.FEEDBACK_PROMPT_SNOOZED_UNTIL,
        SettingKeys.TUTORIAL_COMPLETED,
        SettingKeys.DOCK_SWIPE_COUNT,
        SettingKeys.HOME_DOWNLOAD_ID,
        SettingKeys.SEEN_VERSION,
        SettingKeys.FEATURE_TIPS,
    )

/** Only web pages travel: a Home tab has nothing to restore, and other schemes are unsafe from a foreign file. */
internal fun isWebPage(url: String): Boolean =
    url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)
