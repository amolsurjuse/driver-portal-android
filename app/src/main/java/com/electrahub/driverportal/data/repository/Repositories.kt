package com.electrahub.driverportal.data.repository

import com.electrahub.driverportal.data.model.*
import com.electrahub.driverportal.data.network.ApiClient
import com.electrahub.driverportal.data.network.AppConfig
import com.electrahub.driverportal.data.network.SseClient
import com.electrahub.driverportal.data.network.SseEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

class AuthRepository(
    private val api: ApiClient,
    private val config: AppConfig
) {
    suspend fun login(email: String, password: String): AuthResponse =
        api.post(
            config.authBaseUrl,
            "api/auth/login",
            AuthRequest(email, password),
            AuthRequest.serializer(),
            AuthResponse.serializer()
        )

    suspend fun register(request: RegisterRequest): AuthResponse =
        api.post(
            config.authBaseUrl,
            "api/auth/register",
            request,
            RegisterRequest.serializer(),
            AuthResponse.serializer()
        )
}

class StationRepository(
    private val api: ApiClient,
    private val config: AppConfig
) {
    suspend fun nearby(latitude: Double, longitude: Double, radiusKm: Double = 80.0): List<StationLocation> =
        discover(latitude, longitude, radiusKm)

    suspend fun all(page: Int = 0, size: Int = 50): List<StationLocation> =
        discover(limit = size, offset = page * size)

    suspend fun search(query: String, limit: Int = 50): List<StationLocation> =
        discover(search = query, limit = limit)

    private suspend fun discover(
        latitude: Double? = null,
        longitude: Double? = null,
        radiusKm: Double? = null,
        search: String? = null,
        limit: Int = 50,
        offset: Int = 0
    ): List<StationLocation> {
        val arguments = buildList {
            add("limit: $limit")
            add("offset: $offset")
            latitude?.let { add("latitude: $it") }
            longitude?.let { add("longitude: $it") }
            radiusKm?.let { add("radiusKm: $it") }
            search?.trim()?.takeIf(String::isNotEmpty)?.let {
                add("search: \"${escapeGraphQlString(it)}\"")
            }
        }.joinToString(", ")
        val query = """
            query {
              ocpiChargers($arguments) {
                countryCode chargerId chargerName status
                location {
                  ocpiLocationId name address city
                  coordinates { latitude longitude }
                }
                pricing {
                  tariffs { tariffId currency energyPrice timePrice flatFee }
                  idleFee { enabled pricePerMinute currency }
                }
                evses {
                  status
                  connectors {
                    id status available standard powerType tariffIds
                    tariffs { tariffId currency energyPrice timePrice flatFee }
                  }
                }
              }
            }
        """.trimIndent()
        val response = api.post(
            config.chargerBaseUrl,
            "graphql",
            GraphQlRequest(query),
            GraphQlRequest.serializer(),
            OcpiChargersGraphQlResponse.serializer()
        )
        if (response.errors.isNotEmpty()) {
            error(response.errors.joinToString("; ") { it.message })
        }
        return groupByLocation(response.data?.ocpiChargers.orEmpty())
    }

    private fun escapeGraphQlString(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "\\r")

    private fun groupByLocation(chargers: List<OcpiCharger>): List<StationLocation> =
        chargers
            .filter { it.location?.coordinates?.latitude != null && it.location.coordinates.longitude != null }
            .groupBy { it.location?.ocpiLocationId?.takeIf(String::isNotBlank) ?: it.chargerId }
            .map { (locationId, group) ->
                val first = group.first()
                val location = requireNotNull(first.location)
                val connectors = group.flatMap { charger -> charger.toConnectorSummaries() }
                StationLocation(
                    id = locationId,
                    name = location.name?.takeIf(String::isNotBlank) ?: first.chargerName ?: first.chargerId,
                    address = location.address ?: location.name.orEmpty(),
                    city = location.city.orEmpty(),
                    countryCode = first.countryCode,
                    latitude = requireNotNull(location.coordinates.latitude),
                    longitude = requireNotNull(location.coordinates.longitude),
                    connectors = connectors,
                    status = stationStatus(connectors, group.map { it.status }),
                    chargerIds = group.map { it.chargerId }
                )
            }

    private fun OcpiCharger.toConnectorSummaries(): List<ConnectorSummary> {
        val pricingById = pricing?.tariffs.orEmpty().associateBy { it.tariffId }
        return evses.flatMap { evse ->
            evse.connectors.map { connector ->
                val tariff = connector.tariffs.firstOrNull()
                    ?: connector.tariffIds.firstNotNullOfOrNull(pricingById::get)
                ConnectorSummary(
                    id = connector.id,
                    type = connectorType(connector.standard),
                    power = estimatedPower(connector.standard, connector.powerType),
                    status = connectorStatus(connector.status.ifBlank { evse.status }, connector.available),
                    tariffPerKwh = tariff?.energyPrice ?: 0.0,
                    currency = tariff?.currency ?: pricing?.idleFee?.currency ?: "USD",
                    timePricePerMinute = tariff?.timePrice,
                    sessionFee = tariff?.flatFee,
                    idleFeePerMinute = pricing?.idleFee?.takeIf { it.enabled }?.pricePerMinute
                )
            }
        }
    }

    private fun connectorType(standard: String): ConnectorType = when (standard.uppercase()) {
        "CHADEMO" -> ConnectorType.CHADEMO
        "IEC_62196_T2", "TYPE_2" -> ConnectorType.TYPE2
        "IEC_62196_T1", "TYPE_1" -> ConnectorType.TYPE1
        else -> ConnectorType.CCS2
    }

    private fun connectorStatus(status: String, available: Boolean?): ConnectorStatus {
        if (available == true) return ConnectorStatus.AVAILABLE
        return when (status.uppercase()) {
            "AVAILABLE" -> ConnectorStatus.AVAILABLE
            "CHARGING", "OCCUPIED", "PREPARING", "SUSPENDEDEV", "SUSPENDEDEVSE", "FINISHING", "UNAVAILABLE" -> ConnectorStatus.CHARGING
            "FAULTED", "INOPERATIVE" -> ConnectorStatus.FAULTED
            "RESERVED", "BLOCKED" -> ConnectorStatus.RESERVED
            else -> ConnectorStatus.OFFLINE
        }
    }

    private fun stationStatus(connectors: List<ConnectorSummary>, sourceStatuses: List<String>): StationStatus = when {
        connectors.any { it.status == ConnectorStatus.AVAILABLE } -> StationStatus.AVAILABLE
        connectors.any { it.status == ConnectorStatus.CHARGING || it.status == ConnectorStatus.RESERVED } -> StationStatus.OCCUPIED
        connectors.any { it.status == ConnectorStatus.FAULTED } -> StationStatus.FAULTED
        sourceStatuses.any { it.equals("AVAILABLE", ignoreCase = true) } -> StationStatus.AVAILABLE
        else -> StationStatus.OFFLINE
    }

    private fun estimatedPower(standard: String, powerType: String?): Int {
        val normalized = standard.uppercase()
        val power = powerType.orEmpty().uppercase()
        return when {
            normalized.contains("COMBO") || normalized in setOf("CCS", "CCS1", "CCS2") -> if (power.contains("AC")) 22 else 150
            normalized == "CHADEMO" -> 50
            normalized.contains("T2") || normalized == "TYPE_2" -> if (power.contains("DC")) 50 else 22
            normalized.contains("T1") || normalized == "TYPE_1" -> 7
            else -> 50
        }
    }
}

