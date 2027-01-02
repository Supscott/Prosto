package com.jestk.browser.data.mapper

import com.jestk.browser.data.local.entity.FavoriteEntity
import com.jestk.browser.data.local.entity.HistoryEntity
import com.jestk.browser.data.local.entity.SettingEntity
import com.jestk.browser.data.local.entity.SettingKeys
import com.jestk.browser.data.local.entity.TabEntity
import com.jestk.browser.data.local.entity.TabFolderEntity
import com.jestk.browser.data.local.entity.WorkspaceEntity
import com.jestk.browser.domain.model.ClearOnExit
import com.jestk.browser.domain.model.FeatureTips
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.domain.model.HintSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockOptions
import com.jestk.browser.domain.model.PageTextZoom
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.HistoryItem
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.SearchSuggestionsMode
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.TabSwitchAnimation
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.WebPrefs
import com.jestk.browser.domain.model.Workspace

fun TabEntity.toDomain(): Tab =
    Tab(
        id = id,
        url = url,
        title = title,
        lastActiveTimestamp = lastActiveTimestamp,
        snapshotPath = snapshotPath,
        position = position,
        faviconUrl = faviconUrl,
        themeColor = themeColor,
        isIncognito = isIncognito,
        isActive = isActive,
        canGoBack = canGoBack,
        canGoForward = canGoForward,
        folderId = folderId,
        workspaceId = workspaceId,
        javaScriptOverride = javaScriptOverride,
        desktopUaOverride = desktopUaOverride,
    )

fun Tab.toEntity(): TabEntity =
    TabEntity(
        id = id,
        url = url,
        title = title,
        lastActiveTimestamp = lastActiveTimestamp,
        snapshotPath = snapshotPath,
        position = position,
        faviconUrl = faviconUrl,
        themeColor = themeColor,
        isIncognito = isIncognito,
        isActive = isActive,
        canGoBack = canGoBack,
        canGoForward = canGoForward,
        folderId = folderId,
        workspaceId = workspaceId,
        javaScriptOverride = javaScriptOverride,
        desktopUaOverride = desktopUaOverride,
    )

fun TabFolderEntity.toDomain(): TabFolder =
    TabFolder(
        id = id,
        title = title,
        color = color,
        isCollapsed = isCollapsed,
        position = position,
        createdAt = createdAt,
        workspaceId = workspaceId,
    )

fun TabFolder.toEntity(): TabFolderEntity =
    TabFolderEntity(
        id = id,
        title = title,
        color = color,
        isCollapsed = isCollapsed,
        position = position,
        createdAt = createdAt,
        workspaceId = workspaceId,
    )

fun HistoryEntity.toDomain(): HistoryItem =
    HistoryItem(
        id = id,
        url = url,
        title = title,
        timestamp = timestamp,
        visitCount = visitCount,
        faviconUrl = faviconUrl,
        workspaceId = workspaceId,
    )

fun HistoryItem.toEntity(): HistoryEntity =
    HistoryEntity(
        id = id,
        url = url,
        title = title,
        timestamp = timestamp,
        visitCount = visitCount,
        faviconUrl = faviconUrl,
        workspaceId = workspaceId,
    )

fun WorkspaceEntity.toDomain(): Workspace =
    Workspace(
        id = id,
        name = name,
        color = color,
        position = position,
        profileName = profileName,
        createdAt = createdAt,
        webPrefs = WebPrefs(javaScript = javaScriptEnabled, desktopUa = desktopUserAgent),
        wallpapers = wallpapers.lines().filter { it.isNotBlank() },
        wallpaperCursor = wallpaperCursor,
    )

fun Workspace.toEntity(): WorkspaceEntity =
    WorkspaceEntity(
        id = id,
        name = name,
        color = color,
        position = position,
        profileName = profileName,
        createdAt = createdAt,
        javaScriptEnabled = webPrefs.javaScript,
        desktopUserAgent = webPrefs.desktopUa,
        wallpapers = wallpapers.joinToString("\n"),
        wallpaperCursor = wallpaperCursor,
    )

fun FavoriteEntity.toDomain(): FavoriteItem =
    FavoriteItem(
        id = id,
        title = title,
        url = url,
        position = position,
        iconUrl = iconUrl,
        createdAt = createdAt,
        workspaceId = workspaceId,
    )

fun FavoriteItem.toEntity(): FavoriteEntity =
    FavoriteEntity(
        id = id,
        url = url,
        title = title,
        position = position,
        iconUrl = iconUrl,
        createdAt = createdAt,
        workspaceId = workspaceId,
    )

