package com.cpiekarski.fourteeners.activities

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import com.cpiekarski.fourteeners.R
import com.cpiekarski.fourteeners.register.RegisterEntry
import com.cpiekarski.fourteeners.utils.DeviceLocation
import com.cpiekarski.fourteeners.utils.Mountain
import com.cpiekarski.fourteeners.utils.Mountains
import com.cpiekarski.fourteeners.utils.RegisterDate
import com.cpiekarski.fourteeners.utils.SRLOG

class HikeActivity : Activity() {
    private lateinit var deviceLocation: DeviceLocation
    private lateinit var adapter: MyAdapter
    private lateinit var listView: ListView
    private lateinit var header: TextView
    private lateinit var manualButton: Button
    private val tag = "HikeActivity"
    private var showingAll = false
    private var updatesStarted = false

    private inner class MyAdapter(
        context: Context,
        resource: Int,
        objects: ArrayList<Mountain>
    ) : ArrayAdapter<Mountain>(context, resource, objects) {

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val mountain = getItem(position)
            val view = convertView ?: LayoutInflater.from(context).inflate(R.layout.hike_list_view, parent, false)

            val name = view.findViewById<TextView>(R.id.peak_name)
            val elevation = view.findViewById<TextView>(R.id.peak_elevation_pick)

            name.text = mountain?.getName() ?: ""
            elevation.text = mountain?.getElevation()?.toString() ?: ""

            return view
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_hike)

        deviceLocation = DeviceLocation(this)
        header = findViewById(R.id.pick_header)
        manualButton = findViewById(R.id.button_register)
        listView = findViewById(R.id.nearest_listview)
        listView.setOnItemClickListener { _, _, position, _ ->
            if (!::adapter.isInitialized) return@setOnItemClickListener
            val mountain = adapter.getItem(position) ?: return@setOnItemClickListener
            confirmAndSave(mountain)
        }

        if (!hasLocationPermission()) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ),
                REQUEST_LOCATION
            )
        }
    }

    fun manualPick(view: View) {
        showingAll = !showingAll
        refreshList()
    }

    override fun onResume() {
        super.onResume()
        if (hasLocationPermission()) {
            startLocationUpdates()
        }
        refreshList()
    }

    override fun onDestroy() {
        if (::deviceLocation.isInitialized) {
            try {
                deviceLocation.stopUpdates()
            } catch (e: SecurityException) {
                SRLOG.w(tag, "stopUpdates failed: $e")
            }
        }
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_LOCATION) return
        if (hasLocationPermission()) {
            startLocationUpdates()
        }
        refreshList()
    }

    private fun hasLocationPermission(): Boolean {
        return ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun startLocationUpdates() {
        if (updatesStarted || !hasLocationPermission()) return
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            deviceLocation.getGPSUpdates()
        } else {
            deviceLocation.getNetworkUpdates()
        }
        deviceLocation.getPassiveUpdates()
        updatesStarted = true
    }

    private fun currentLocation(): Location? {
        return deviceLocation.getLastUpdateLocation()
            ?: deviceLocation.getLastGPSLocation()
            ?: deviceLocation.getLastPassiveLocation()
    }

    private fun refreshList() {
        val mountains = if (showingAll) {
            allMountains()
        } else {
            deviceLocation.getNearestMountains(10)
        }
        adapter = MyAdapter(this, R.layout.hike_list_view, mountains)
        listView.adapter = adapter

        if (showingAll) {
            header.setText(R.string.pick_all_mountains)
            manualButton.setText(R.string.show_nearest)
            return
        }

        manualButton.setText(R.string.choose_from_all)
        when {
            currentLocation() != null -> header.setText(R.string.pick_a_mountain)
            hasLocationPermission() -> header.setText(R.string.pick_a_mountain_no_fix)
            else -> header.setText(R.string.pick_a_mountain_no_permission)
        }
    }

    private fun allMountains(): ArrayList<Mountain> {
        val catalog = Mountains.getInstance(this)
        val mountains = ArrayList<Mountain>()
        for (name in catalog.getAllPeakNames()) {
            catalog.getMountain(name)?.let { mountains.add(it) }
        }
        return mountains
    }

    private fun confirmAndSave(mountain: Mountain) {
        AlertDialog.Builder(this)
            .setTitle(mountain.getName())
            .setMessage(
                getString(
                    R.string.hike_confirm_details,
                    mountain.getElevation(),
                    mountain.getRange()
                )
            )
            .setPositiveButton(R.string.summited) { _, _ ->
                save(mountain, SUMMITED)
            }
            .setNegativeButton(R.string.attempted) { _, _ ->
                save(mountain, ATTEMPTED)
            }
            .setNeutralButton(android.R.string.cancel, null)
            .show()
    }

    private fun save(mountain: Mountain, summit: Int) {
        val entry = RegisterEntry(this)
        entry.setMountain(mountain)
        entry.setSummit(summit)
        entry.setPeekElevation(mountain.getElevation())
        entry.setStartTime(RegisterDate().getStrDate())
        currentLocation()?.let { location ->
            entry.setStartLocation(location.latitude, location.longitude, location.accuracy.toInt())
        }

        if (!entry.createEntry()) {
            Toast.makeText(this, R.string.save_failed, Toast.LENGTH_SHORT).show()
            return
        }

        val message = if (summit == SUMMITED) {
            getString(R.string.saved_summit, mountain.getName())
        } else {
            getString(R.string.saved_attempt, mountain.getName())
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        finish()
    }

    companion object {
        private const val REQUEST_LOCATION = 41
        private const val SUMMITED = 1
        private const val ATTEMPTED = 0
    }
}
