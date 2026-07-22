package com.electrahub.driverportal

import android.app.Application
import android.provider.Settings
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.electrahub.driverportal.data.model.*
import com.electrahub.driverportal.data.repository.AppContainer
import com.electrahub.driverportal.push.PushTokenEvents
import com.electrahub.driverportal.push.PushTokenStore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class DriverPortalUiState(
    val bootstrapped: Boolean = true,
    val authenticated: Boolean = false,
    val email: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val stationError: String? = null,
    val stations: List<StationLocation> = emptyList(),
    val recentStations: List<StationLocation> = emptyList(),
    val favoriteStations: List<StationLocation> = emptyList(),
    val activeSession: LiveChargingSession? = null,
    val dashboard: DashboardResponse = DashboardResponse(),
    val history: List<ChargingSessionReceipt> = emptyList(),
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val subscriptions: List<SubscriptionPlan> = emptyList(),
    val notifications: List<DriverNotification> = emptyList(),
    val chatMessages: List<ChatMessage> = emptyList(),
    val chatThreadId: String? = null,
    val chatThinking: Boolean = false,
    val userLatitude: Double? = null,
    val userLongitude: Double? = null
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val container = AppContainer()
    private val _state = MutableStateFlow(DriverPortalUiState())
    val state: StateFlow<DriverPortalUiState> = _state
    private var streamJob: Job? = null
    private var chatStreamJob: Job? = null
    private val chatJson = Json { ignoreUnknownKeys = true }

    init {
        viewModelScope.launch {
            PushTokenEvents.tokens.collect { token ->
                if (_state.value.authenticated) {
                    registerPushDeviceWithRetry(token)
                }
            }
        }
        refreshStations()
    }

    fun login(email: String, password: String) {
        launchLoading {
            val response = container.auth.login(email, password)
            completeAuthentication(response, response.email ?: email)
        }
    }

    fun register(email: String, password: String, firstName: String, lastName: String, phoneNumber: String) {
        launchLoading {
            val response = container.auth.register(
                RegisterRequest(
                    email = email,
                    password = password,
                    firstName = firstName,
                    lastName = lastName,
                    phoneNumber = phoneNumber
                )
            )
            completeAuthentication(response, email)
        }
    }

    fun demoMode() {
        _state.update {
            it.copy(
                authenticated = true,
                email = "driver@electrahub.net",
                stations = sampleStations(),
                activeSession = sampleActiveSession(),
                dashboard = DashboardResponse(totalSessions = 12, energyKwh = 246.7, totalCostUsd = 94.18, co2SavedKg = 118.4),
                history = sampleReceipts(),
                paymentMethods = listOf(PaymentMethod("card-demo", "Visa", "4242", 12, 2028, true)),
                subscriptions = listOf(SubscriptionPlan("NEW_USER_20_OFF_500KWH_1Y", "New Driver 20% Charging Discount", "20% off eligible charging", 0.0, 500.0, "KWH", true)),
                notifications = listOf(DriverNotification(
                    id = "n1",
                    subject = "Charging update",
                    body = "Your active session is running normally.",
                    createdAt = "Now"
                ))
            )
        }
    }

    fun logout() {
        viewModelScope.launch {
            val currentLocation = _state.value.userLatitude to _state.value.userLongitude
            if (_state.value.authenticated) {
                runCatching { container.notifications.unregisterPushDevice(deviceId()) }
            }
            streamJob?.cancel()
            chatStreamJob?.cancel()
            container.setToken(null)
            _state.value = DriverPortalUiState(
                userLatitude = currentLocation.first,
                userLongitude = currentLocation.second
            )
            refreshStations()
        }
    }

    fun updateUserLocation(latitude: Double, longitude: Double) {
        _state.update { it.copy(userLatitude = latitude, userLongitude = longitude) }
        refreshStations()
    }

    fun ensurePushRegistration() {
        if (!_state.value.authenticated) return
        viewModelScope.launch {
            registerPushDeviceWithRetry()
        }
    }

    fun refreshAll() {
        refreshStations()
        if (!_state.value.authenticated) return
        viewModelScope.launch {
            refreshChargerPreferences()
            refreshActiveSession()
            refreshDashboard()
            refreshHistory()
            refreshPayments()
            refreshSubscriptions()
            refreshNotifications()
        }
    }

    fun refreshStations() = viewModelScope.launch {
        val current = _state.value
        val stationRequest = if (current.userLatitude != null && current.userLongitude != null) {
            suspend { container.stations.nearby(current.userLatitude, current.userLongitude, radiusKm = 80.0) }
        } else {
            suspend { container.stations.all() }
        }
        runCatching { stationRequest() }
            .onSuccess { stations -> _state.update { it.copy(stations = stations, stationError = null) } }
            .onFailure { keepSampleStations(it) }
    }

    fun searchStations(query: String) {
        val term = query.trim()
        if (term.isEmpty()) {
            refreshStations()
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(loading = true, stationError = null) }
            runCatching { container.stations.search(term) }
                .onSuccess { stations ->
                    _state.update { it.copy(stations = stations, loading = false, stationError = null) }
                }
                .onFailure {
                    _state.update {
                        it.copy(
                            loading = false,
                            stationError = "Unable to search chargers. Please try again."
                        )
                    }
                }
        }
    }

    fun refreshChargerPreferences() = viewModelScope.launch {
        if (!_state.value.authenticated) return@launch
        runCatching { container.chargerPreferences.preferences() }
            .onSuccess { preferences -> applyChargerPreferences(preferences) }
            .onFailure { /* Keep local cache when preference sync is unavailable. */ }
    }

    fun refreshActiveSession() = viewModelScope.launch {
        if (!_state.value.authenticated) return@launch
        runCatching { container.charging.activeSessions().firstOrNull() }
            .onSuccess { session -> _state.update { it.copy(activeSession = session) } }
            .onFailure { setError(it) }
    }

    fun startCharging(station: StationLocation, connector: ConnectorSummary) {
        if (!_state.value.authenticated) return
        val cardId = _state.value.paymentMethods
            .firstOrNull { it.default }
            ?.id
            ?: _state.value.paymentMethods.firstOrNull()?.id
        if (cardId.isNullOrBlank()) {
            _state.update { it.copy(error = "Add an active payment card before starting a card-funded session.") }
            return
        }
        recordRecentStation(station)
        launchLoading {
            container.charging.startSession(
                chargerId = station.primaryChargerId,
                locationId = station.id,
                connectorId = connector.id,
                connectorNumber = connector.id.takeLastWhile { it.isDigit() }.toIntOrNull(),
                connectorType = connector.type.name,
                paymentMethod = "CARD",
                cardId = cardId
            )
            refreshActiveSession()
            connectActiveStream()
        }
    }

    fun recordRecentStation(station: StationLocation) {
        if (!_state.value.authenticated) return
        _state.update { current ->
            val updated = (listOf(station) + current.recentStations.filterNot { it.id == station.id }).take(10)
            current.copy(recentStations = updated)
        }
        viewModelScope.launch {
            runCatching { container.chargerPreferences.recordRecent(station) }
                .onSuccess { applyChargerPreferences(it) }
        }
    }

    fun toggleFavoriteStation(station: StationLocation) {
        if (!_state.value.authenticated) return
        val shouldAdd = _state.value.favoriteStations.none { it.id == station.id }
        _state.update { current ->
            val exists = current.favoriteStations.any { it.id == station.id }
            val updated = if (exists) {
                current.favoriteStations.filterNot { it.id == station.id }
            } else {
                listOf(station) + current.favoriteStations
            }
            current.copy(favoriteStations = updated)
        }
        viewModelScope.launch {
            val result = if (shouldAdd) {
                runCatching { container.chargerPreferences.addFavorite(station) }
            } else {
                runCatching { container.chargerPreferences.removeFavorite(station.id) }
            }
            result.onSuccess { applyChargerPreferences(it) }
        }
    }

    fun stopCharging() {
        if (!_state.value.authenticated) return
        val id = _state.value.activeSession?.id ?: return
        launchLoading {
            container.charging.stopSession(id)
            refreshActiveSession()
        }
    }

    fun connectActiveStream() {
        if (!_state.value.authenticated) return
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            container.charging.activeStream().collect { event ->
                val data = event.data
                val session = container.charging.decodeSession(data)
                val sessions = container.charging.decodeSessionList(data)
                when {
                    session != null -> _state.update { it.copy(activeSession = session) }
                    sessions != null -> _state.update { it.copy(activeSession = sessions.firstOrNull()) }
                }
            }
        }
    }

    fun sendChatMessage(content: String) {
        val trimmed = content.trim()
        if (trimmed.isEmpty() || _state.value.chatThinking) return
        val current = _state.value
        val localMessage = ChatMessage("local-${System.currentTimeMillis()}", "USER", trimmed)
        _state.update { it.copy(chatMessages = it.chatMessages + localMessage, chatThinking = true) }
        viewModelScope.launch {
            runCatching {
                val activeSession = current.activeSession
                val context = ChatContext(
                    screen = if (activeSession == null) "android-driver-portal" else "liveCharging",
                    resourceType = if (activeSession == null) "driver" else "session",
                    resourceId = activeSession?.id,
                    sessionId = activeSession?.id,
                    chargerId = activeSession?.simulator?.chargerId,
                    connectorId = activeSession?.connectorId,
                    locationId = activeSession?.stationName,
                    audience = "driver"
                )
                val response = container.aiChat.sendMessage(trimmed, current.chatThreadId, context)
                val assistantMessageId = "ai-${response.messageId}"
                _state.update {
                    it.copy(
                        chatThreadId = response.threadId,
                        chatMessages = it.chatMessages + ChatMessage(assistantMessageId, "ASSISTANT", "")
                    )
                }
                connectChatStream(response.threadId, response.messageId, assistantMessageId)
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        chatMessages = it.chatMessages + ChatMessage("error-${System.currentTimeMillis()}", "ASSISTANT", error.message ?: "Unable to reach Sparky."),
                        chatThinking = false
                    )
                }
            }
        }
    }

    private fun connectChatStream(threadId: String, sinceMessageId: String, assistantMessageId: String) {
        chatStreamJob?.cancel()
        chatStreamJob = viewModelScope.launch {
            try {
                container.aiChat.messageStream(threadId, sinceMessageId).collect { event ->
                    val payload = runCatching {
                        chatJson.decodeFromString<ChatStreamPayload>(event.data)
                    }.getOrNull() ?: return@collect

                    when (payload.type.uppercase()) {
                        "TOKEN" -> appendChatText(assistantMessageId, payload.delta.orEmpty())
                        "ERROR" -> {
                            appendChatText(
                                assistantMessageId,
                                payload.message ?: "Sparky could not complete the response. Please try again."
                            )
                            _state.update { it.copy(chatThinking = false) }
                        }
                        "DONE" -> _state.update { it.copy(chatThinking = false) }
                    }
                }
            } finally {
                _state.update { it.copy(chatThinking = false) }
            }
        }
    }

    private fun appendChatText(messageId: String, text: String) {
        if (text.isBlank()) return
        _state.update { state ->
            state.copy(chatMessages = state.chatMessages.map { message ->
                if (message.id == messageId) message.copy(content = message.content + text) else message
            })
        }
    }

    private fun completeAuthentication(response: AuthResponse, email: String) {
        val token = response.bearerToken ?: error("Authentication completed without an access token")
        container.setToken(token)
        _state.update { it.copy(authenticated = true, email = email, error = null) }
        ensurePushRegistration()
        refreshAll()
        connectActiveStream()
    }

    private suspend fun refreshDashboard() {
        runCatching { container.charging.dashboard() }
            .onSuccess { dashboard -> _state.update { it.copy(dashboard = dashboard) } }
    }

    private suspend fun refreshHistory() {
        runCatching { container.charging.history() }
            .onSuccess { history -> _state.update { it.copy(history = history) } }
    }

    private suspend fun refreshPayments() {
        runCatching { container.payments.methods() }
            .onSuccess { methods -> _state.update { it.copy(paymentMethods = methods) } }
    }

    private suspend fun refreshSubscriptions() {
        runCatching { container.subscriptions.myPlans() }
            .onSuccess { subscriptions -> _state.update { it.copy(subscriptions = subscriptions) } }
    }

    private suspend fun refreshNotifications() {
        runCatching { container.notifications.notifications() }
            .onSuccess { notifications -> _state.update { it.copy(notifications = notifications) } }
    }

    private fun launchLoading(block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { block() }
                .onFailure { setError(it) }
            _state.update { it.copy(loading = false) }
        }
    }

    private fun setError(error: Throwable) {
        _state.update { it.copy(error = error.message ?: "Something went wrong") }
    }

    private suspend fun registerPushDevice(tokenOverride: String? = null) {
        val context = getApplication<Application>()
        val token = tokenOverride
            ?: PushTokenStore.read(context)
            ?: currentFirebaseToken()
        PushTokenStore.save(context, token)
        container.notifications.registerPushDevice(deviceId(), token)
    }

    private suspend fun registerPushDeviceWithRetry(tokenOverride: String? = null) {
        val delaysMs = listOf(0L, 5_000L, 30_000L)
        var lastFailure: Throwable? = null
        for (delayMs in delaysMs) {
            if (!_state.value.authenticated) return
            if (delayMs > 0) delay(delayMs)
            val result = runCatching { registerPushDevice(tokenOverride) }
            if (result.isSuccess) {
                Log.i(TAG, "Push device registration completed")
                return
            }
            lastFailure = result.exceptionOrNull()
        }
        Log.w(TAG, "Push device registration failed after retries", lastFailure)
    }

    private fun deviceId(): String =
        Settings.Secure.getString(
            getApplication<Application>().contentResolver,
            Settings.Secure.ANDROID_ID
        ).takeUnless { it.isNullOrBlank() } ?: "android-${BuildConfig.APPLICATION_ID}"

    private suspend fun currentFirebaseToken(): String = suspendCancellableCoroutine { continuation ->
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (task.isSuccessful && !task.result.isNullOrBlank()) {
                continuation.resume(task.result)
            } else {
                continuation.resumeWithException(task.exception ?: IllegalStateException("FCM token unavailable"))
            }
        }
    }

    private fun keepSampleStations(error: Throwable) {
        _state.update {
            it.copy(
                stationError = error.message ?: "Unable to load chargers."
            )
        }
    }

    private companion object {
        const val TAG = "PushNotifications"
    }

    private fun applyChargerPreferences(preferences: ChargerPreferencesResponse) {
        _state.update {
            it.copy(
                recentStations = preferences.recentStations.take(10),
                favoriteStations = preferences.favoriteStations
            )
        }
    }

    private fun sampleStations() = listOf(
        StationLocation(
            id = "US*EHB*LOC*SFO001",
            name = "San Francisco Marina",
            address = "Marina Blvd",
            city = "San Francisco",
            state = "CA",
            postalCode = "94123",
            countryCode = "US",
            latitude = 37.8079,
            longitude = -122.4313,
            connectors = listOf(ConnectorSummary("CON-SFO-001", ConnectorType.CCS2, 150, ConnectorStatus.AVAILABLE, 0.49)),
            status = StationStatus.AVAILABLE,
            operatingHours = "24/7",
            chargerIds = listOf("EH-SFO-CHG-001")
        )
    )

    private fun sampleActiveSession() = LiveChargingSession(
        id = "demo-session",
        stationId = "US*EHB*LOC*SFO001",
        stationName = "San Francisco Marina",
        connectorId = "CON-SFO-001",
        connectorType = "CCS1",
        startedAt = "2026-07-05T14:00:00Z",
        energyDeliveredKwh = 8.4,
        currentPowerKw = 44.0,
        estimatedCost = 6.85,
        status = LiveSessionStatus.CHARGING,
        idleFeeEnabled = true,
        idleFeePerMinute = 2.0,
        simulator = SimulatorAccess(
            url = "https://api.electrahub.net/ocpp-simulator-ui/?chargerId=EH-SFO-CHG-001&connectorId=CON-SFO-001&sessionId=demo-session",
            securityCode = "4821",
            chargerId = "EH-SFO-CHG-001",
            connectorId = "CON-SFO-001",
            sessionId = "demo-session"
        )
    )

    private fun sampleReceipts() = listOf(
        ChargingSessionReceipt(
            sessionId = "demo-receipt",
            station = "San Francisco Marina",
            connector = "CON-SFO-001",
            startedAt = "2026-07-05T13:00:00Z",
            endedAt = "2026-07-05T13:32:00Z",
            energyKwh = 21.2,
            tariffPerKwh = 0.49,
            taxesUsd = 0.84,
            costUsd = 11.23,
            idleSeconds = 0,
            idleFee = 0.0,
            subscriptionDiscountAmount = 2.18,
            subscriptionPlanName = "New Driver 20% Charging Discount",
            paymentMethod = "CARD",
            status = "Completed"
        )
    )
}
