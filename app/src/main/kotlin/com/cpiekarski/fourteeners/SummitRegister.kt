package com.cpiekarski.fourteeners

import android.app.Application
import com.cpiekarski.fourteeners.data.AppContainer
import org.maplibre.android.MapLibre

/**
 * Process-wide access to the summit catalog, register, and location feeds.
 * The container is created on first use so unit tests that never open a screen
 * do not open the database.
 */
class SummitRegister : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
    }

    fun getDefaultTracker(): Any? = null
}
