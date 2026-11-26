package com.example.data

import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale

class ChispaMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val user = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        val localStore = LocalChispaStore(applicationContext)
        val enabled = localStore.loadSnapshot().notificationsEnabled
        val repository = ChispaRepository(applicationContext)
        serviceScope.launch {
            if (token.length >= 10) {
                repository.upsertDeviceNotificationToken(
                    userId = user.uid,
                    deviceId = ChispaNotifications.tokenHashId(token),
                    fcmToken = token,
                    locale = Locale.getDefault().language.ifBlank { "es" },
                    notificationsEnabled = enabled
                )
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title
            ?: message.data["title"]
            ?: getString(R.string.app_name)
        val body = message.notification?.body
            ?: message.data["body"]
            ?: getString(R.string.notif_default_premiere_body)
        val channelId = ChispaNotifications.allowlistedChannelId(message.data["channelId"])
        val rawDeepLink = message.data["deepLink"]
            ?: message.data["seriesId"]?.takeIf { it.isNotBlank() }?.let { sid ->
                val epNum = message.data["episodeNumber"]?.toLongOrNull()
                if (epNum != null && epNum in 1L..500L) {
                    ChispaDeepLinkParser.buildEpisodeShareUrl(sid, epNum)
                } else {
                    ChispaDeepLinkParser.buildSeriesShareUrl(sid)
                }
            }

        ChispaNotifications.showDeepLinkNotification(
            context = applicationContext,
            channelId = channelId,
            title = title,
            body = body,
            deepLinkUri = rawDeepLink
        )
    }
}
