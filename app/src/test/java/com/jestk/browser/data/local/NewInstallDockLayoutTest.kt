package com.jestk.browser.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.entity.SettingEntity
import com.jestk.browser.data.local.entity.SettingKeys
import com.jestk.browser.domain.model.DockLayout
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A narrow screen starts with the address bar on top, a wider one with the address in the tab (APP-647). */
@RunWith(RobolectricTestRunner::class)
class NewInstallDockLayoutTest {
    private val db = AppDatabase.createInMemory(ApplicationProvider.getApplicationContext<Context>())

    private fun seeded(smallestWidthDp: Int): List<SettingEntity> {
        AppDatabase.seedDockLayout(db.openHelper.writableDatabase, smallestWidthDp)
        return db.backupDao().settings()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun aNarrowScreenGetsTheAddressBarOnTop() {
        assertThat(seeded(411)).containsExactly(SettingEntity(SettingKeys.DOCK_LAYOUT, DockLayout.ADDRESS_TOP.name))
    }

    @Test
    fun aWiderScreenKeepsTheSettingUnset() {
        assertThat(seeded(412)).isEmpty()
    }

    @Test
    fun anUnknownWidthKeepsTheSettingUnset() {
        assertThat(seeded(0)).isEmpty()
    }
}