class ChargerPreferenceRepository(
    private val api: ApiClient,
    private val config: AppConfig
) {
    suspend fun preferences(): ChargerPreferencesResponse =
        api.get(config.userBaseUrl, "api/v1/charger-preferences", ChargerPreferencesResponse.serializer())

    suspend fun recordRecent(station: StationLocation): ChargerPreferencesResponse =
        api.post(
            config.userBaseUrl,
            "api/v1/charger-preferences/recent",
            station,
            StationLocation.serializer(),
            ChargerPreferencesResponse.serializer()
        )

    suspend fun addFavorite(station: StationLocation): ChargerPreferencesResponse =
        api.post(
            config.userBaseUrl,
            "api/v1/charger-preferences/favorites",
            station,
            StationLocation.serializer(),
            ChargerPreferencesResponse.serializer()
        )

    suspend fun removeFavorite(stationId: String): ChargerPreferencesResponse =
        api.delete(
            config.userBaseUrl,
            "api/v1/charger-preferences/favorites/$stationId",
            ChargerPreferencesResponse.serializer()
        )
}

class ChargingRepository(
    private val api: ApiClient,
    private val sse: SseClient,
    private val config: AppConfig
) {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    suspend fun activeSessions(): List<LiveChargingSession> =
        api.getList(config.sessionBaseUrl, "api/v1/sessions/active", LiveChargingSession.serializer())

    suspend fun startSession(
        chargerId: String,
        locationId: String?,
        connectorId: String,
        connectorNumber: Int?,
        connectorType: String?,
        paymentMethod: String,
        cardId: String?
    ): StartChargingResponse =
        api.post(
            config.sessionBaseUrl,
            "api/v1/sessions/start",
            StartChargingRequest(
                chargerId = chargerId,
                locationId = locationId,
                connectorId = connectorId,
                connectorNumber = connectorNumber,
                connectorType = connectorType,
                paymentMethod = paymentMethod,
                cardId = cardId,
                authMethod = "APP",
                idempotencyKey = UUID.randomUUID().toString()
            ),
            StartChargingRequest.serializer(),
            StartChargingResponse.serializer()
        )

    suspend fun stopSession(sessionId: String) {
        api.postNoContent(
            config.sessionBaseUrl,
            "api/v1/sessions/$sessionId/stop",
            StopChargingRequest(),
            StopChargingRequest.serializer()
        )
    }

    suspend fun dashboard(): DashboardResponse =
        api.get(config.sessionBaseUrl, "api/v1/sessions/dashboard", DashboardResponse.serializer())

    suspend fun history(page: Int = 0, size: Int = 20): List<ChargingSessionReceipt> =
        api.get(config.sessionBaseUrl, "api/v1/sessions/history?page=$page&size=$size", ListSerializer(ChargingSessionReceipt.serializer()))

    suspend fun receipt(sessionId: String): ChargingSessionReceipt =
        api.get(config.sessionBaseUrl, "api/v1/sessions/$sessionId/receipt", ChargingSessionReceipt.serializer())

    fun activeStream(): Flow<SseEvent> =
        sse.connect("${config.sessionBaseUrl}/api/v1/sessions/active/stream")

    fun decodeSession(data: String): LiveChargingSession? =
        runCatching { json.decodeFromString(LiveChargingSession.serializer(), data) }.getOrNull()

    fun decodeSessionList(data: String): List<LiveChargingSession>? =
        runCatching { json.decodeFromString(ListSerializer(LiveChargingSession.serializer()), data) }.getOrNull()
}

