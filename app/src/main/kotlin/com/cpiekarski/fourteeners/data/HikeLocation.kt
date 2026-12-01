package com.cpiekarski.fourteeners.data

import android.location.Location

/**
 * Location feed for one hike screen. [LocationSource] is the device implementation.
 */
interface HikeLocation {
    var onUpdate: (() -> Unit)?
    fun hasPermission(): Boolean
    fun start()
    fun current(): Location?
    fun stop()
}
