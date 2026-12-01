package com.cpiekarski.fourteeners.data

import android.location.Location
import com.cpiekarski.fourteeners.SummitRegister
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = SummitRegister::class, sdk = [34])
class PeakCatalogTest {
    private val catalog by lazy { PeakCatalog(RuntimeEnvironment.getApplication()) }

    @Test
    fun `size is 53`() {
        assertEquals(53, catalog.size())
    }

    @Test
    fun `unofficial peaks are excluded`() {
        assertNull(catalog.peak("Mt. Cameron"))
        assertFalse(catalog.namesInRange("Mosquito").orEmpty().contains("Mt. Cameron"))
    }

    @Test
    fun `Elbert has the catalog fields`() {
        val elbert = catalog.peak("Mt. Elbert")
        assertEquals(14433, elbert!!.getElevation())
        assertEquals("Sawatch", elbert.getRange())
        assertEquals("Lake", elbert.getCounty())
    }

    @Test
    fun `name and range must both match`() {
        assertEquals("Mt. Elbert", catalog.peak("Mt. Elbert", "Sawatch")!!.getName())
        assertNull(catalog.peak("Mt. Elbert", "Front"))
    }

    @Test
    fun `unknown range and peak are null`() {
        assertNull(catalog.namesInRange("UnknownRange"))
        assertNull(catalog.peak("DoesNotExist"))
    }

    @Test
    fun `ranges include Sawatch and Elk`() {
        val ranges = catalog.ranges()
        assertTrue(ranges.contains("Sawatch"))
        assertTrue(ranges.contains("Elk"))
    }

    @Test
    fun `nearest without a fix is alphabetical`() {
        val nearest = catalog.nearest(null, 5)
        assertEquals(5, nearest.size)
        assertEquals("Blanca Peak", nearest.first().getName())
    }

    @Test
    fun `nearest to Elbert starts with Elbert`() {
        val location = Location("test").apply {
            latitude = 39.11807
            longitude = -106.445417
        }
        val nearest = catalog.nearest(location, 5)
        assertEquals("Mt. Elbert", nearest.first().getName())
        assertEquals(53, catalog.nearest(location, 100).size)
        assertTrue(catalog.nearest(location, 0).isEmpty())
    }
}
