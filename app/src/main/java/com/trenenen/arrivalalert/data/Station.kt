package com.trenenen.arrivalalert.data

data class Station(
    val id: String,
    val name: String,
    val line: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float
)
