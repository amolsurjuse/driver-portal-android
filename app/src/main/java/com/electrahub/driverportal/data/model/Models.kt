package com.electrahub.driverportal.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class StationLocation(
    val id: String,
    val name: String,
    val address: String = "",
    val city: String = "",
    val state: String = "",
    val postalCode: String = "",
    val countryCode: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val connectors: List<ConnectorSummary> = emptyList(),
    val status: StationStatus = StationStatus.AVAILABLE,
    val operatingHours: String? = null,
    val imageURL: String? = null,
    val chargerIds: List<String> = listOf(id)
) {
    val primaryChargerId: String get() = chargerIds.firstOrNull() ?: id
    val availableConnectors: Int get() = connectors.count { it.status == ConnectorStatus.AVAILABLE }
    val totalConnectors: Int get() = connectors.size
}

@Serializable
data class ChargerPreferencesResponse(
    val recentStations: List<StationLocation> = emptyList(),
    val favoriteStations: List<StationLocation> = emptyList()
)

@Serializable
data class ConnectorSummary(
    val id: String,
    val type: ConnectorType = ConnectorType.CCS2,
    val power: Int = 0,
    val status: ConnectorStatus = ConnectorStatus.AVAILABLE,
    val tariffPerKwh: Double = 0.0,
    val currency: String = "USD",
    val timePricePerMinute: Double? = null,
    val sessionFee: Double? = null,
    val idleFeePerMinute: Double? = null
)

@Serializable
enum class ConnectorType {
    @SerialName("CCS2") CCS2,
    @SerialName("CHADEMO") CHADEMO,
    @SerialName("TYPE2") TYPE2,
    @SerialName("TYPE1") TYPE1
}

@Serializable
enum class ConnectorStatus {
    @SerialName("AVAILABLE") AVAILABLE,
    @SerialName("CHARGING") CHARGING,
    @SerialName("FAULTED") FAULTED,
    @SerialName("OFFLINE") OFFLINE,
    @SerialName("RESERVED") RESERVED
}

@Serializable
enum class StationStatus {
    @SerialName("AVAILABLE") AVAILABLE,
    @SerialName("OCCUPIED") OCCUPIED,
    @SerialName("OFFLINE") OFFLINE,
    @SerialName("FAULTED") FAULTED
}

@Serializable
data class LiveChargingSession(
    val id: String,
    val stationId: String,
    val stationName: String,
    val connectorId: String,
    val connectorType: String = "",
    val startedAt: String,
    val energyDeliveredKwh: Double = 0.0,
    val currentPowerKw: Double = 0.0,
    val estimatedCost: Double = 0.0,
    val batteryPercent: Int? = null,
    val estimatedTimeRemainingMin: Int? = null,
    val status: LiveSessionStatus = LiveSessionStatus.CHARGING,
    val idleFeeEnabled: Boolean? = null,
    val idleSeconds: Long? = null,
    val idleFeePerMinute: Double? = null,
    val idleFeeAmount: Double? = null,
    val idleStartedAt: String? = null,
    val unplugRequiredToStop: Boolean? = null,
    val subscriptionApplied: Boolean? = null,
    val regularCost: Double? = null,
    val estimatedTotalCost: Double? = null,
    val subscriptionDiscountAmount: Double? = null,
    val subscriptionPlanCode: String? = null,
    val subscriptionPlanName: String? = null,
    val subscriptionQuotaUnit: String? = null,
    val subscriptionQuotaConsumed: Double? = null,
    val subscriptionCoveredEnergyKwh: Double? = null,
    val subscriptionUncoveredEnergyKwh: Double? = null,
    val subscriptionQuotaExhausted: Boolean? = null,
    val simulator: SimulatorAccess? = null
) {
    val isActive: Boolean get() = status != LiveSessionStatus.COMPLETED
    val requiresUnplugToStop: Boolean get() = unplugRequiredToStop == true
}

@Serializable
data class SimulatorAccess(
    val url: String,
    val securityCode: String,
    val chargerId: String? = null,
    val connectorId: String? = null,
    val sessionId: String? = null
)

@Serializable
enum class LiveSessionStatus {
    @SerialName("PREPARING") PREPARING,
    @SerialName("CHARGING") CHARGING,
    @SerialName("IDLE") IDLE,
    @SerialName("SUSPENDED") SUSPENDED,
    @SerialName("FINISHING") FINISHING,
    @SerialName("COMPLETED") COMPLETED;

    val displayName: String
        get() = if (this == IDLE || this == SUSPENDED) "IDLE" else name
}

@Serializable
data class StartChargingRequest(
    val chargerId: String,
    val locationId: String? = null,
    val connectorId: String,
    val connectorNumber: Int? = null,
    val connectorType: String? = null,
    val paymentMethod: String,
    val cardId: String? = null,
    val idToken: String? = null,
    val idTokenType: String? = null,
    val authMethod: String? = null,
    val idempotencyKey: String,
    val currency: String = "USD"
)