fun List<SettingEntity>.toBrowserSettings(): BrowserSettings {
    val map = associate { it.key to it.value }
    val themeMode =
        map[SettingKeys.THEME_MODE]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
        } ?: ThemeMode.SYSTEM

    val searchEngine =
        map[SettingKeys.SEARCH_ENGINE]?.let { raw ->
            runCatching { SearchEngine.valueOf(raw) }.getOrDefault(SearchEngine.DUCKDUCKGO)
        } ?: SearchEngine.DUCKDUCKGO

    val isAdBlockerEnabled = map[SettingKeys.AD_BLOCKER_ENABLED]?.toBooleanStrictOrNull() ?: true
    val isAdRedirectProtectionEnabled = map[SettingKeys.AD_REDIRECT_PROTECTION_ENABLED]?.toBooleanStrictOrNull() ?: true
    val autoConsentEnabled = map[SettingKeys.AUTO_CONSENT_ENABLED]?.toBooleanStrictOrNull() ?: true
    val isCleanYouTubePlayerEnabled = map[SettingKeys.CLEAN_YOUTUBE_PLAYER_ENABLED]?.toBooleanStrictOrNull() ?: false
    val isTrackingProtectionEnabled = map[SettingKeys.TRACKING_PROTECTION_ENABLED]?.toBooleanStrictOrNull() ?: true
    val isOpenInAppsEnabled = map[SettingKeys.OPEN_IN_APPS_ENABLED]?.toBooleanStrictOrNull() ?: true
    val isVibrationEnabled = map[SettingKeys.VIBRATION_ENABLED]?.toBooleanStrictOrNull() ?: true
    val isGrayUnloadedTabsEnabled = map[SettingKeys.GRAY_UNLOADED_TABS_ENABLED]?.toBooleanStrictOrNull() ?: true
    val feedbackPromptState =
        map[SettingKeys.FEEDBACK_PROMPT_STATE]?.let { raw ->
            runCatching { com.jestk.browser.domain.model.FeedbackPromptState.valueOf(raw) }
                .getOrDefault(com.jestk.browser.domain.model.FeedbackPromptState.VISIBLE)
        } ?: com.jestk.browser.domain.model.FeedbackPromptState.VISIBLE
    val feedbackPromptSnoozedUntil = map[SettingKeys.FEEDBACK_PROMPT_SNOOZED_UNTIL]?.toLongOrNull() ?: 0L
    val isHomePrivacyCardEnabled = map[SettingKeys.HOME_PRIVACY_CARD_ENABLED]?.toBooleanStrictOrNull() ?: true
    val isHomeSearchFieldEnabled = map[SettingKeys.HOME_SEARCH_FIELD_ENABLED]?.toBooleanStrictOrNull() ?: true
    val isTutorialCompleted = map[SettingKeys.TUTORIAL_COMPLETED]?.toBooleanStrictOrNull() ?: false
    val isBackgroundPlaybackEnabled = map[SettingKeys.BACKGROUND_PLAYBACK_ENABLED]?.toBooleanStrictOrNull() ?: true
    val isAskBeforeDownloadEnabled = map[SettingKeys.ASK_BEFORE_DOWNLOAD_ENABLED]?.toBooleanStrictOrNull() ?: true
    val festiveThemeChoice = map[SettingKeys.FESTIVE_THEME_ENABLED]?.toBooleanStrictOrNull()

    val hiddenEngines =
        map[SettingKeys.HIDDEN_SEARCH_PAGE_ENGINES]
            ?.takeIf { it.isNotBlank() }
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet() ?: emptySet()

    return BrowserSettings(
        openInAppExcludedSites = parseSiteSet(map[SettingKeys.OPEN_IN_APP_EXCLUDED_SITES]),
        isSiteDarkeningEnabled = map[SettingKeys.SITE_DARKENING_ENABLED]?.toBooleanStrictOrNull() ?: true,
        darkeningOffSites = parseSiteSet(map[SettingKeys.DARKENING_OFF_SITES]),
        isForceZoomEnabled = map[SettingKeys.FORCE_ZOOM]?.toBooleanStrictOrNull() ?: false,
        clearOnExit = ClearOnExit(
            siteData = map[SettingKeys.CLEAR_SITE_DATA_ON_EXIT]?.toBooleanStrictOrNull() ?: false,
            history = map[SettingKeys.CLEAR_HISTORY_ON_EXIT]?.toBooleanStrictOrNull() ?: false,
        ),
        openInAppDismissCounts = parseSiteCounts(map[SettingKeys.OPEN_IN_APP_DISMISS_COUNTS]),
        themeMode = themeMode,
        searchEngine = searchEngine,
        isAdBlockerEnabled = isAdBlockerEnabled,
        isAdRedirectProtectionEnabled = isAdRedirectProtectionEnabled,
        autoConsentEnabled = autoConsentEnabled,
        isCleanYouTubePlayerEnabled = isCleanYouTubePlayerEnabled,
        isTrackingProtectionEnabled = isTrackingProtectionEnabled,
        hiddenSearchPageEngineIds = hiddenEngines,
        isOpenInAppsEnabled = isOpenInAppsEnabled,
        isVibrationEnabled = isVibrationEnabled,
        isGrayUnloadedTabsEnabled = isGrayUnloadedTabsEnabled,
        feedbackPromptState = feedbackPromptState,
        feedbackPromptSnoozedUntil = feedbackPromptSnoozedUntil,
        isHomePrivacyCardEnabled = isHomePrivacyCardEnabled,
        isHomeSearchFieldEnabled = isHomeSearchFieldEnabled,
        isTutorialCompleted = isTutorialCompleted,
        isBackgroundPlaybackEnabled = isBackgroundPlaybackEnabled,
        isAskBeforeDownloadEnabled = isAskBeforeDownloadEnabled,
        festiveThemeChoice = festiveThemeChoice,
        dockLayout = DockLayout.entries.firstOrNull { it.name == map[SettingKeys.DOCK_LAYOUT] } ?: DockLayout.TAB_PILL,
        tabSwitchAnimation =
            TabSwitchAnimation.entries.firstOrNull { it.name == map[SettingKeys.TAB_SWITCH_ANIMATION] }
                ?: TabSwitchAnimation.NONE,
        dockOptions =
            DockOptions(
                showSearchButton = map[SettingKeys.DOCK_SEARCH_BUTTON_ENABLED]?.toBooleanStrictOrNull() ?: true,
                showCloseButton = map[SettingKeys.DOCK_CLOSE_BUTTON_ENABLED]?.toBooleanStrictOrNull() ?: true,
                showAddress = map[SettingKeys.DOCK_ADDRESS_ENABLED]?.toBooleanStrictOrNull() ?: false,
                showPreviews = map[SettingKeys.DOCK_PREVIEWS_ENABLED]?.toBooleanStrictOrNull() ?: false,
                showTabsButton = map[SettingKeys.DOCK_TABS_BUTTON_ENABLED]?.toBooleanStrictOrNull() ?: false,
            ),
        pageTextZoom = PageTextZoom.parse(map[SettingKeys.PAGE_TEXT_ZOOM]),
        dockSwipeCount = map[SettingKeys.DOCK_SWIPE_COUNT]?.toIntOrNull() ?: 0,
        homeDownloadId = map[SettingKeys.HOME_DOWNLOAD_ID]?.toLongOrNull(),
        seenVersion = map[SettingKeys.SEEN_VERSION],
        featureTips = FeatureTips.parse(map[SettingKeys.FEATURE_TIPS]),
        searchSuggestions = SearchSuggestionsMode.entries.firstOrNull { it.name == map[SettingKeys.SEARCH_SUGGESTIONS] }
            ?: SearchSuggestionsMode.ASK,
        hints =
            HintSettings(
                isEnabled = map[SettingKeys.HINTS_ENABLED]?.toBooleanStrictOrNull() ?: true,
                off =
                    map[SettingKeys.HIDDEN_HINTS].orEmpty().split(",")
                        .mapNotNull { name -> Hint.entries.firstOrNull { it.name == name } }
                        .toSet(),
            ),
        isLoaded = true,
    )
}

