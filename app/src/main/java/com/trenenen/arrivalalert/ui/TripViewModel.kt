package com.trenenen.arrivalalert.ui

import android.Manifest
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.google.android.gms.location.LocationServices
import com.trenenen.arrivalalert.alert.ArrivalAnnouncer
import com.trenenen.arrivalalert.data.Station
import com.trenenen.arrivalalert.data.StationRepository
import com.trenenen.arrivalalert.data.TripPreferences
import com.trenenen.arrivalalert.location.TripMonitorService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.cos

data class TripUiState(
    val stations: List<Station> = emptyList(),
    val selectedStationId: String? = null,
    val monitoringEnabled: Boolean = false,
    val showPermissionDeniedMessage: Boolean = false,
    val lineFilter: String = "ALL",
    // Test mode
    val showTestMode: Boolean = false,
    val testCurrentLat: Double? = null,
    val testCurrentLon: Double? = null,
    val testGpsStatus: String = "Tap to get your location",
    val testOffsetNorthM: Int = 0,
    val testOffsetEastM: Int = 0,
    val testRadiusM: Int = 10,
    val testMonitoringActive: Boolean = false,
    val testStatusMessage: String? = null,
    // Live distance updates while test monitoring is active
    val testLiveDistanceM: Float? = null,
    val testLiveRelNorthM: Float? = null,
    val testLiveRelEastM: Float? = null,
    val testLiveHeading: Float? = null,
    val showArrivalSuccess: Boolean = false
) {
    val filteredStations: List<Station>
        get() = if (lineFilter == "ALL") stations else stations.filter { it.line == lineFilter }

    val selectedStation: Station?
        get() = stations.find { it.id == selectedStationId }

    val hasTestLocation: Boolean
        get() = testCurrentLat != null && testCurrentLon != null
}

class TripViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = StationRepository(application)
    private val preferences = TripPreferences(application)
    private val fusedClient = LocationServices.getFusedLocationProviderClient(application)
    private val _state = MutableStateFlow(TripUiState())
    val state: StateFlow<TripUiState> = _state

    private val testAnnouncer by lazy { ArrivalAnnouncer(getApplication()) }

    private val serviceStopReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            _state.update { it.copy(monitoringEnabled = false, testMonitoringActive = false,
                testLiveDistanceM = null, testLiveRelNorthM = null, testLiveRelEastM = null, testLiveHeading = null) }
        }
    }

    private val arrivedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val isTest = intent?.getBooleanExtra(TripMonitorService.EXTRA_IS_TEST, false) ?: false
            if (isTest) _state.update { it.copy(showArrivalSuccess = true) }
        }
    }

    private val distanceUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val dist  = intent?.getFloatExtra(TripMonitorService.EXTRA_DIST_M, -1f) ?: return
            if (dist < 0) return
            val north   = intent.getFloatExtra(TripMonitorService.EXTRA_REL_NORTH_M, 0f)
            val east    = intent.getFloatExtra(TripMonitorService.EXTRA_REL_EAST_M, 0f)
            val hdg     = intent.getFloatExtra(TripMonitorService.EXTRA_HEADING, Float.NaN).let { if (it.isNaN()) null else it }
            _state.update { it.copy(testLiveDistanceM = dist, testLiveRelNorthM = north, testLiveRelEastM = east, testLiveHeading = hdg) }
        }
    }

    init {
        viewModelScope.launch {
            val stations = repo.getStations()
            _state.value = TripUiState(
                stations = stations,
                selectedStationId = preferences.getDestinationId(),
                monitoringEnabled = preferences.isMonitoringEnabled()
            )
        }
        val lbm = LocalBroadcastManager.getInstance(application)
        lbm.registerReceiver(serviceStopReceiver, IntentFilter(TripMonitorService.ACTION_SERVICE_STOPPED))
        lbm.registerReceiver(distanceUpdateReceiver, IntentFilter(TripMonitorService.ACTION_DISTANCE_UPDATE))
        lbm.registerReceiver(arrivedReceiver, IntentFilter(TripMonitorService.ACTION_ARRIVED))
    }

    // ── Regular trip ─────────────────────────────────────────────────────────

    fun selectStation(stationId: String) {
        preferences.saveDestination(stationId)
        _state.update { it.copy(selectedStationId = stationId) }
    }

    fun setLineFilter(filter: String) {
        _state.update { it.copy(lineFilter = filter) }
    }

    fun startMonitoring() {
        val context = getApplication<Application>()
        preferences.saveMonitoringEnabled(true)
        ContextCompat.startForegroundService(context, Intent(context, TripMonitorService::class.java))
        _state.update { it.copy(monitoringEnabled = true, testMonitoringActive = false) }
    }

    fun stopMonitoring() {
        val context = getApplication<Application>()
        context.stopService(Intent(context, TripMonitorService::class.java))
        preferences.saveMonitoringEnabled(false)
        _state.update { it.copy(monitoringEnabled = false, testMonitoringActive = false) }
    }

    // ── Permissions ──────────────────────────────────────────────────────────

    fun setPermissionDenied() { _state.update { it.copy(showPermissionDeniedMessage = true) } }
    fun clearPermissionDenied() { _state.update { it.copy(showPermissionDeniedMessage = false) } }

    // ── Test mode ────────────────────────────────────────────────────────────

    fun toggleTestMode() {
        _state.update { it.copy(showTestMode = !it.showTestMode, testStatusMessage = null) }
    }

    fun fetchCurrentLocation() {
        val context = getApplication<Application>()
        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            _state.update { it.copy(testGpsStatus = "Location permission not granted") }
            return
        }
        _state.update { it.copy(testGpsStatus = "Getting location...") }
        fusedClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                _state.update {
                    it.copy(
                        testCurrentLat = location.latitude,
                        testCurrentLon = location.longitude,
                        testGpsStatus = "Got: %.5f, %.5f".format(location.latitude, location.longitude)
                    )
                }
            } else {
                _state.update { it.copy(testGpsStatus = "No GPS fix yet — go outside and retry") }
            }
        }.addOnFailureListener {
            _state.update { it.copy(testGpsStatus = "GPS error — try again") }
        }
    }

    fun setTestOffsetNorth(delta: Int) {
        _state.update { it.copy(testOffsetNorthM = (it.testOffsetNorthM + delta).coerceIn(-500, 500), testStatusMessage = null) }
    }

    fun setTestOffsetEast(delta: Int) {
        _state.update { it.copy(testOffsetEastM = (it.testOffsetEastM + delta).coerceIn(-500, 500), testStatusMessage = null) }
    }

    fun resetTestOffset() {
        _state.update { it.copy(testOffsetNorthM = 0, testOffsetEastM = 0, testStatusMessage = null) }
    }

    fun setTestRadius(radiusM: Int) {
        _state.update { it.copy(testRadiusM = radiusM) }
    }

    fun startTestMonitoring() {
        val s = _state.value
        val baseLat = s.testCurrentLat ?: run {
            _state.update { it.copy(testStatusMessage = "Get your GPS location first") }
            return
        }
        val baseLon = s.testCurrentLon ?: return

        // Compute destination = current location + offset
        val latOffset = s.testOffsetNorthM / 111_111.0
        val lonOffset = s.testOffsetEastM / (111_111.0 * cos(Math.toRadians(baseLat)))
        val destLat = baseLat + latOffset
        val destLon = baseLon + lonOffset

        val offsetDesc = buildOffsetDesc(s.testOffsetNorthM, s.testOffsetEastM)
        val pinName = if (offsetDesc.isEmpty()) "Your current spot" else "Pin ($offsetDesc)"

        val context = getApplication<Application>()
        val intent = Intent(context, TripMonitorService::class.java).apply {
            putExtra(TripMonitorService.EXTRA_CUSTOM_LAT, destLat)
            putExtra(TripMonitorService.EXTRA_CUSTOM_LON, destLon)
            putExtra(TripMonitorService.EXTRA_CUSTOM_RADIUS, s.testRadiusM.toFloat())
            putExtra(TripMonitorService.EXTRA_CUSTOM_NAME, pinName)
            putExtra(TripMonitorService.EXTRA_DWELL_MS, 3_000L)   // 3s dwell for test
            putExtra(TripMonitorService.EXTRA_MIN_SPEED_KPH, 0f)  // walking speed OK
        }
        preferences.saveMonitoringEnabled(true)
        ContextCompat.startForegroundService(context, intent)
        _state.update { it.copy(monitoringEnabled = true, testMonitoringActive = true, testStatusMessage = null) }
    }

    fun testAlertSound() {
        val s = _state.value
        val stationName = s.selectedStation?.name
        val phrase = when {
            s.testMonitoringActive -> "Arrived on destination"
            stationName != null -> "$stationName station"
            else -> "Arrived on destination"
        }
        testAnnouncer.announceArrival(phrase)
    }

    private fun buildOffsetDesc(northM: Int, eastM: Int): String = buildString {
        if (northM != 0) append("${Math.abs(northM)}m ${if (northM > 0) "N" else "S"}")
        if (northM != 0 && eastM != 0) append(", ")
        if (eastM != 0) append("${Math.abs(eastM)}m ${if (eastM > 0) "E" else "W"}")
    }

    fun dismissArrival() {
        _state.update { it.copy(
            showArrivalSuccess = false,
            monitoringEnabled = false,
            testMonitoringActive = false,
            testLiveDistanceM = null,
            testLiveRelNorthM = null,
            testLiveRelEastM = null,
            testLiveHeading = null
        )}
    }

    override fun onCleared() {
        val lbm = LocalBroadcastManager.getInstance(getApplication())
        lbm.unregisterReceiver(serviceStopReceiver)
        lbm.unregisterReceiver(distanceUpdateReceiver)
        lbm.unregisterReceiver(arrivedReceiver)
        testAnnouncer.release()
        super.onCleared()
    }
}
