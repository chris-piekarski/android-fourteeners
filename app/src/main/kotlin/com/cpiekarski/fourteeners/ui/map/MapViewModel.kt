package com.cpiekarski.fourteeners.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpiekarski.fourteeners.SummitRegister
import com.cpiekarski.fourteeners.data.map.TopoDownloader
import com.cpiekarski.fourteeners.data.map.TopoMaps
import com.cpiekarski.fourteeners.data.map.TopoStore
import com.cpiekarski.fourteeners.utils.Mountain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class MapViewModel(
    private val app: SummitRegister,
    private val peakName: String?
) : ViewModel() {
    data class State(
        val range: String,
        val usingRangeFile: Boolean,
        val savedCount: Int?,
        val savedTotal: Int?,
        val file: File,
        val latitude: Double,
        val longitude: Double,
        val zoom: Double,
        val peaksJson: String,
        val selectedJson: String,
        val googleMaps: String,
        val allTrails: String
    )

    private val _state = MutableStateFlow<State?>(null)
    val state: StateFlow<State?> = _state.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val catalog = app.container.catalog
            val store = TopoStore(app)
            val overview = store.overview()
            val peak = peakName?.let { catalog.peak(it) }
                ?: catalog.nearest(app.container.currentFix(), 1).first()
            val range = peak.getRange()
            val peaks = catalog.peaksInRange(range)
            publish(overview, false, peak, peaks, null, null)
            val existing = store.rangeFile(range)
            if (existing.isFile && existing.length() > 0L) {
                publish(existing, true, peak, peaks, null, null)
                return@launch
            }
            val box = catalog.rangeBox(range) ?: return@launch
            val saved = TopoDownloader(store) { app.container.weatherClient.online() }
                .downloadRange(range, box) { done, total ->
                    publish(overview, false, peak, peaks, done, total)
                }
            if (saved != null) publish(saved, true, peak, peaks, null, null)
        }
    }

    private fun publish(
        file: File,
        usingRangeFile: Boolean,
        peak: Mountain,
        peaks: List<Mountain>,
        savedCount: Int?,
        savedTotal: Int?
    ) {
        _state.value = State(
            range = peak.getRange(),
            usingRangeFile = usingRangeFile,
            savedCount = savedCount,
            savedTotal = savedTotal,
            file = file,
            latitude = peak.getLatitude(),
            longitude = peak.getLongitude(),
            zoom = if (usingRangeFile) 12.0 else 7.0,
            peaksJson = points(peaks),
            selectedJson = points(listOf(peak)),
            googleMaps = TopoMaps.googleMaps(peak.getLatitude(), peak.getLongitude(), peak.getName()),
            allTrails = TopoMaps.allTrails(peak.getName())
        )
    }

    private fun points(peaks: List<Mountain>): String {
        val features = JSONArray()
        peaks.forEach { peak ->
            features.put(
                JSONObject()
                    .put("type", "Feature")
                    .put("properties", JSONObject().put("name", peak.getName()))
                    .put(
                        "geometry",
                        JSONObject()
                            .put("type", "Point")
                            .put("coordinates", JSONArray().put(peak.getLongitude()).put(peak.getLatitude()))
                    )
            )
        }
        return JSONObject().put("type", "FeatureCollection").put("features", features).toString()
    }
}
