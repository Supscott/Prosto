package com.jestk.browser.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.repository.WorkspaceRepositoryImpl
import com.jestk.browser.domain.model.Workspace
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FreshInstallWorkspaceColorTest {

    @Test
    fun newInstall_startsWithTheWallpaperColour() = runTest {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        // What the database's onCreate callback and the first start do.
        AppDatabase.seedDefaultWorkspaces(db.openHelper.writableDatabase)
        val repository = WorkspaceRepositoryImpl(db.workspaceDao(), StandardTestDispatcher(testScheduler))
        repository.ensureDefaultWorkspaces()

        val personal = repository.getWorkspaceById(Workspace.DEFAULT_PERSONAL_ID)
        assertThat(personal?.color).isEqualTo(Workspace.WALLPAPER_COLOR)
        db.close()
    }
}