@Serializable
data class StartChargingResponse(
    val sessionId: String,
    val status: String,
    val message: String,
    val authorizationStatus: String? = null,
    val remoteStartStatus: String? = null
)

@Serializable
data class StopChargingRequest(
    val reason: String = "Remote",
    val userInitiated: Boolean = true
)

@Serializable
data class ChargingSessionReceipt(
    val sessionId: String,
    val station: String,
    val connector: String,
    val startedAt: String,
    val endedAt: String? = null,
    val energyKwh: Double = 0.0,
    val tariffPerKwh: Double = 0.0,
    val taxesUsd: Double = 0.0,
    val totalCost: Double? = null,
    val currency: String = "USD",
    val paymentMethod: String = "",
    val status: String = "",
    val costUsd: Double = 0.0,
    val idleSeconds: Long? = null,
    val idleFee: Double? = null,
    val idleFeePerMinute: Double? = null,
    val chargingCost: Double? = null,
    val regularCost: Double? = null,
    val subscriptionDiscountAmount: Double? = null,
    val subscriptionPlanCode: String? = null,
    val subscriptionPlanName: String? = null,
    val subscriptionQuotaUnit: String? = null,
    val subscriptionQuotaConsumed: Double? = null,
    val subscriptionCoveredEnergyKwh: Double? = null,
    val subscriptionUncoveredEnergyKwh: Double? = null,
    val subscriptionQuotaExhausted: Boolean? = null
)

@Serializable
data class DashboardResponse(
    val totalSessions: Int = 0,
    val energyKwh: Double = 0.0,
    val totalCostUsd: Double = 0.0,
    val co2SavedKg: Double = 0.0
)

@Serializable
data class PaymentMethod(
    val id: String,
    val brand: String = "",
    val last4: String = "",
    val expMonth: Int? = null,
    val expYear: Int? = null,
    val default: Boolean = false
)

@Serializable
data class SubscriptionPlan(
    val code: String,
    val name: String,
    val description: String = "",
    val priceUsd: Double = 0.0,
    val quota: Double? = null,
    val quotaUnit: String? = null,
    val active: Boolean = false
)

@Serializable
data class DriverNotification(
    val id: String,
    val tenantId: String = "",
    val eventId: String = "",
    val recipientRef: String = "",
    val channel: String = "IN_APP",
    val templateId: String = "",
    val subject: String? = null,
    val body: String? = null,
    val payloadJson: String? = null,
    val status: String = "DELIVERED",
    val createdAt: String = "",
    val dispatchedAt: String? = null,
    val readAt: String? = null
) {
    val displayTitle: String get() = subject?.takeIf { it.isNotBlank() } ?: "ElectraHub update"
    val displayBody: String get() = body.orEmpty()
    val isRead: Boolean get() = readAt != null
}

@Serializable
data class NotificationInboxPage(
    val items: List<DriverNotification> = emptyList(),
    val page: Int = 0,
    val size: Int = 10,
    val total: Long = 0,
    val totalPages: Int = 0,
    val unreadCount: Long = 0
)

@Serializable
data class PushDeviceRegistrationRequest(
    val deviceId: String,
    val platform: String = "android",
    val fcmToken: String,
    val provider: String = "firebase"
)

@Serializable
data class PushDeviceRegistrationResponse(
    val id: String,
    val tenantId: String,
    val userId: String,
    val deviceId: String,
    val platform: String,
    val provider: String,
    val maskedToken: String,
    val status: String,
    val lastSeenAt: String
)

@Serializable
data class AuthRequest(val email: String, val password: String)

@Serializable
data class AuthResponse(
    val accessToken: String? = null,
    val token: String? = null,
    val userId: String? = null,
    val email: String? = null,
    val name: String? = null
) {
    val bearerToken: String? get() = accessToken ?: token
}

@Serializable
data class TermsVersion(
    val version: String,
    val title: String = "Terms and Conditions",
    val body: String = ""
)

@Serializable
data class SendMessageRequest(
    val threadId: String? = null,
    val content: String,
    val context: ChatContext? = null
)

@Serializable
data class ChatContext(
    val screen: String,
    val resourceType: String? = null,
    val resourceId: String? = null,
    val chargerId: String? = null,
    val connectorId: String? = null,
    val locationId: String? = null,
    val sessionId: String? = null,
    val audience: String = "DRIVER"
)

@Serializable
data class SendMessageResponse(
    val threadId: String,
    val messageId: String
)

@Serializable
data class ChatStreamPayload(
    val type: String = "",
    val delta: String? = null,
    val message: String? = null
)

data class ChatMessage(
    val id: String,
    val role: String,
    val content: String
)
