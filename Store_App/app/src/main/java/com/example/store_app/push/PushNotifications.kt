package com.example.store_app.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.store_app.MainActivity
import com.example.store_app.R
import com.example.store_app.models.ApiResult
import com.example.store_app.models.Repositories
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.resume

/** Les canaux : l'utilisateur peut couper « Commandes » sans couper « Mon compte » (réglages Android). */
object PushChannels {
    val all = listOf(
        "orders" to R.string.channel_orders,
        "refunds" to R.string.channel_refunds,
        "account" to R.string.channel_account,
        "messages" to R.string.channel_messages,
        "general" to R.string.channel_general,
    )

    fun create(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        all.forEach { (id, name) ->
            manager.createNotificationChannel(NotificationChannel(id, context.getString(name), NotificationManager.IMPORTANCE_HIGH))
        }
    }
}

/** Ouvrir une notification push mène à l'écran Notifications de l'app. */
object PushRouter {
    private val _openNotifications = MutableStateFlow(false)
    val openNotifications = _openNotifications.asStateFlow()
    fun request() { _openNotifications.value = true }
    fun consumed() { _openNotifications.value = false }
    const val EXTRA_FROM_PUSH = "from_push"
}

/**
 * Lie le téléphone au compte connecté : son jeton Firebase est envoyé au serveur,
 * qui pourra alors envoyer des notifications même quand l'app est fermée.
 */
object PushRegistrar {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun register() {
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                scope.launch { Repositories.authExtras.registerDevice(token) }
            }
        }
    }

    /** À la déconnexion : ce téléphone ne reçoit plus les notifications de ce compte. */
    suspend fun unregister() {
        val token = runCatching { kotlinx.coroutines.suspendCancellableCoroutine<String?> { cont ->
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resume(null) }
        } }.getOrNull() ?: return
        if (Repositories.authExtras.removeDevice(token) is ApiResult.Failure) return
    }
}

class StoreMessagingService : FirebaseMessagingService() {

    /** Nouveau jeton (réinstallation, mise à jour) : renvoyé au serveur si l'utilisateur est connecté. */
    override fun onNewToken(token: String) {
        if (com.example.store_app.models.TokenHolder.token != null) {
            CoroutineScope(Dispatchers.IO).launch { Repositories.authExtras.registerDevice(token) }
        }
    }

    /**
     * App OUVERTE : Android n'affiche rien tout seul, on construit la notification.
     * (App en arrière-plan : le système l'affiche automatiquement avec le canal choisi par le serveur.)
     */
    override fun onMessageReceived(message: RemoteMessage) {
        if (AppVisibility.foreground) return // déjà reçue en temps réel dans l'app (bannière + son)
        val title = message.notification?.title ?: message.data["title"] ?: return
        val body = message.notification?.body ?: message.data["body"].orEmpty()
        val channel = message.notification?.channelId ?: "general"
        show(this, title, body, channel)
    }

    companion object {
        fun show(context: Context, title: String, body: String, channel: String) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            val intent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(PushRouter.EXTRA_FROM_PUSH, true)
            val pending = PendingIntent.getActivity(context, title.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val notification = NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_notification)
                .setColor(0xFF6A5AF9.toInt())
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pending)
                .build()
            NotificationManagerCompat.from(context).notify(System.currentTimeMillis().toInt(), notification)
        }
    }
}
