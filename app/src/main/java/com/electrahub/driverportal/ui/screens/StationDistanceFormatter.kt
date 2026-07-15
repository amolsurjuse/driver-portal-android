package com.electrahub.driverportal.ui.screens

import com.electrahub.driverportal.data.model.StationLocation
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal fun formatStationDistance(
    station: StationLocation,
    userLatitude: Double?,
    userLongitude: Double?,
    locale: Locale = Locale.getDefault()
): String? {
    if (userLatitude == null || userLongitude == null) return null
    if (userLatitude !in -90.0..90.0 || station.latitude !in -90.0..90.0) return null
    if (userLongitude !in -180.0..180.0 || station.longitude !in -180.0..180.0) return null

    val distanceMeters = haversineDistanceMeters(
        userLatitude,
        userLongitude,
        station.latitude,
        station.longitude
    )
    val countryCode = stationCountryCode(station)
    val useMiles = countryCode == "US" || (countryCode == null && locale.country.uppercase() == "US")
    val value = if (useMiles) distanceMeters / METERS_PER_MILE else distanceMeters / METERS_PER_KILOMETER
    val unit = if (useMiles) "mi" else "km"

    if (value < 0.1) return "< 0.1 $unit"

    val formatter = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = if (value < 10) 1 else 0
        maximumFractionDigits = if (value < 10) 1 else 0
        isGroupingUsed = false
    }
    return "${formatter.format(value)} $unit"
}

private fun stationCountryCode(station: StationLocation): String? {
    station.countryCode
        ?.trim()
        ?.uppercase()
        ?.takeIf { it.length == 2 }
        ?.let { return it }

    (listOf(station.id) + station.chargerIds).forEach { identifier ->
        val parts = identifier.uppercase().split('*', '-').filter { it.isNotBlank() }
        parts.firstOrNull()?.takeIf { it.length == 2 }?.let { return it }
        parts.getOrNull(1)?.takeIf { it.length == 2 }?.let { return it }
    }
    return null
}

private fun haversineDistanceMeters(
    startLatitude: Double,
    startLongitude: Double,
    endLatitude: Double,
    endLongitude: Double
): Double {
    val latitudeDelta = Math.toRadians(endLatitude - startLatitude)
    val longitudeDelta = Math.toRadians(endLongitude - startLongitude)
    val startLatitudeRadians = Math.toRadians(startLatitude)
    val endLatitudeRadians = Math.toRadians(endLatitude)
    val a = sin(latitudeDelta / 2) * sin(latitudeDelta / 2) +
        cos(startLatitudeRadians) * cos(endLatitudeRadians) *
        sin(longitudeDelta / 2) * sin(longitudeDelta / 2)
    return 2 * EARTH_RADIUS_METERS * asin(sqrt(a))
}

private const val EARTH_RADIUS_METERS = 6_371_000.0
private const val METERS_PER_MILE = 1_609.344
private const val METERS_PER_KILOMETER = 1_000.0
