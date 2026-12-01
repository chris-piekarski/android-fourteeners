package com.cpiekarski.fourteeners.ui

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.cpiekarski.fourteeners.SummitRegister
import com.cpiekarski.fourteeners.data.HikeLocation
import com.cpiekarski.fourteeners.data.PeakCatalog
import com.cpiekarski.fourteeners.data.SummitRepository
import com.cpiekarski.fourteeners.data.db.SummitDao
import com.cpiekarski.fourteeners.data.db.SummitEntity
import com.cpiekarski.fourteeners.ui.add.AddSummitViewModel
import com.cpiekarski.fourteeners.ui.hike.HikeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = SummitRegister::class, sdk = [34])
class ScreenViewModelTest {
    private val context by lazy { RuntimeEnvironment.getApplication() as SummitRegister }
    private val catalog by lazy { PeakCatalog(context) }
    private val dao = FakeSummitDao()
    private val repository by lazy { SummitRepository(dao, catalog) }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `add refuses to save without a date`() = runTest {
        val viewModel = AddSummitViewModel(catalog, repository)
        val effects = mutableListOf<AddSummitViewModel.Effect>()
        val job = launch(UnconfinedTestDispatcher()) { viewModel.effects.collect { effects += it } }

        viewModel.save("Elk", "Castle Peak", "notes")

        assertEquals(listOf(AddSummitViewModel.Effect.NeedDate), effects)
        assertTrue(dao.rows.isEmpty())
        job.cancel()
    }

    @Test
    fun `add saves a summit and an attempt separately`() = runTest {
        val viewModel = AddSummitViewModel(catalog, repository)
        val effects = mutableListOf<AddSummitViewModel.Effect>()
        val job = launch(UnconfinedTestDispatcher()) { viewModel.effects.collect { effects += it } }

        viewModel.onDatePicked(2026, 11, 1)
        viewModel.save("Elk", "Castle Peak", "icy")
        viewModel.setSummited(false)
        viewModel.save("Front", "Longs Peak", "")

        assertEquals(
            listOf(
                AddSummitViewModel.Effect.SavedSummit("Castle Peak"),
                AddSummitViewModel.Effect.SavedAttempt("Longs Peak")
            ),
            effects
        )
        assertEquals(1, dao.rows[0].summit)
        assertEquals(14265, dao.rows[0].peekElevation)
        assertEquals("icy", dao.rows[0].notes)
        assertEquals(0, dao.rows[1].summit)
        job.cancel()
    }

    @Test
    fun `hike list follows permission and the fix`() = runTest {
        val location = FakeHikeLocation()
        val viewModel = HikeViewModel(catalog, repository, location)

        assertEquals(HikeViewModel.Header.NO_PERMISSION, viewModel.state.value.header)
        assertEquals("Blanca Peak", viewModel.state.value.peaks.first().mountain.getName())

        location.permitted = true
        viewModel.onScreenVisible()
        assertTrue(location.started)
        assertEquals(HikeViewModel.Header.NO_FIX, viewModel.state.value.header)

        location.fix = Location("test").apply {
            latitude = 40.2722
            longitude = -105.5567
        }
        viewModel.onScreenVisible()
        assertEquals(HikeViewModel.Header.NEAREST, viewModel.state.value.header)
        assertEquals("Longs Peak", viewModel.state.value.peaks.first().mountain.getName())

        viewModel.toggleCatalog()
        assertEquals(HikeViewModel.Header.ALL, viewModel.state.value.header)
        assertEquals(53, viewModel.state.value.peaks.size)
    }

    @Test
    fun `hike save records the chosen summit flag and clearing stops location`() = runTest {
        val location = FakeHikeLocation()
        val store = ViewModelStore()
        val provider = ViewModelProvider(store, factory(location))
        val viewModel = provider[HikeViewModel::class.java]
        val effects = mutableListOf<HikeViewModel.Effect>()
        val job = launch(UnconfinedTestDispatcher()) { viewModel.effects.collect { effects += it } }
        val longs = catalog.peak("Longs Peak")!!

        viewModel.save(longs, false)

        assertEquals(listOf(HikeViewModel.Effect.SavedAttempt("Longs Peak")), effects)
        assertEquals(0, dao.rows.single().summit)
        assertFalse(location.stopped)
        store.clear()
        assertTrue(location.stopped)
        job.cancel()
    }

    private fun factory(location: FakeHikeLocation) = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HikeViewModel(catalog, repository, location) as T
        }
    }

    private class FakeHikeLocation : HikeLocation {
        var permitted = false
        var fix: Location? = null
        var started = false
        var stopped = false
        override var onUpdate: (() -> Unit)? = null
        override fun hasPermission() = permitted
        override fun start() {
            started = true
        }
        override fun current() = fix
        override fun stop() {
            stopped = true
        }
    }

    private class FakeSummitDao : SummitDao {
        val rows = mutableListOf<SummitEntity>()

        override suspend fun insert(row: SummitEntity): Long {
            val stored = row.copy(id = rows.size + 1L)
            rows += stored
            return stored.id ?: 0L
        }

        override suspend fun countUniqueSummits(): Int {
            return rows.filter { it.summit == 1 }.map { it.mountainName }.distinct().size
        }

        override suspend fun countSummits(): Int = rows.count { it.summit == 1 }

        override suspend fun lastSummit(): SummitEntity? = rows.lastOrNull { it.summit == 1 }

        override suspend fun byId(id: Long): SummitEntity? = rows.find { it.id == id }

        override suspend fun deleteById(id: Long) {
            rows.removeAll { it.id == id }
        }

        override suspend fun all(): List<SummitEntity> = rows.sortedBy { it.startTime }
    }
}
