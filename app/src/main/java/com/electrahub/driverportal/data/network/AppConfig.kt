package com.electrahub.driverportal.data.network

import com.electrahub.driverportal.BuildConfig

data class AppConfig(
    val host: String = BuildConfig.API_BASE_HOST
) {
    val authBaseUrl = "https://$host/auth"
    val paymentBaseUrl = "https://$host/payment"
    val userBaseUrl = "https://$host/user"
    val stationBaseUrl = "https://$host/station"
    val chargerBaseUrl = "https://$host/charger"
    val sessionBaseUrl = "https://$host/session"
    val subscriptionBaseUrl = "https://$host/subscription"
    val notificationBaseUrl = "https://$host/notification"
    val aiBaseUrl = "https://$host/ai"
}

