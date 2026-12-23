package com.koms.app.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.koms.core.R
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ContentSyncEntryPoint {
    fun contentSyncBus(): KomsContentSyncBus
}

/**
 * Handles incoming Firebase Cloud Messaging (FCM) notifications, token refreshes,
 * and background public content sync triggers.
 * Token is never logged in full to protect user privacy.
 */
class KomsFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.i(TAG, "FCM device token refreshed (len=${token.length})")
        // Token sync to backend device_tokens endpoint runs once an authenticated session is active.
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val msgType = message.data["type"] ?: message.data["notificationType"]
        if (msgType == "PUBLIC_CONTENT_UPDATED" || msgType in setOf("ANNOUNCEMENT", "EVENT", "EVENT_UPDATE", "CMS_PAGE")) {
            runCatching {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    ContentSyncEntryPoint::class.java,
                )
                entryPoint.contentSyncBus().emit(
                    ContentSyncEvent(
                        contentType = message.data["contentType"] ?: msgType ?: "ALL",
                        action = message.data["action"] ?: "UPDATED",
                        pageKey = message.data["pageKey"]?.takeIf { it.isNotBlank() },
                        entityId = message.data["entityId"]?.takeIf { it.isNotBlank() },
                    ),
                )
            }
        }
        val title = message.notification?.title ?: message.data["title"]?.takeIf { it.isNotBlank() } ?: return
        val body = message.notification?.body ?: message.data["body"]?.takeIf { it.isNotBlank() } ?: return
        showNotification(title, body)
    }

    private fun showNotification(title: String, body: String) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "KOMS Announcements & Updates",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Official KOMS events, tournaments, and dojo updates"
            }
            manager.createNotificationChannel(channel)
        }

        val intent = (packageManager.getLaunchIntentForPackage(packageName) ?: Intent()).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(System.currentTimeMillis().toInt(), notification)
    }

    companion object {
        private const val TAG = "KomsFCM"
        const val CHANNEL_ID = "koms_general_notifications"
    }
}
