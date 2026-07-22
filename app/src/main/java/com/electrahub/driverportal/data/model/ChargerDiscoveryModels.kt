package com.electrahub.driverportal.data.model

import kotlinx.serialization.Serializable

@Serializable
data class GraphQlRequest(val query: String)

@Serializable
data class OcpiChargersGraphQlResponse(
    val data: OcpiChargersData? = null,
    val errors: List<GraphQlError> = emptyList()
)

@Serializable
data class GraphQlError(val message: String)

@Serializable
data class OcpiChargersData(val ocpiChargers: List<OcpiCharger> = emptyList())

@Serializable
data class OcpiCharger(
    val countryCode: String? = null,
    val chargerId: String,
    val chargerName: String? = null,
    val status: String,
    val location: OcpiLocation? = null,
    val pricing: OcpiPricing? = null,
    val evses: List<OcpiEvse> = emptyList()
)

@Serializable
data class OcpiLocation(
    val ocpiLocationId: String? = null,
    val name: String? = null,
    val address: String? = null,
    val city: String? = null,
    val coordinates: OcpiCoordinates
)

@Serializable
data class OcpiCoordinates(
    val latitude: Double? = null,
    val longitude: Double? = null
)

@Serializable
data class OcpiPricing(
    val tariffs: List<OcpiTariff> = emptyList(),
    val idleFee: OcpiIdleFee? = null
)

@Serializable
data class OcpiIdleFee(
    val enabled: Boolean = false,
    val pricePerMinute: Double? = null,
    val currency: String? = null
)

@Serializable
data class OcpiTariff(
    val tariffId: String,
    val currency: String? = null,
    val energyPrice: Double? = null,
    val timePrice: Double? = null,
    val flatFee: Double? = null
)

@Serializable
data class OcpiEvse(
    val status: String,
    val connectors: List<OcpiConnector> = emptyList()
)

@Serializable
data class OcpiConnector(
    val id: String,
    val status: String,
    val available: Boolean? = null,
    val standard: String,
    val powerType: String? = null,
    val tariffIds: List<String> = emptyList(),
    val tariffs: List<OcpiTariff> = emptyList()
)

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    val firstName: String,
    val lastName: String,
    val phoneNumber: String
)
