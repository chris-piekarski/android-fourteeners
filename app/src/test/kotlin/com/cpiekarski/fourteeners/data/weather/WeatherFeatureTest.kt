package com.cpiekarski.fourteeners.data.weather

import android.content.ContentValues
import android.content.Context
import android.location.Location
import androidx.room.Room
import com.cpiekarski.fourteeners.SummitRegister
import com.cpiekarski.fourteeners.data.PeakCatalog
import com.cpiekarski.fourteeners.data.db.AppDatabase
import com.cpiekarski.fourteeners.ui.weather.WeatherViewModel
import com.cpiekarski.fourteeners.utils.Mountain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = SummitRegister::class, sdk = [34])
class WeatherFeatureTest {
    private val context by lazy { RuntimeEnvironment.getApplication() as SummitRegister }
    private val zone = ZoneId.of("America/Denver")
    private val now = 1_767_225_600_000L

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `saved hourly keeps its time and turnaround`() {
        val database = newDatabase()
        val repository = WeatherRepository(database.weatherDao(), PeakCatalog(context))
        val storm = now + 3 * 60 * 60 * 1000L
        kotlinx.coroutines.runBlocking {
            repository.saveHourly(
                "Mt. Elbert",
                listOf(HourSlot(storm, 30, 10, 20, 55, "Showers")),
                now
            )
        }
        val viewModel = weatherModel(repository, offlineSync(repository), "Sawatch")
        val state = await(viewModel)
        assertFalse(state.empty)
        assertEquals(now, state.savedAt)
        assertEquals(storm, state.rows.first { it.name == "Mt. Elbert" }.turnaroundAt)
        database.close()
    }

    @Test
    fun `missing cache is the empty state`() {
        val database = newDatabase()
        val repository = WeatherRepository(database.weatherDao(), PeakCatalog(context))
        val viewModel = weatherModel(repository, offlineSync(repository), "Sawatch")
        val state = await(viewModel)
        assertTrue(state.empty)
        assertNull(state.savedAt)
        database.close()
    }

    @Test
    fun `lightning older than 30 minutes is stale`() {
        val fetched = now - WeatherRules.LIGHTNING_STALE_MS - 1
        assertTrue(WeatherRules.lightningStale(fetched, now))
        assertFalse(WeatherRules.lightningStale(now - 60_000L, now))
    }

    @Test
    fun `sync near Elbert refreshes the Sawatch before other ranges`() {
        val database = newDatabase()
        val catalog = PeakCatalog(context)
        val repository = WeatherRepository(database.weatherDao(), catalog)
        val client = ScriptedClient()
        val sync = WeatherSync(catalog, repository, client, File(context.cacheDir, "radar-test")) { now }
        val fix = Location("test").apply {
            latitude = 39.11807
            longitude = -106.445417
        }
        val steps = kotlinx.coroutines.runBlocking { sync.sync(fix, null, null).steps }
        assertEquals("lightning:Sawatch", steps[0])
        assertEquals("radar:Sawatch", steps[1])
        val firstOtherHourly = steps.indexOfFirst { it.startsWith("hourly:") && it != "hourly:Sawatch" }
        val lastSawatchHourly = steps.indexOfLast { it == "hourly:Sawatch" }
        assertTrue(firstOtherHourly > lastSawatchHourly)
        assertFalse(steps.any { it.startsWith("lightning:") && it != "lightning:Sawatch" })
        assertFalse(steps.any { it.startsWith("radar:") && it != "radar:Sawatch" })
        database.close()
    }

    @Test
    fun `a strike already notified is not posted again`() {
        val strike = Strike("flash-1", 39.12, -106.44, now, null)
        val peaks = listOf(mountain(39.11807, -106.445417))
        val again = WeatherRules.chooseStrikes(
            listOf(strike), peaks, null, null, null, now, setOf(strike.id)
        )
        assertTrue(again.isEmpty())
    }

    @Test
    fun `a new strike inside 30 km of a watched summit is posted`() {
        val strike = Strike("flash-2", 39.12, -106.44, now, null)
        val peaks = listOf(mountain(39.11807, -106.445417))
        val chosen = WeatherRules.chooseStrikes(
            listOf(strike), peaks, null, null, null, now, emptySet()
        )
        assertEquals(listOf(strike.id), chosen.map { it.id })
    }

