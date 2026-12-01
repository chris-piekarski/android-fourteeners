package com.cpiekarski.fourteeners.test

import android.graphics.Bitmap
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.contrib.RecyclerViewActions
import androidx.test.espresso.matcher.ViewMatchers.hasDescendant
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cpiekarski.fourteeners.MainActivity
import com.cpiekarski.fourteeners.R
import com.cpiekarski.fourteeners.SummitRegister
import com.cpiekarski.fourteeners.data.SummitDraft
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class SummitFlowTest {
    private val app by lazy {
        InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SummitRegister
    }
    private val peakName = "Sunshine Peak"

    @Before
    fun removeLeftoverRows() = runBlocking {
        app.container.repository.records()
            .filter { it.name == peakName }
            .forEach { app.container.repository.delete(it.id) }
    }

    @After
    fun removeTestRows() = runBlocking {
        removeLeftoverRows()
    }

    @Test
    fun savePhotoShowsOnDetailAndDeleteRemovesTheRow() {
        runBlocking {
            val proof = File(app.filesDir, "instrumented-proof.png")
            FileOutputStream(proof).use { output ->
                Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
                    .compress(Bitmap.CompressFormat.PNG, 100, output)
            }
            val peak = app.container.catalog.peak(peakName, "San Juan")!!
            assertTrue(
                app.container.repository.save(
                    SummitDraft(
                        peak = peak,
                        summited = true,
                        startTime = "2026-06-12T15:40:00-0600",
                        notes = "instrumented",
                        proofPath = proof.absolutePath
                    )
                )
            )
            val saved = app.container.repository.records().last { it.name == peakName }
            assertEquals(proof.absolutePath, app.container.repository.detail(saved.id)?.proofPath)

            ActivityScenario.launch(MainActivity::class.java).use {
                onView(withId(R.id.bottom_nav)).perform(selectTab(R.id.registerFragment))
                onView(withId(R.id.register_list)).perform(
                    RecyclerViewActions.actionOnItem<androidx.recyclerview.widget.RecyclerView.ViewHolder>(
                        hasDescendant(withText(peakName)),
                        click()
                    )
                )
                onView(withId(R.id.detail_photo)).check(matches(isDisplayed()))
                onView(withText(R.string.delete_entry)).perform(click())
                onView(withText(R.string.delete)).perform(click())
                onView(withText(R.string.delete_entry)).check(doesNotExist())
            }

            assertTrue(app.container.repository.records().none { it.id == saved.id })
            proof.delete()
        }
    }

    private fun selectTab(itemId: Int): ViewAction {
        return object : ViewAction {
            override fun getConstraints() = isAssignableFrom(BottomNavigationView::class.java)
            override fun getDescription() = "select bottom navigation item $itemId"
            override fun perform(uiController: UiController, view: View) {
                (view as BottomNavigationView).selectedItemId = itemId
            }
        }
    }
}
