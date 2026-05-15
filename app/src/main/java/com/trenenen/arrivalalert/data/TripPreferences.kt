package com.trenenen.arrivalalert.data

import android.content.Context

class TripPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("trip_prefs", Context.MODE_PRIVATE)

    fun saveDestination(stationId: String) {
        prefs.edit().putString(KEY_DESTINATION_ID, stationId).apply()
    }

    fun getDestinationId(): String? = prefs.getString(KEY_DESTINATION_ID, null)

    fun saveMonitoringEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MONITORING_ENABLED, enabled).apply()
    }

    fun isMonitoringEnabled(): Boolean = prefs.getBoolean(KEY_MONITORING_ENABLED, false)

    companion object {
        private const val KEY_DESTINATION_ID = "destination_station_id"
        private const val KEY_MONITORING_ENABLED = "monitoring_enabled"
    }
}
