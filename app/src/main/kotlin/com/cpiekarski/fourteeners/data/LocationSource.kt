package com.cpiekarski.fourteeners.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.cpiekarski.fourteeners.utils.DeviceLocation
import com.cpiekarski.fourteeners.utils.SRLOG

/**
 * One hike screen's location feed. Construct it with the hike and [stop] it when that screen is gone.
 */
class LocationSource(context: Context) : HikeLocation {
    private val appContext = context.applicationContext
    private val device = DeviceLocation(appContext)
    private var started = false

    init {
        device.onUpdate = { onUpdate?.invoke() }
    }

    override var onUpdate: (() -> Unit)? = null

    override fun hasPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    override fun start() {
        if (started || !hasPermission()) return
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fine) {
            device.getGPSUpdates()
        } else {
            device.getNetworkUpdates()
        }
        device.getPassiveUpdates()
        started = true
    }

    override fun current(): Location? {
        return device.getLastUpdateLocation()
            ?: device.getLastGPSLocation()
            ?: device.getLastPassiveLocation()
    }

    override fun stop() {
        try {
            device.stopUpdates()
        } catch (e: Exception) {
            SRLOG.w(TAG, "stop: $e")
        }
        device.onUpdate = null
        started = false
    }

    companion object {
        private const val TAG = "LocationSource"
    }
}
