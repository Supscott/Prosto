package com.jestk.browser.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * PRO-444: version 16 adds the per-workspace switches. The version 15 database is built from the
 * exported `15.json` schema, then opened through Room so that its schema validation runs after the
 * migration.
 */
@RunWith(RobolectricTestRunner::class)
class AppDatabaseMigration15To16Test {

    private lateinit var context: Context
    private lateinit var dbFile: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("test_migration_15_16.db")
        dbFile.delete()
    }

    @After
    fun tearDown() {
        dbFile.delete()
    }

    private fun createV15Database(): SupportSQLiteDatabase {
        val schema = JSONObject(File("schemas/com.jestk.browser.data.local.AppDatabase/15.json").readText())
            .getJSONObject("database")
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.name)
            .callback(object : SupportSQLiteOpenHelper.Callback(15) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    val entities = schema.getJSONArray("entities")
                    for (i in 0 until entities.length()) {
                        val entity = entities.getJSONObject(i)
                        val table = entity.getString("tableName")
                        db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                        val indices = entity.getJSONArray("indices")
                        for (j in 0 until indices.length()) {
                            db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                        }
                    }
                    val setupQueries = schema.getJSONArray("setupQueries")
                    for (i in 0 until setupQueries.length()) db.execSQL(setupQueries.getString(i))
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()
        return FrameworkSQLiteOpenHelperFactory().create(configuration).writableDatabase
    }

    @Test
    fun migration15To16_givesExistingWorkspacesJavaScriptOnAndDesktopOff() {
        val v15 = createV15Database()
        v15.execSQL(
            "INSERT INTO workspaces (id, name, color, position, profileName, createdAt) " +
                "VALUES ('ws-old', 'Old', 7, 3, 'ws-old', 1000)"
        )
        v15.close()

        val room = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.name)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            // Opening runs the migration and then Room's schema validation; a mismatch throws here.
            val db = room.openHelper.writableDatabase

            assertThat(db.version).isEqualTo(AppDatabase.VERSION)
            db.query("SELECT name, javaScriptEnabled, desktopUserAgent FROM workspaces WHERE id = 'ws-old'").use {
                assertThat(it.moveToFirst()).isTrue()
                assertThat(it.getString(0)).isEqualTo("Old")
                assertThat(it.getInt(1)).isEqualTo(1)
                assertThat(it.getInt(2)).isEqualTo(0)
            }
        } finally {
            room.close()
        }
    }
}
