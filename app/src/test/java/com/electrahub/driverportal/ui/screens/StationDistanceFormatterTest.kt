package com.electrahub.driverportal.ui.screens

import com.electrahub.driverportal.data.model.StationLocation
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class StationDistanceFormatterTest {
    @Test
    fun `US station distance is displayed in miles`() {
        val station = station(countryCode = "US", id = "US*EHB*LOC*SFO001", longitude = -122.4135)

        assertEquals("1.0 mi", formatStationDistance(station, 37.7749, -122.4313, Locale.US))
    }

    @Test
    fun `EU station distance is displayed in kilometers`() {
        val station = station(countryCode = "DE", id = "DE*EHB*LOC*BER001", longitude = 13.4190)

        assertEquals("1.0 km", formatStationDistance(station, 52.5200, 13.4047, Locale.US))
    }

    @Test
    fun `country is recovered from OCPI identifier for cached stations`() {
        val station = station(countryCode = null, id = "US*EHB*LOC*SFO001", longitude = -122.4135)

        assertEquals("1,0 mi", formatStationDistance(station, 37.7749, -122.4313, Locale.GERMANY))
    }

    private fun station(countryCode: String?, id: String, longitude: Double) = StationLocation(
        id = id,
        name = "Test station",
        countryCode = countryCode,
        latitude = if (countryCode == "DE") 52.5200 else 37.7749,
        longitude = longitude
    )
}
