package com.cpiekarski.fourteeners.ui.map

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.cpiekarski.fourteeners.R
import com.cpiekarski.fourteeners.SummitRegister
import com.cpiekarski.fourteeners.databinding.FragmentMapBinding
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.sources.GeoJsonSource
import java.io.File

class MapFragment : Fragment() {
    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!
    private var map: MapLibreMap? = null
    private var shownFile: String? = null

    private val viewModel: MapViewModel by viewModels {
        val app = requireActivity().application as SummitRegister
        val peakName = MapFragmentArgs.fromBundle(requireArguments()).peakName
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MapViewModel(app, peakName) as T
            }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        MapLibre.getInstance(requireContext())
        _binding = FragmentMapBinding.inflate(inflater, container, false)
        binding.topoMap.onCreate(savedInstanceState)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.topoMap.getMapAsync { ready ->
            map = ready
            ready.uiSettings.isLogoEnabled = false
            ready.uiSettings.isAttributionEnabled = false
            viewModel.state.value?.let { show(ready, it) }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    if (state == null || _binding == null) return@collect
                    binding.mapStatus.text = when {
                        state.savedTotal != null && state.savedCount != null ->
                            getString(R.string.map_saving, state.range, state.savedCount, state.savedTotal)
                        state.usingRangeFile -> getString(R.string.map_range_ready, state.range)
                        else -> getString(R.string.map_overview)
                    }
                    binding.openGoogleMaps.setOnClickListener {
                        open(state.googleMaps)
                    }
                    binding.openAlltrails.setOnClickListener {
                        open(state.allTrails)
                    }
                    map?.let { show(it, state) }
                }
            }
        }
    }

    private fun show(ready: MapLibreMap, state: MapViewModel.State) {
        val fileChanged = shownFile != state.file.absolutePath
        if (fileChanged) {
            shownFile = state.file.absolutePath
            ready.setStyle(Style.Builder().fromJson(style(state.file))) {
                it.addSource(GeoJsonSource("peaks", state.peaksJson))
                it.addSource(GeoJsonSource("selected", state.selectedJson))
                it.addLayer(
                    CircleLayer("peaks", "peaks").withProperties(
                        circleRadius(5f),
                        circleColor("#1B4332"),
                        circleStrokeWidth(1f),
                        circleStrokeColor("#FFFFFF")
                    )
                )
                it.addLayer(
                    CircleLayer("selected", "selected").withProperties(
                        circleRadius(9f),
                        circleColor("#9B2226"),
                        circleStrokeWidth(2f),
                        circleStrokeColor("#FFFFFF")
                    )
                )
            }
        } else {
            (ready.style?.getSource("peaks") as? GeoJsonSource)?.setGeoJson(state.peaksJson)
            (ready.style?.getSource("selected") as? GeoJsonSource)?.setGeoJson(state.selectedJson)
        }
        if (fileChanged) {
            ready.cameraPosition = CameraPosition.Builder()
                .target(LatLng(state.latitude, state.longitude))
                .zoom(state.zoom)
                .build()
        }
    }

    private fun style(file: File): String {
        val path = file.absolutePath
        return """
            {
              "version": 8,
              "sources": {
                "topo": {
                  "type": "raster",
                  "tiles": ["mbtiles://$path"],
                  "tileSize": 256
                }
              },
              "layers": [
                {"id": "background", "type": "background", "paint": {"background-color": "#E7EEF2"}},
                {"id": "topo", "type": "raster", "source": "topo"}
              ]
            }
        """.trimIndent()
    }

    private fun open(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    override fun onStart() {
        super.onStart()
        _binding?.topoMap?.onStart()
    }

    override fun onResume() {
        super.onResume()
        _binding?.topoMap?.onResume()
    }

    override fun onPause() {
        _binding?.topoMap?.onPause()
        super.onPause()
    }

    override fun onStop() {
        _binding?.topoMap?.onStop()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        _binding?.topoMap?.onSaveInstanceState(outState)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        _binding?.topoMap?.onLowMemory()
    }

    override fun onDestroyView() {
        binding.topoMap.onDestroy()
        map = null
        _binding = null
        super.onDestroyView()
    }
}
