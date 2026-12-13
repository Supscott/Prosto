package com.jestk.browser.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FaviconManagerTest {

    @Test
    fun extractFallbackFaviconUrl_withValidHttpHttps_returnsTheSiteOwnReference() {
        val result1 = FaviconManager.extractFallbackFaviconUrl("https://example.com/page")
        assertThat(result1).isEqualTo("siteicon:https://example.com")

        val result2 = FaviconManager.extractFallbackFaviconUrl("http://www.sub.github.com:8080/repo")
        assertThat(result2).isEqualTo("siteicon:http://www.sub.github.com:8080")
    }

    @Test
    fun extractFallbackFaviconUrl_withBlankOrNull_returnsNull() {
        assertThat(FaviconManager.extractFallbackFaviconUrl(null)).isNull()
        assertThat(FaviconManager.extractFallbackFaviconUrl("")).isNull()
        assertThat(FaviconManager.extractFallbackFaviconUrl("   ")).isNull()
    }

    @Test
    fun extractFallbackFaviconUrl_withAboutOrFileOrDataUrl_returnsNull() {
        assertThat(FaviconManager.extractFallbackFaviconUrl("about:blank")).isNull()
        assertThat(FaviconManager.extractFallbackFaviconUrl("file:///android_asset/page.html")).isNull()
        assertThat(FaviconManager.extractFallbackFaviconUrl("data:image/png;base64,1234")).isNull()
        assertThat(FaviconManager.extractFallbackFaviconUrl("content://media/external/images")).isNull()
        assertThat(FaviconManager.extractFallbackFaviconUrl("javascript:void(0)")).isNull()
    }

    @Test
    fun extractFallbackFaviconUrl_withLocalhostOrPrivateIp_returnsNull() {
        assertThat(FaviconManager.extractFallbackFaviconUrl("http://localhost:8080")).isNull()
        assertThat(FaviconManager.extractFallbackFaviconUrl("http://127.0.0.1:3000")).isNull()
        assertThat(FaviconManager.extractFallbackFaviconUrl("http://192.168.1.1")).isNull()
        assertThat(FaviconManager.extractFallbackFaviconUrl("http://10.0.0.1/admin")).isNull()
        assertThat(FaviconManager.extractFallbackFaviconUrl("http://172.16.0.1")).isNull()
        assertThat(FaviconManager.extractFallbackFaviconUrl("http://mydev.local")).isNull()
    }

    @Test
    fun extractHost_treatsTheWhole172Dot16Slash12AsPrivate() {
        listOf("172.16.0.0", "172.17.0.1", "172.24.10.20", "172.31.255.255").forEach {
            assertThat(FaviconManager.extractHost("http://$it/")).isNull()
        }
        listOf("172.15.255.255", "172.32.0.0", "10.example.com", "8.8.8.8").forEach {
            assertThat(FaviconManager.extractHost("http://$it/")).isEqualTo(it)
        }
    }

    @Test
    fun init_readsTheFolderOnce_howeverManyIconsAreWritten() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        FaviconManager.deleteAllFavicons(context)
        val before = FaviconManager.indexPasses
        val bitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)

        repeat(3) { FaviconManager.saveFavicon(context, "tab_$it", bitmap, "https://site$it.example") }

        assertThat(FaviconManager.indexPasses - before).isEqualTo(1)
    }

    @Test
    fun saveFavicon_encodesAnUnchangedIconOnce() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        FaviconManager.deleteAllFavicons(context)
        val icon = { color: Int ->
            android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        }
        val before = FaviconManager.iconEncodes

        FaviconManager.saveFavicon(context, "tab_same", icon(android.graphics.Color.RED))
        FaviconManager.saveFavicon(context, "tab_same", icon(android.graphics.Color.RED))
        assertThat(FaviconManager.iconEncodes - before).isEqualTo(1)

        FaviconManager.saveFavicon(context, "tab_same", icon(android.graphics.Color.BLUE))
        assertThat(FaviconManager.iconEncodes - before).isEqualTo(2)

        // A deleted icon is written again.
        FaviconManager.deleteTabFavicons(context, "tab_same")
        val path = FaviconManager.saveFavicon(context, "tab_same", icon(android.graphics.Color.BLUE))
        assertThat(java.io.File(path!!).exists()).isTrue()
        assertThat(FaviconManager.iconEncodes - before).isEqualTo(3)
    }

    @Test
    fun toImageModel_handlesNullBlankLocalAndRemotePaths() {
        assertThat(FaviconManager.toImageModel(null)).isNull()
        assertThat(FaviconManager.toImageModel("")).isNull()
        assertThat(FaviconManager.toImageModel("   ")).isNull()

        val httpModel = FaviconManager.toImageModel("https://example.com/icon.png")
        assertThat(httpModel).isEqualTo("https://example.com/icon.png")

        val fileModel = FaviconManager.toImageModel("/data/user/0/favicons/fav.png")
        assertThat(fileModel).isInstanceOf(java.io.File::class.java)
        assertThat((fileModel as java.io.File).absolutePath).isEqualTo("/data/user/0/favicons/fav.png")

        val fileUriModel = FaviconManager.toImageModel("file:///data/user/0/favicons/fav.png")
        assertThat(fileUriModel).isInstanceOf(java.io.File::class.java)
        assertThat((fileUriModel as java.io.File).absolutePath).isEqualTo("/data/user/0/favicons/fav.png")

        val assetUriModel = FaviconManager.toImageModel("file:///android_asset/icons/duckduckgo.svg")
        assertThat(assetUriModel).isInstanceOf(android.net.Uri::class.java)
        assertThat((assetUriModel as android.net.Uri).toString()).isEqualTo("file:///android_asset/icons/duckduckgo.svg")

        val assetSlashModel = FaviconManager.toImageModel("/android_asset/icons/google.svg")
        assertThat(assetSlashModel).isInstanceOf(android.net.Uri::class.java)
        assertThat((assetSlashModel as android.net.Uri).toString()).isEqualTo("file:///android_asset/icons/google.svg")
    }

    @Test
    fun persistFaviconForFavorite_copiesFileToPersistentLocation() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val source = java.io.File(context.filesDir, "temp_favicon.png").apply {
            writeBytes("mock_png_data".toByteArray())
        }

        val persistentPath = FaviconManager.persistFaviconForFavorite(context, source.absolutePath)
        assertThat(persistentPath).isNotNull()

        val destFile = java.io.File(persistentPath!!)
        assertThat(destFile.exists()).isTrue()
        assertThat(destFile.name).startsWith("fav_")
        assertThat(destFile.name).endsWith(".png")
        assertThat(destFile.readText()).isEqualTo("mock_png_data")
    }

    @Test
    fun saveFavicon_keepsStablePathForTabAcrossRepeatedSaves() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val bitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)

        val path1 = FaviconManager.saveFavicon(context, "test_tab_1", bitmap)
        assertThat(path1).isNotNull()
        val file1 = java.io.File(path1!!)
        assertThat(file1.exists()).isTrue()
        assertThat(file1.name).isEqualTo("favicon_test_tab_1.png")

        // A page reports its icon repeatedly: the published path must not change, otherwise every
        // consumer reloads the icon and the dock shows a flickering favicon.
        val path2 = FaviconManager.saveFavicon(context, "test_tab_1", bitmap)
        assertThat(path2).isEqualTo(path1)
        assertThat(java.io.File(path2!!).exists()).isTrue()
    }

    @Test
    fun saveFavicon_keepsFileUntouchedWhenIconIsUnchanged() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val bitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)

        val path = FaviconManager.saveFavicon(context, "test_tab_mtime", bitmap)
        val file = java.io.File(path!!)
        val pinnedTimestamp = 1_000_000_000L
        assertThat(file.setLastModified(pinnedTimestamp)).isTrue()

        FaviconManager.saveFavicon(context, "test_tab_mtime", bitmap)

        // The modification time is part of the image loader cache key: rewriting an identical icon
        // would throw the cached bitmap away and force a reload.
        assertThat(file.lastModified()).isEqualTo(pinnedTimestamp)
    }

    @Test
    fun saveFavicon_replacesIconContentInPlaceWhenIconChanges() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val first = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.RED)
        }
        val second = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.BLUE)
        }

        val path = FaviconManager.saveFavicon(context, "test_tab_content", first)
        val file = java.io.File(path!!)
        val expectedSecond = java.io.ByteArrayOutputStream().use { out ->
            second.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }

        val updatedPath = FaviconManager.saveFavicon(context, "test_tab_content", second)

        assertThat(updatedPath).isEqualTo(path)
        assertThat(file.exists()).isTrue()
        assertThat(file.readBytes()).isEqualTo(expectedSecond)
    }

    @Test
    fun saveFavicon_removesLegacyTimestampedFilesOfSameTab() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val bitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val dir = java.io.File(context.filesDir, "favicons").apply { if (!exists()) mkdirs() }
        val legacyFile = java.io.File(dir, "favicon_test_tab_legacy_123456.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        FaviconManager.saveFavicon(context, "test_tab_legacy", bitmap)

        assertThat(legacyFile.exists()).isFalse()
    }

    @Test
    fun deleteTabFavicons_removesAllFaviconsForTab() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val bitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)

        val path = FaviconManager.saveFavicon(context, "test_tab_delete", bitmap)
        assertThat(path).isNotNull()
        val file = java.io.File(path!!)
        assertThat(file.exists()).isTrue()

        FaviconManager.deleteTabFavicons(context, "test_tab_delete")
        assertThat(file.exists()).isFalse()
    }

    @Test
    fun deleteTabFavicons_withoutContextParameter_removesFaviconsWhenInitialized() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        FaviconManager.init(context)
        val bitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)

        val path = FaviconManager.saveFavicon(context, "test_tab_no_ctx", bitmap)
        assertThat(path).isNotNull()
        val file = java.io.File(path!!)
        assertThat(file.exists()).isTrue()

        FaviconManager.deleteTabFavicons("test_tab_no_ctx")
        assertThat(file.exists()).isFalse()
    }

    @Test
    fun deleteAllFavicons_clearsEntireFaviconsDirectory() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        FaviconManager.init(context)
        val bitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)

        val path1 = FaviconManager.saveFavicon(context, "tab_1", bitmap)
        val path2 = FaviconManager.saveFavicon(context, "tab_2", bitmap)
        assertThat(java.io.File(path1!!).exists()).isTrue()
        assertThat(java.io.File(path2!!).exists()).isTrue()

        FaviconManager.deleteAllFavicons()
        assertThat(java.io.File(path1).exists()).isFalse()
        assertThat(java.io.File(path2).exists()).isFalse()
    }

    @Test
    fun extractHost_normalizesAndSanitizesProperly() {
        assertThat(FaviconManager.extractHost("https://github.com/torvalds/linux")).isEqualTo("github.com")
        assertThat(FaviconManager.extractHost("http://www.google.com/search?q=kotlin")).isEqualTo("google.com")
        assertThat(FaviconManager.extractHost("duckduckgo.com")).isEqualTo("duckduckgo.com")
        assertThat(FaviconManager.extractHost("about:blank")).isNull()
        assertThat(FaviconManager.extractHost("http://localhost:8080")).isNull()
        assertThat(FaviconManager.extractHost("http://127.0.0.1")).isNull()
        assertThat(FaviconManager.extractHost("")).isNull()
        assertThat(FaviconManager.extractHost(null)).isNull()
    }

    @Test
    fun saveFavicon_withPageUrl_persistsAndIndexesDomainFavicon() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        FaviconManager.init(context)
        val bitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)

        val tabPath = FaviconManager.saveFavicon(context, "tab_host_test", bitmap, "https://github.com/trending")
        assertThat(tabPath).isNotNull()

        val cachedByUrl = FaviconManager.getCachedFaviconForUrl("https://github.com/stars")
        assertThat(cachedByUrl).isNotNull()
        assertThat(java.io.File(cachedByUrl!!).exists()).isTrue()
        assertThat(java.io.File(cachedByUrl).name).isEqualTo("domain_github.com.png")

        val cachedByDomain = FaviconManager.getCachedFaviconForDomain("github.com")
        assertThat(cachedByDomain).isEqualTo(cachedByUrl)
    }

    @Test
    fun cacheFaviconForDomain_savesAndIndexesDomainFaviconDirectly() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        FaviconManager.init(context)
        val bitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)

        val domainPath = FaviconManager.cacheFaviconForDomain("https://en.wikipedia.org/wiki/Android", bitmap, context)
        assertThat(domainPath).isNotNull()
        assertThat(java.io.File(domainPath!!).name).isEqualTo("domain_en.wikipedia.org.png")

        val cached = FaviconManager.getCachedFaviconForUrl("https://en.wikipedia.org/wiki/Kotlin")
        assertThat(cached).isEqualTo(domainPath)
    }

    @Test
    fun init_scansExistingDomainFaviconsIntoMemoryCache() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        FaviconManager.deleteAllFavicons(context)

        val dir = java.io.File(context.filesDir, "favicons").apply { if (!exists()) mkdirs() }
        val dummyFile = java.io.File(dir, "domain_example.com.png").apply {
            writeBytes("mock_png".toByteArray())
        }

        FaviconManager.init(context)
        val cached = FaviconManager.getCachedFaviconForDomain("example.com")
        assertThat(cached).isEqualTo(dummyFile.absolutePath)
    }

    @Test
    fun deleteTabFavicons_doesNotDeleteDomainFavicons() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        FaviconManager.init(context)
        val bitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)

        val tabPath = FaviconManager.saveFavicon(context, "tab_isolate", bitmap, "https://gitlab.com/repo")
        assertThat(tabPath).isNotNull()
        assertThat(java.io.File(tabPath!!).exists()).isTrue()

        val domainPath = FaviconManager.getCachedFaviconForDomain("gitlab.com")
        assertThat(domainPath).isNotNull()
        assertThat(java.io.File(domainPath!!).exists()).isTrue()

        FaviconManager.deleteTabFavicons(context, "tab_isolate")
        assertThat(java.io.File(tabPath).exists()).isFalse()
        assertThat(java.io.File(domainPath).exists()).isTrue()
        assertThat(FaviconManager.getCachedFaviconForDomain("gitlab.com")).isEqualTo(domainPath)
    }

    @Test
    fun deleteAllFavicons_clearsDomainCacheAndFiles() = kotlinx.coroutines.test.runTest {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        FaviconManager.init(context)
        val bitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)

        FaviconManager.saveFavicon(context, "tab_purge", bitmap, "https://purge-site.com")
        assertThat(FaviconManager.getCachedFaviconForDomain("purge-site.com")).isNotNull()

        FaviconManager.deleteAllFavicons(context)
        assertThat(FaviconManager.getCachedFaviconForDomain("purge-site.com")).isNull()
    }

    @Test
    fun isLocalFaviconPath_identifiesLocalFilesAndAssetsWithoutDiskAccess() {
        assertThat(FaviconManager.isLocalFaviconPath("/data/user/0/app/files/favicons/a.png")).isTrue()
        assertThat(FaviconManager.isLocalFaviconPath("file:///data/user/0/app/files/favicons/a.png")).isTrue()
        assertThat(FaviconManager.isLocalFaviconPath("file:///android_asset/icons/google.svg")).isTrue()
        assertThat(FaviconManager.isLocalFaviconPath("/android_asset/icons/google.svg")).isTrue()
        assertThat(FaviconManager.isLocalFaviconPath("https://example.com/icon.png")).isFalse()
        assertThat(FaviconManager.isLocalFaviconPath(null)).isFalse()
        assertThat(FaviconManager.isLocalFaviconPath("")).isFalse()
    }

    // --- Typed favicon model (TYPE-03) ---

    @Test
    fun toFaviconImageModel_mapsEverySourceToATypedVariant() {
        assertThat(FaviconManager.toFaviconImageModel(null)).isNull()
        assertThat(FaviconManager.toFaviconImageModel("")).isNull()
        assertThat(FaviconManager.toFaviconImageModel("   ")).isNull()

        val asset = FaviconManager.toFaviconImageModel("file:///android_asset/icons/duckduckgo.svg")
        assertThat(asset).isInstanceOf(FaviconImageModel.Asset::class.java)
        assertThat((asset as FaviconImageModel.Asset).uri.toString())
            .isEqualTo("file:///android_asset/icons/duckduckgo.svg")

        val singleSlashAsset = FaviconManager.toFaviconImageModel("file:/android_asset/icons/duckduckgo.svg")
        assertThat(singleSlashAsset).isInstanceOf(FaviconImageModel.Asset::class.java)
        assertThat((singleSlashAsset as FaviconImageModel.Asset).uri.toString())
            .isEqualTo("file:/android_asset/icons/duckduckgo.svg")

        val assetFromPath = FaviconManager.toFaviconImageModel("/android_asset/icons/google.svg")
        assertThat(assetFromPath).isInstanceOf(FaviconImageModel.Asset::class.java)
        assertThat((assetFromPath as FaviconImageModel.Asset).uri.toString())
            .isEqualTo("file:///android_asset/icons/google.svg")

        val localFile = FaviconManager.toFaviconImageModel("/data/user/0/favicons/fav.png")
        assertThat(localFile).isInstanceOf(FaviconImageModel.LocalFile::class.java)
        assertThat((localFile as FaviconImageModel.LocalFile).file.absolutePath)
            .isEqualTo("/data/user/0/favicons/fav.png")

        val localFileFromUri = FaviconManager.toFaviconImageModel("file:///data/user/0/favicons/fav.png")
        assertThat(localFileFromUri).isInstanceOf(FaviconImageModel.LocalFile::class.java)
        assertThat((localFileFromUri as FaviconImageModel.LocalFile).file.absolutePath)
            .isEqualTo("/data/user/0/favicons/fav.png")

        val remote = FaviconManager.toFaviconImageModel("https://example.com/icon.png")
        assertThat(remote).isInstanceOf(FaviconImageModel.Remote::class.java)
        assertThat((remote as FaviconImageModel.Remote).url).isEqualTo("https://example.com/icon.png")
    }

    @Test
    fun toImageModelForCoil_keepsTheRuntimeTypesExpectedByTheImageLoader() {
        assertThat(FaviconManager.toImageModelForCoil(null)).isNull()
        assertThat(FaviconManager.toImageModelForCoil("   ")).isNull()

        assertThat(FaviconManager.toImageModelForCoil("https://example.com/icon.png"))
            .isEqualTo("https://example.com/icon.png")

        val fileModel = FaviconManager.toImageModelForCoil("/data/user/0/favicons/fav.png")
        assertThat(fileModel).isInstanceOf(java.io.File::class.java)
        assertThat((fileModel as java.io.File).absolutePath).isEqualTo("/data/user/0/favicons/fav.png")

        val uriModel = FaviconManager.toImageModelForCoil("file:///android_asset/icons/google.svg")
        assertThat(uriModel).isInstanceOf(android.net.Uri::class.java)
        assertThat((uriModel as android.net.Uri).toString())
            .isEqualTo("file:///android_asset/icons/google.svg")
    }

    @Test
    fun toImageModel_staysCompatibleWithTheLegacyCallSites() {
        // The legacy entry point must keep returning exactly what it returned before, so the
        // existing UI call sites keep working unchanged.
        assertThat(FaviconManager.toImageModel(null)).isNull()
        assertThat(FaviconManager.toImageModel("   ")).isNull()
        assertThat(FaviconManager.toImageModel("https://example.com/icon.png"))
            .isEqualTo("https://example.com/icon.png")

        val legacyFile = FaviconManager.toImageModel("/data/user/0/favicons/fav.png")
        assertThat(legacyFile).isInstanceOf(java.io.File::class.java)
        assertThat((legacyFile as java.io.File).absolutePath).isEqualTo("/data/user/0/favicons/fav.png")

        val legacyAsset = FaviconManager.toImageModel("/android_asset/icons/google.svg")
        assertThat(legacyAsset).isInstanceOf(android.net.Uri::class.java)
        assertThat((legacyAsset as android.net.Uri).toString())
            .isEqualTo("file:///android_asset/icons/google.svg")
    }

    @Test
    fun toCoilModel_mapsTheTypedVariantsBackToTheLoaderValues() {
        val asset = FaviconManager.toFaviconImageModel("file:///android_asset/icons/google.svg")
        assertThat(asset!!.toCoilModel()).isInstanceOf(android.net.Uri::class.java)
        assertThat((asset.toCoilModel() as android.net.Uri).toString())
            .isEqualTo("file:///android_asset/icons/google.svg")

        val localFile = FaviconManager.toFaviconImageModel("/data/user/0/favicons/fav.png")
        assertThat(localFile!!.toCoilModel()).isInstanceOf(java.io.File::class.java)
        assertThat((localFile.toCoilModel() as java.io.File).absolutePath)
            .isEqualTo("/data/user/0/favicons/fav.png")

        val remote = FaviconManager.toFaviconImageModel("https://example.com/icon.png")
        assertThat(remote!!.toCoilModel()).isEqualTo("https://example.com/icon.png")
    }
}

