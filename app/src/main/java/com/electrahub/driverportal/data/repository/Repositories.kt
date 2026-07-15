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
            "api/v1/auth/login",
            AuthRequest(email, password),
            AuthRequest.serializer(),
            AuthResponse.serializer()
        )

    suspend fun register(email: String, password: String): AuthResponse =
        api.post(
            config.authBaseUrl,
            "api/v1/auth/register",
            AuthRequest(email, password),
            AuthRequest.serializer(),
            AuthResponse.serializer()
        )
}

class StationRepository(
    private val api: ApiClient,
    private val config: AppConfig
) {
    suspend fun nearby(latitude: Double, longitude: Double, radiusKm: Double = 25.0): List<StationLocation> =
        api.getList(
            config.stationBaseUrl,
            "api/v1/stations/nearby?lat=$latitude&lng=$longitude&radius=$radiusKm",
            StationLocation.serializer()
        )

    suspend fun all(page: Int = 0, size: Int = 50): List<StationLocation> =
        api.getList(config.stationBaseUrl, "api/v1/stations?page=$page&size=$size", StationLocation.serializer())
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
        paymentMethod: String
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