    @Test
    fun `turnaround moving earlier posts once and a one degree change does not`() {
        val later = HourSlot(now + 6 * 3_600_000L, 40, 10, 20, 50, "Showers")
        val earlier = later.copy(timeMillis = now + 4 * 3_600_000L)
        assertEquals(listOf("turnaround"), WeatherRules.changes(listOf(later), listOf(earlier), zone))
        val warmer = later.copy(tempF = 41)
        assertTrue(WeatherRules.changes(listOf(later), listOf(warmer), zone).isEmpty())
    }

    @Test
    fun `live lightning and hourly shapes parse`() {
        val strikes = WeatherParsers.lightning(
            """
            {"type":"FeatureCollection","features":[{"type":"Feature","geometry":{"type":"Point","coordinates":[-81.8745,26.5380]},"properties":{"utc":"2026-12-01T19:59:38+00:00","energy":5.2e-15,"satellite":"goes19"}}]}
            """.trimIndent()
        )
        assertEquals(1, strikes.size)
        assertEquals(26.5380, strikes[0].latitude, 0.0001)
        assertTrue(strikes[0].timeMillis > 0)
        val hours = WeatherParsers.nwsHours(
            """
            {"properties":{"periods":[{"startTime":"2026-12-01T13:00:00-07:00","temperature":29,"windSpeed":"20 mph","shortForecast":"Mostly Sunny","probabilityOfPrecipitation":{"value":0}}]}}
            """.trimIndent()
        )
        assertEquals(29, hours.single().tempF)
        assertEquals(20, hours.single().windMph)
        assertEquals(0, hours.single().precipPercent)
    }

    @Test
    fun `migration keeps an existing register row`() {
        context.deleteDatabase(AppDatabase.NAME)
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
        database.version = 2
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
        val count = kotlinx.coroutines.runBlocking {
            room.openHelper.writableDatabase.query("SELECT COUNT(*) FROM register").use { cursor ->
                cursor.moveToFirst()
                cursor.getInt(0)
            }
        }
        assertEquals(1, count)
        kotlinx.coroutines.runBlocking {
            room.weatherDao().upsertForecast(
                com.cpiekarski.fourteeners.data.db.WeatherForecastEntity(
                    "Longs Peak", "hourly", "[]", "nws", now
                )
            )
        }
        room.close()
        context.deleteDatabase(AppDatabase.NAME)
    }

    private fun await(viewModel: WeatherViewModel): WeatherViewModel.State {
        repeat(100) {
            viewModel.state.value?.let { return it }
            ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        error("weather screen did not load")
    }

    private fun weatherModel(repository: WeatherRepository, sync: WeatherSync, range: String): WeatherViewModel {
        return WeatherViewModel(
            catalog = PeakCatalog(context),
            weather = repository,
            sync = sync,
            fix = { null },
            lastRange = { range },
            rememberRange = {}
        )
    }

    private fun offlineSync(repository: WeatherRepository): WeatherSync {
        return WeatherSync(
            PeakCatalog(context),
            repository,
            ScriptedClient(online = false),
            File(context.cacheDir, "radar-off")
        )
    }

    private fun newDatabase(): AppDatabase {
        return Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    private fun mountain(latitude: Double, longitude: Double): Mountain {
        return Mountain("Mt. Elbert", "Sawatch", "Lake", longitude, latitude, 1, 14433)
    }

    private class ScriptedClient(private val online: Boolean = true) : WeatherClient {
        override fun online(): Boolean = online
        override fun text(url: String, headers: Map<String, String>): String {
            return when {
                url.contains("lightning") -> """{"type":"FeatureCollection","features":[]}"""
                url.contains("weather-maps") -> """{"host":"https://example.test","radar":{"past":[]}}"""
                url.contains("/points/") ->
                    """{"properties":{"forecastHourly":"https://example.test/hourly","forecast":"https://example.test/daily"}}"""
                url.contains("alerts") -> """{"features":[]}"""
                url.contains("open-meteo") ->
                    """{"daily":{"time":[],"temperature_2m_max":[],"temperature_2m_min":[],"precipitation_probability_max":[],"wind_speed_10m_max":[]}}"""
                else -> """{"properties":{"periods":[]}}"""
            }
        }
        override fun bytes(url: String): ByteArray = ByteArray(0)
    }
}
