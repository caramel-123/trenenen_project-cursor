package com.trenenen.arrivalalert.location

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.IBinder
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.trenenen.arrivalalert.R
import com.trenenen.arrivalalert.alert.ArrivalAnnouncer
import com.trenenen.arrivalalert.data.Station
import com.trenenen.arrivalalert.data.StationRepository
import com.trenenen.arrivalalert.data.TripPreferences
import kotlin.math.abs
import kotlin.math.cos

class TripMonitorService : Service() {
    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var preferences: TripPreferences
    private lateinit var announcer: ArrivalAnnouncer
    private lateinit var destinationStation: Station
    private var geofenceState = GeofenceState()
    private lateinit var geofenceEvaluator: GeofenceEvaluator

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            evaluateLocation(location)
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        preferences = TripPreferences(this)
        announcer = ArrivalAnnouncer(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Check for custom test-mode geofence passed via Intent extras
        val customLat = intent?.getDoubleExtra(EXTRA_CUSTOM_LAT, Double.NaN) ?: Double.NaN
        val customLon = intent?.getDoubleExtra(EXTRA_CUSTOM_LON, Double.NaN) ?: Double.NaN
        val customRadius = intent?.getFloatExtra(EXTRA_CUSTOM_RADIUS, Float.NaN) ?: Float.NaN
        val customName = intent?.getStringExtra(EXTRA_CUSTOM_NAME)
        val dwellMs = intent?.getLongExtra(EXTRA_DWELL_MS, DWELL_MS) ?: DWELL_MS
        val minSpeedKph = intent?.getFloatExtra(EXTRA_MIN_SPEED_KPH, MIN_TRAIN_SPEED_KPH) ?: MIN_TRAIN_SPEED_KPH

        if (!customLat.isNaN() && !customLon.isNaN() && !customRadius.isNaN() && customName != null) {
            // Test mode: use custom pin, not a real station
            destinationStation = Station(
                id = "test_pin",
                name = customName,
                line = "Test",
                latitude = customLat,
                longitude = customLon,
                radiusMeters = customRadius
            )
        } else {
            // Normal mode: look up station from preferences
            val stationId = preferences.getDestinationId()
            if (stationId.isNullOrBlank()) { stopSelf(); return START_NOT_STICKY }
            val station = StationRepository(this).getStations().firstOrNull { it.id == stationId }
            if (station == null) { stopSelf(); return START_NOT_STICKY }
            destinationStation = station
        }

        geofenceEvaluator = GeofenceEvaluator(
            dwellMs = dwellMs,
            cooldownMs = COOLDOWN_MS,
            minTrainSpeedKph = minSpeedKph
        )

        startForeground(NOTIFICATION_ID, buildNotification("Heading to ${destinationStation.name}"))
        startLocationUpdates()
        return START_STICKY
    }

    private fun startLocationUpdates() {
        if (!hasLocationPermission()) return
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L)
            .setMinUpdateIntervalMillis(1_000L)
            .build()
        fusedClient.requestLocationUpdates(request, locationCallback, mainLooper)
    }

    private fun evaluateLocation(location: Location) {
        val results = FloatArray(1)
        Location.distanceBetween(
            location.latitude, location.longitude,
            destinationStation.latitude, destinationStation.longitude,
            results
        )
        val distanceMeters = results[0]

        // Broadcast live distance so the UI can show a real-time indicator
        val relNorthF = ((destinationStation.latitude - location.latitude) * 111_111.0).toFloat()
        val relEastF  = ((destinationStation.longitude - location.longitude) *
                111_111.0 * cos(Math.toRadians(location.latitude))).toFloat()
        LocalBroadcastManager.getInstance(this).sendBroadcast(
            Intent(ACTION_DISTANCE_UPDATE).apply {
                putExtra(EXTRA_DIST_M, distanceMeters)
                putExtra(EXTRA_REL_NORTH_M, relNorthF)
                putExtra(EXTRA_REL_EAST_M, relEastF)
                putExtra(EXTRA_HEADING, location.bearing)
            }
        )

        val speedKph = abs(location.speed) * 3.6f
        val now = System.currentTimeMillis()
        val decision = geofenceEvaluator.evaluate(
            nowMs = now,
            distanceMeters = distanceMeters,
            radiusMeters = destinationStation.radiusMeters,
            speedKph = speedKph,
            hasSpeedFix = location.hasSpeed(),
            state = geofenceState
        )
        geofenceState = decision.nextState
        if (decision.shouldTriggerAlert) {
            fusedClient.removeLocationUpdates(locationCallback)
            val isTest = destinationStation.id == "test_pin"
            val phrase = if (isTest) "Arrived on destination" else "${destinationStation.name} station"
            // Notify UI of arrival before TTS (so confirmation screen shows immediately)
            LocalBroadcastManager.getInstance(this).sendBroadcast(
                Intent(ACTION_ARRIVED).putExtra(EXTRA_IS_TEST, isTest)
            )
            announcer.announceArrival(phrase) { stopSelf() }
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    private fun buildNotification(content: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_name)
            .setContentTitle("Riles — monitoring active")
            .setContentText(content)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Trip Monitor", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    override fun onDestroy() {
        fusedClient.removeLocationUpdates(locationCallback)
        announcer.release()
        preferences.saveMonitoringEnabled(false)
        LocalBroadcastManager.getInstance(this)
            .sendBroadcast(Intent(ACTION_SERVICE_STOPPED))
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "trip_monitor_channel"
        const val NOTIFICATION_ID = 41
        const val ACTION_SERVICE_STOPPED = "com.trenenen.arrivalalert.SERVICE_STOPPED"
        const val ACTION_ARRIVED = "com.trenenen.arrivalalert.ARRIVED"
        const val EXTRA_IS_TEST = "is_test"
        const val EXTRA_CUSTOM_LAT = "custom_lat"
        const val EXTRA_CUSTOM_LON = "custom_lon"
        const val EXTRA_CUSTOM_RADIUS = "custom_radius"
        const val EXTRA_CUSTOM_NAME = "custom_name"
        const val EXTRA_DWELL_MS = "dwell_ms"
        const val EXTRA_MIN_SPEED_KPH = "min_speed_kph"
        const val ACTION_DISTANCE_UPDATE = "com.trenenen.arrivalalert.DISTANCE_UPDATE"
        const val EXTRA_DIST_M = "dist_m"
        const val EXTRA_REL_NORTH_M = "rel_north_m"
        const val EXTRA_REL_EAST_M = "rel_east_m"
        const val EXTRA_HEADING    = "heading"
        private const val DWELL_MS = 25_000L
        private const val COOLDOWN_MS = 5 * 60 * 1000L
        private const val MIN_TRAIN_SPEED_KPH = 8f
    }
}
