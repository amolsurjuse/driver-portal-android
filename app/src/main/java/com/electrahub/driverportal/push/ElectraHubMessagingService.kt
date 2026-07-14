package com.electrahub.driverportal.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.electrahub.driverportal.MainActivity
import com.electrahub.driverportal.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object PushTokenStore {
    private const val PREFERENCES = "electrahub_push"
    private const val TOKEN = "fcm_token"

    fun save(context: Context, token: String) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString(TOKEN, token)
            .apply()
    }

    fun read(context: Context): String? =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getString(TOKEN, null)
            ?.takeIf { it.isNotBlank() }
}

object PushTokenEvents {
    private val mutableTokens = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val tokens = mutableTokens.asSharedFlow()

    fun publish(token: String) {
        mutableTokens.tryEmit(token)
    }
}

class ElectraHubMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        PushTokenStore.save(this, token)
        PushTokenEvents.publish(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title
            ?: message.data["title"]
            ?: message.data["subject"]
            ?: "ElectraHub"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: message.data["message"]
            ?: return
        showNotification(title, body, message.data["notificationId"] ?: message.messageId)
    }

    private fun showNotification(title: String, body: String, notificationId: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Charging updates", NotificationManager.IMPORTANCE_HIGH)
        )
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = android.app.Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(android.app.Notification.BigTextStyle().bigText(body))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        manager.notify(notificationId?.hashCode() ?: body.hashCode(), notification)
    }

    private companion object {
        const val CHANNEL_ID = "charging-updates"
    }
}
