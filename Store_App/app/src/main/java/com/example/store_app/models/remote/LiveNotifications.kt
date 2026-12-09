package com.example.store_app.models.remote

import com.example.store_app.BuildConfig
import com.example.store_app.models.AppNotification
import com.example.store_app.models.TokenHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.intOrNull
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Notifications EN TEMPS RÉEL (Server-Sent Events sur /api/me/live), sans bibliothèque en plus :
 * une connexion HTTP qui reste ouverte, le serveur y écrit chaque notification dès qu'elle existe.
 * - `unread` : pastille rouge (cloche de l'accueil, compte) toujours à jour ;
 * - `incoming` : chaque nouvelle notification (bannière + son dans l'app) ;
 * - `accountDeleted` : le compte vient d'être supprimé par l'admin → déconnexion.
 * Reconnexion automatique avec délai croissant (réseau coupé, serveur redémarré).
 */
object LiveNotifications {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    private val _unread = MutableStateFlow(0)
    val unread: StateFlow<Int> = _unread.asStateFlow()

    private val _incoming = MutableSharedFlow<AppNotification>(extraBufferCapacity = 8)
    val incoming: SharedFlow<AppNotification> = _incoming.asSharedFlow()

    private val _accountDeleted = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val accountDeleted: SharedFlow<Unit> = _accountDeleted.asSharedFlow()

    /** Pas de délai de lecture : la connexion reste ouverte (le serveur envoie un « ping » toutes les 25 s). */
    private val client by lazy { ApiClient.baseClient.newBuilder().readTimeout(0, TimeUnit.MILLISECONDS).build() }

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            var backoff = 1_000L
            while (isActive) {
                val token = TokenHolder.token
                if (token.isNullOrBlank()) { delay(2_000); continue }
                runCatching {
                    val url = BuildConfig.BASE_URL.trimEnd('/') + "/api/me/live?access_token=" + URLEncoder.encode(token, "UTF-8")
                    client.newCall(Request.Builder().url(url).header("Accept", "text/event-stream").build()).execute().use { response ->
                        if (!response.isSuccessful) error("HTTP ${response.code}")
                        backoff = 1_000L
                        val source = response.body!!.source()
                        var event = "message"
                        val data = StringBuilder()
                        while (isActive && !source.exhausted()) {
                            val line = source.readUtf8Line() ?: break
                            when {
                                line.startsWith("event:") -> event = line.substringAfter(':').trim()
                                line.startsWith("data:") -> data.append(line.substringAfter(':').trim())
                                line.isEmpty() -> { if (data.isNotEmpty()) dispatch(event, data.toString()); event = "message"; data.clear() }
                            }
                        }
                    }
                }
                delay(backoff)
                backoff = (backoff * 2).coerceAtMost(30_000L)
            }
        }
    }

    fun stop() { job?.cancel(); job = null; _unread.value = 0 }

    /** L'écran Notifications a été ouvert : tout est lu. */
    fun markAllRead() { _unread.value = 0 }

    private suspend fun dispatch(event: String, data: String) {
        when (event) {
            "unread" -> _unread.value = runCatching { ApiClient.json.parseToJsonElement(data).jsonObject["count"]?.jsonPrimitive?.intOrNull }.getOrNull() ?: 0
            "notification" -> runCatching { ApiClient.json.decodeFromString<NotificationDto>(data).toDomain() }.getOrNull()?.let {
                _unread.update { n -> n + 1 }
                _incoming.emit(it)
            }
            "account_deleted" -> _accountDeleted.emit(Unit)
        }
    }
}
