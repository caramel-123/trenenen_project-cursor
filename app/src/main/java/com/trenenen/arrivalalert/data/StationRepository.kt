package com.trenenen.arrivalalert.data

import android.content.Context
import org.json.JSONArray

class StationRepository(private val context: Context) {
    fun getStations(): List<Station> = try {
        val jsonString = context.assets.open("stations_lrt_mrt_ph.json")
            .bufferedReader()
            .use { it.readText() }
        val json = JSONArray(jsonString)
        buildList {
            for (i in 0 until json.length()) {
                val obj = json.getJSONObject(i)
                add(
                    Station(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        line = obj.getString("line"),
                        latitude = obj.getDouble("latitude"),
                        longitude = obj.getDouble("longitude"),
                        radiusMeters = obj.getDouble("radiusMeters").toFloat()
                    )
                )
            }
        }
    } catch (e: Exception) {
        emptyList()
    }
}
