package com.cpiekarski.fourteeners.utils

import android.content.Context
import com.cpiekarski.fourteeners.data.PeakCatalog

/**
 * Test-facing wrapper around [PeakCatalog]. Screens use the catalog from [com.cpiekarski.fourteeners.data.AppContainer].
 */
class Mountains private constructor(context: Context) {
    private val catalog = PeakCatalog(context)

    fun getRanges(): Array<String> = catalog.ranges().toTypedArray()

    fun getNamesInRange(range: String): Array<String>? = catalog.namesInRange(range)?.toTypedArray()

    fun getAllPeakNames(): Array<String> = catalog.allNames().toTypedArray()

    fun getSize(): Int = catalog.size()

    fun getMountain(name: String): Mountain? = catalog.peak(name)

    fun getMountain(name: String, range: String): Mountain? = catalog.peak(name, range)

    companion object {
        @Volatile
        private var INSTANCE: Mountains? = null

        @JvmStatic
        fun getInstance(context: Context): Mountains {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Mountains(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
