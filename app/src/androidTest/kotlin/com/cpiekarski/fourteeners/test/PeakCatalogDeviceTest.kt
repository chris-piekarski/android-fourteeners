package com.cpiekarski.fourteeners.test

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cpiekarski.fourteeners.data.PeakCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PeakCatalogDeviceTest {
    private lateinit var catalog: PeakCatalog

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        catalog = PeakCatalog(context)
    }

    @Test
    fun testSize() {
        assertEquals(53, catalog.size())
    }

    @Test
    fun testLongs() {
        val mountain = catalog.peak("Longs Peak")
        assertEquals(14255, mountain?.getElevation())
        assertEquals("Front", mountain?.getRange())
        assertEquals("Boulder", mountain?.getCounty())
    }

    @Test
    fun testBlanca() {
        val mountain = catalog.peak("Blanca Peak")
        assertEquals(14345, mountain?.getElevation())
        assertEquals("Sangre de Cristo", mountain?.getRange())
        assertEquals("Alamosa, Huerfano, Costilla", mountain?.getCounty())
    }

    @Test
    fun testRanges() {
        assertEquals(7, catalog.ranges().size)
        assertEquals(6, catalog.namesInRange("Front")?.size)
        assertEquals(5, catalog.namesInRange("Elk")?.size)
        assertEquals(15, catalog.namesInRange("Sawatch")?.size)
    }

    @Test
    fun testSecondCatalogReadsTheSamePeak() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mountain = PeakCatalog(context).peak("Longs Peak")
        assertEquals(14255, mountain?.getElevation())
        assertTrue(catalog.ranges().contains("Front"))
    }
}
