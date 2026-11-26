package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.Locale

/**
 * Google Play compliant notification channels, runtime permission helper,
 * deep-link PendingIntent builder, and FCM topic/device-token sync for CHISPA.
 */
object ChispaNotifications {
    const val CHANNEL_PREMIERES = "chispa_estrenos"
    const val CHANNEL_CHECKIN = "chispa_checkin"
    const val CHANNEL_VIP = "chispa_vip"
    const val TOPIC_PREMIERES = "chispa_estrenos"
    const val EXTRA_DEEP_LINK_URI = "chispa_deep_link_uri"

    fun allowlistedChannelId(raw: String?): String = when (raw?.trim()) {
        CHANNEL_CHECKIN -> CHANNEL_CHECKIN
        CHANNEL_VIP -> CHANNEL_VIP
        else -> CHANNEL_PREMIERES
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_PREMIERES,
                context.getString(R.string.notif_channel_premieres_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_premieres_desc)
            },
            NotificationChannel(
                CHANNEL_CHECKIN,
                context.getString(R.string.notif_channel_checkin_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_checkin_desc)
            },
            NotificationChannel(
                CHANNEL_VIP,
                context.getString(R.string.notif_channel_vip_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_vip_desc)
            }
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    @SuppressLint("MissingPermission")
    fun showDeepLinkNotification(
        context: Context,
        channelId: String,
        title: String,
        body: String,
        deepLinkUri: String?,
        notificationId: Int = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val safeChannel = allowlistedChannelId(channelId)
        val validatedLink = deepLinkUri?.takeIf { ChispaDeepLinkParser.parse(it) != null }
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (validatedLink != null) {
                data = Uri.parse(validatedLink)
                putExtra(EXTRA_DEEP_LINK_URI, validatedLink)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, safeChannel)
            .setSmallIcon(R.drawable.ic_notification_bolt)
            .setContentTitle(title.take(100))
            .setContentText(body.take(240))
            .setStyle(NotificationCompat.BigTextStyle().bigText(body.take(240)))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(
                if (safeChannel == CHANNEL_VIP) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }.onFailure { err ->
            ChispaTelemetry.recordNonFatal("notifications", "Failed to post local notification", err)
        }
    }

    fun openSystemNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    suspend fun syncFcmTopicAndToken(
        enabled: Boolean,
        userId: String?,
        repository: ChispaRepository
    ) {
        runCatching {
            val messaging = Firebase.messaging
            if (enabled) {
                messaging.subscribeToTopic(TOPIC_PREMIERES).await()
            } else {
                messaging.unsubscribeFromTopic(TOPIC_PREMIERES).await()
            }
            if (!userId.isNullOrBlank()) {
                val token = runCatching { messaging.token.await() }.getOrNull()
                if (!token.isNullOrBlank() && token.length >= 10) {
                    val deviceId = tokenHashId(token)
                    repository.upsertDeviceNotificationToken(
                        userId = userId,
                        deviceId = deviceId,
                        fcmToken = token,
                        locale = Locale.getDefault().language.ifBlank { "es" },
                        notificationsEnabled = enabled
                    )
                }
            }
        }.onFailure { err ->
            ChispaTelemetry.recordNonFatal("fcm_sync", "FCM topic/token sync skipped", err)
        }
    }

    fun tokenHashId(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}
