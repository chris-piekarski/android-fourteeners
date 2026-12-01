package com.cpiekarski.fourteeners.data

import android.content.Context
import com.cpiekarski.fourteeners.data.db.AppDatabase

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val catalog = PeakCatalog(appContext)
    private val database = AppDatabase.create(appContext)
    val repository = SummitRepository(database.summitDao(), catalog)

    fun newLocationSource(): LocationSource = LocationSource(appContext)
}