fun com.jestk.browser.data.local.entity.DownloadEntity.toDomain(): com.jestk.browser.domain.model.DownloadItem =
    com.jestk.browser.domain.model.DownloadItem(
        id = id,
        url = url,
        fileName = fileName,
        filePath = filePath,
        mimeType = mimeType,
        contentLength = contentLength,
        timestamp = timestamp,
        downloadId = downloadId,
        status =
            runCatching {
                com.jestk.browser.domain.model.DownloadStatus
                    .valueOf(status)
            }.getOrDefault(com.jestk.browser.domain.model.DownloadStatus.COMPLETED),
        bytesDownloaded = bytesDownloaded,
        totalBytes = if (totalBytes > 0L) totalBytes else contentLength,
        errorMessage = errorMessage,
        etag = etag,
        referer = referer,
        userAgent = userAgent,
        profileName = profileName,
    )

fun com.jestk.browser.domain.model.DownloadItem.toEntity(): com.jestk.browser.data.local.entity.DownloadEntity =
    com.jestk.browser.data.local.entity.DownloadEntity(
        id = id,
        url = url,
        fileName = fileName,
        filePath = filePath,
        mimeType = mimeType,
        contentLength = contentLength,
        timestamp = timestamp,
        downloadId = downloadId,
        status = status.name,
        bytesDownloaded = bytesDownloaded,
        totalBytes = totalBytes,
        errorMessage = errorMessage,
        etag = etag,
        referer = referer,
        userAgent = userAgent,
        profileName = profileName,
    )

fun com.jestk.browser.data.local.entity.SearchEngineEntity.toDomain(): com.jestk.browser.domain.model.SearchEngine =
    com.jestk.browser.domain.model.SearchEngine(
        id = id,
        displayName = displayName,
        searchUrlTemplate = searchUrlTemplate,
        iconUrl = iconUrl,
        shortcut = shortcut,
        orderPosition = orderPosition,
        isBuiltIn = isBuiltIn,
    )

fun com.jestk.browser.domain.model.SearchEngine.toEntity(): com.jestk.browser.data.local.entity.SearchEngineEntity =
    com.jestk.browser.data.local.entity.SearchEngineEntity(
        id = id,
        displayName = displayName,
        searchUrlTemplate = searchUrlTemplate,
        iconUrl = iconUrl,
        shortcut = shortcut,
        orderPosition = orderPosition,
        isBuiltIn = isBuiltIn,
    )
