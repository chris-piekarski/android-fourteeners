package com.cpiekarski.fourteeners.data

import android.content.ContentValues
import android.content.Context
import androidx.room.Room
import com.cpiekarski.fourteeners.SummitRegister
import com.cpiekarski.fourteeners.data.db.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = SummitRegister::class, sdk = [34])
class SummitRepositoryTest {
    private val context by lazy { RuntimeEnvironment.getApplication() as SummitRegister }

    @Before
    fun setUp() {
        context.deleteDatabase(AppDatabase.NAME)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(AppDatabase.NAME)
    }

    @Test
    fun `summit counts and an attempt does not`() = runBlocking {
        val catalog = PeakCatalog(context)
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repository = SummitRepository(database.summitDao(), catalog)
        val longs = catalog.peak("Longs Peak")!!
        val castle = catalog.peak("Castle Peak")!!

        assertTrue(
            repository.save(
                SummitDraft(longs, summited = true, startTime = "2026-12-01T12:00:00-0700")
            )
        )
        assertTrue(
            repository.save(
                SummitDraft(castle, summited = false, startTime = "2026-12-01T00:00:00-0700")
            )
        )

        val progress = repository.progress()
        assertEquals(1, progress.uniqueSummits)
        assertEquals(1, progress.totalSummits)
        assertEquals("Longs Peak", progress.lastSummitName)

        val records = repository.records()
        assertEquals("Castle Peak", records[0].name)
        assertFalse(records[0].summited)
        assertEquals("Longs Peak", records[1].name)
        assertTrue(records[1].summited)
        assertEquals(14255, records[1].elevationFeet)
        database.close()
    }

    @Test
    fun `unknown peak is not saved`() = runBlocking {
        val catalog = PeakCatalog(context)
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repository = SummitRepository(database.summitDao(), catalog)
        val fake = catalog.peak("Longs Peak")!!.let { real ->
            com.cpiekarski.fourteeners.utils.Mountain(
                name = "Not A Peak",
                range = real.getRange(),
                county = real.getCounty(),
                longitude = real.getLongitude(),
                latitude = real.getLatitude(),
                rank = 1,
                elevation = 1
            )
        }
        assertFalse(
            repository.save(SummitDraft(fake, summited = true, startTime = "2026-12-01T00:00:00-0700"))
        )
        database.close()
    }

    @Test
    fun `legacy sqlite database stays readable`() = runBlocking {
        val database = context.openOrCreateDatabase(AppDatabase.NAME, Context.MODE_PRIVATE, null)
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS register (
                _id INTEGER PRIMARY KEY AUTOINCREMENT,
                mnt_name TEXT,
                mnt_range TEXT,
                start_time TEXT,
                end_time TEXT,
                start_elevation INTEGER,
                end_elevation INTEGER,
                peek_elevation INTEGER,
                start_location TEXT,
                end_location TEXT,
                distance TEXT,
                summit INTEGER,
                notes TEXT,
                proof TEXT
            )
            """.trimIndent()
        )
        database.version = 1
        val values = ContentValues().apply {
            put("mnt_name", "Longs Peak")
            put("mnt_range", "Front")
            put("summit", 1)
            put("peek_elevation", 14255)
            put("start_time", "2026-12-01T06:00:00-0700")
        }
        database.insert("register", null, values)
        database.close()

        val room = AppDatabase.create(context)
        val repository = SummitRepository(room.summitDao(), PeakCatalog(context))
        val progress = repository.progress()
        assertEquals(1, progress.uniqueSummits)
        assertEquals("Longs Peak", progress.lastSummitName)
        room.close()
    }

    @Test
    fun `proof path is stored and delete removes the row`() = runBlocking {
        val catalog = PeakCatalog(context)
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repository = SummitRepository(database.summitDao(), catalog)
        val longs = catalog.peak("Longs Peak")!!
        assertTrue(
            repository.save(
                SummitDraft(
                    peak = longs,
                    summited = true,
                    startTime = "2026-12-01T12:00:00-0700",
                    proofPath = "/data/user/0/proof.jpg"
                )
            )
        )
        val saved = repository.records().single()
        assertEquals("/data/user/0/proof.jpg", repository.detail(saved.id)?.proofPath)
        repository.delete(saved.id)
        assertTrue(repository.records().isEmpty())
        assertEquals(0, repository.progress().uniqueSummits)
        database.close()
    }
}