class PaymentRepository(
    private val api: ApiClient,
    private val config: AppConfig
) {
    suspend fun methods(): List<PaymentMethod> =
        api.getList(config.paymentBaseUrl, "api/v1/payment-methods", PaymentMethod.serializer())
}

class SubscriptionRepository(
    private val api: ApiClient,
    private val config: AppConfig
) {
    suspend fun plans(): List<SubscriptionPlan> =
        api.getList(config.subscriptionBaseUrl, "api/v1/subscriptions/plans", SubscriptionPlan.serializer())

    suspend fun myPlans(): List<SubscriptionPlan> =
        api.getList(config.subscriptionBaseUrl, "api/v1/subscriptions/me", SubscriptionPlan.serializer())
}

class NotificationRepository(
    private val api: ApiClient,
    private val config: AppConfig
) {
    suspend fun notifications(): List<DriverNotification> =
        api.get(
            config.notificationBaseUrl,
            "api/v1/me/inbox?state=all&page=0&size=10",
            NotificationInboxPage.serializer()
        ).items

    suspend fun registerPushDevice(deviceId: String, token: String): PushDeviceRegistrationResponse =
        api.post(
            config.notificationBaseUrl,
            "api/v1/push/devices",
            PushDeviceRegistrationRequest(deviceId = deviceId, fcmToken = token),
            PushDeviceRegistrationRequest.serializer(),
            PushDeviceRegistrationResponse.serializer()
        )

    suspend fun unregisterPushDevice(deviceId: String) {
        api.deleteNoContent(config.notificationBaseUrl, "api/v1/push/devices/$deviceId")
    }
}

class AiChatRepository(
    private val api: ApiClient,
    private val sse: SseClient,
    private val config: AppConfig
) {
    suspend fun sendMessage(content: String, threadId: String?, context: ChatContext?): SendMessageResponse =
        api.post(
            config.aiBaseUrl,
            "api/v1/chat/messages",
            SendMessageRequest(threadId = threadId, content = content, context = context),
            SendMessageRequest.serializer(),
            SendMessageResponse.serializer()
        )

    fun messageStream(threadId: String, sinceMessageId: String): Flow<SseEvent> =
        sse.connect("${config.aiBaseUrl}/api/v1/chat/threads/$threadId/stream?since=$sinceMessageId")
}

class AppContainer(
    private val tokenStore: TokenStore = TokenStore()
) {
    val config = AppConfig()
    private val api = ApiClient(tokenStore::token)
    private val sse = SseClient(tokenStore::token)

    val auth = AuthRepository(api, config)
    val stations = StationRepository(api, config)
    val chargerPreferences = ChargerPreferenceRepository(api, config)
    val charging = ChargingRepository(api, sse, config)
    val payments = PaymentRepository(api, config)
    val subscriptions = SubscriptionRepository(api, config)
    val notifications = NotificationRepository(api, config)
    val aiChat = AiChatRepository(api, sse, config)

    fun setToken(token: String?) = tokenStore.set(token)
    fun token(): String? = tokenStore.token()
}

class TokenStore {
    private var token: String? = null
    fun token(): String? = token
    fun set(next: String?) {
        token = next
    }
}
