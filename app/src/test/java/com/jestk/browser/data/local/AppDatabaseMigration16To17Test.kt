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

/** PRO-417: version 17 stores the request headers of a download. */
@RunWith(RobolectricTestRunner::class)
class AppDatabaseMigration16To17Test {

    private lateinit var context: Context
    private lateinit var dbFile: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("test_migration_16_17.db")
        dbFile.delete()
    }

    @After
    fun tearDown() {
        dbFile.delete()
    }

    private fun createV16Database(): SupportSQLiteDatabase {
        val schema = JSONObject(File("schemas/com.jestk.browser.data.local.AppDatabase/16.json").readText())
            .getJSONObject("database")
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.name)
            .callback(object : SupportSQLiteOpenHelper.Callback(16) {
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
    fun migration16To17_keepsDownloadsWithoutHeaders() {
        val v16 = createV16Database()
        v16.execSQL(
            "INSERT INTO downloads (id, url, fileName, filePath, mimeType, contentLength, timestamp, downloadId, status, " +
                "bytesDownloaded, totalBytes) VALUES (1, 'https://a/b', 'b', '/b', NULL, 5, 1000, -1, 'PAUSED', 2, 5)"
        )
        v16.close()

        val room = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.name)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            // Opening runs the migration and then Room's schema validation; a mismatch throws here.
            val db = room.openHelper.writableDatabase

            assertThat(db.version).isEqualTo(AppDatabase.VERSION)
            db.query("SELECT fileName, referer, userAgent FROM downloads WHERE id = 1").use {
                assertThat(it.moveToFirst()).isTrue()
                assertThat(it.getString(0)).isEqualTo("b")
                assertThat(it.isNull(1)).isTrue()
                assertThat(it.isNull(2)).isTrue()
            }
        } finally {
            room.close()
        }
    }
}
