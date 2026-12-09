package com.example.store_app.controllers.marketplace

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.controllers.LoadState
import com.example.store_app.controllers.replacedBy
import com.example.store_app.controllers.toLoadState
import com.example.store_app.models.ApiResult
import com.example.store_app.models.ChatMessage
import com.example.store_app.models.ChatRepository
import com.example.store_app.models.Conversation
import com.example.store_app.models.Repositories
import com.example.store_app.models.SessionStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Messagerie par « interrogation » (polling) : l'app demande les nouveaux messages toutes les
 * quelques secondes, UNIQUEMENT quand l'écran est visible (start/stop liés au cycle de vie).
 * Simple, fiable, sans serveur temps réel ; remplaçable plus tard par WebSocket sans toucher aux écrans.
 */
abstract class PollingController(private val intervalMs: Long) : ViewModel() {
    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            while (isActive) {
                poll()
                delay(intervalMs)
            }
        }
    }

    fun stop() { job?.cancel(); job = null }

    protected abstract suspend fun poll()
}

// =====================================================================
// Liste des discussions
// =====================================================================
class ConversationsController(private val chat: ChatRepository) : PollingController(intervalMs = 8_000) {
    private val _state = MutableStateFlow<LoadState<List<Conversation>>>(LoadState.Loading)
    val state = _state.asStateFlow()

    override suspend fun poll() {
        val next = chat.conversations().toLoadState()
        _state.update { it.replacedBy(next) }
    }

    fun onRetry() { _state.value = LoadState.Loading; viewModelScope.launch { poll() } }

    companion object { val Factory = viewModelFactory { initializer { ConversationsController(Repositories.chat) } } }
}

// =====================================================================
// Une discussion
// =====================================================================
@Immutable
data class ChatUiState(
    val myId: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = true,
    val draft: String = "",
    val error: String? = null,
)

class ChatController(
    private val conversationId: String,
    private val chat: ChatRepository,
    private val session: SessionStore,
) : PollingController(intervalMs = 3_000) {

    private val _state = MutableStateFlow(ChatUiState())
    val state = _state.asStateFlow()
    private val _errors = Channel<String>(Channel.BUFFERED)
    val errors = _errors.receiveAsFlow()

    init {
        viewModelScope.launch { _state.update { it.copy(myId = session.user.first()?.id.orEmpty()) } }
    }

    /** Ne demande que les messages plus récents que le dernier reçu : très peu de données par appel. */
    override suspend fun poll() {
        val last = _state.value.messages.lastOrNull { !it.pending }?.createdAt
        when (val r = chat.messages(conversationId, after = last)) {
            is ApiResult.Success -> _state.update { s ->
                val known = s.messages.mapTo(HashSet()) { it.id }
                val fresh = r.data.filter { it.id !in known }
                // Un message « en cours » est remplacé par sa version serveur (même texte, même auteur).
                val pending = s.messages.filter { it.pending && fresh.none { f -> f.text == it.text && f.senderId == it.senderId } }
                s.copy(isLoading = false, error = null, messages = s.messages.filterNot { it.pending } + fresh + pending)
            }
            is ApiResult.Failure -> _state.update { it.copy(isLoading = false, error = if (it.messages.isEmpty()) r.message else null) }
        }
    }

    fun onDraft(v: String) = _state.update { it.copy(draft = v.take(2000)) }

    /** Affichage immédiat (optimiste) puis confirmation par le serveur. */
    fun onSend() {
        val text = _state.value.draft.trim()
        if (text.isEmpty()) return
        val temp = ChatMessage("local-${System.nanoTime()}", _state.value.myId, text, "", pending = true)
        _state.update { it.copy(draft = "", messages = it.messages + temp) }
        viewModelScope.launch {
            when (val r = chat.send(conversationId, text)) {
                is ApiResult.Success -> _state.update { s ->
                    val withoutTemp = s.messages.filterNot { it.id == temp.id }
                    s.copy(messages = if (withoutTemp.any { it.id == r.data.id }) withoutTemp else withoutTemp.filterNot { it.pending && it.text == text } + r.data)
                }
                is ApiResult.Failure -> {
                    _state.update { s -> s.copy(messages = s.messages.filterNot { it.id == temp.id }, draft = text) }
                    _errors.send(r.message)
                }
            }
        }
    }

    companion object {
        fun factory(conversationId: String) = viewModelFactory {
            initializer { ChatController(conversationId, Repositories.chat, Repositories.session) }
        }
    }
}

// =====================================================================
// Boutique d'un produit + bouton « Contacter le vendeur »
// =====================================================================
@Immutable
data class SellerUiState(
    val storeName: String? = null,
    val city: String = "",
    val productCount: Int = 0,
    val isMine: Boolean = false,
    val opening: Boolean = false,
)

class SellerController(private val vendorId: String, private val chat: ChatRepository) : ViewModel() {
    private val _state = MutableStateFlow(SellerUiState())
    val state = _state.asStateFlow()
    /** Discussion ouverte → l'écran navigue vers le chat. */
    private val _opened = Channel<Conversation>(Channel.BUFFERED)
    val opened = _opened.receiveAsFlow()
    private val _errors = Channel<String>(Channel.BUFFERED)
    val errors = _errors.receiveAsFlow()

    init {
        viewModelScope.launch {
            val me = Repositories.session.user.first()?.id
            val store = (Repositories.stores.getStores() as? ApiResult.Success)?.data?.firstOrNull { it.id == vendorId }
            _state.update { it.copy(storeName = store?.name, city = store?.city.orEmpty(), productCount = store?.productCount ?: 0, isMine = me == vendorId) }
        }
    }

    fun onContact(productId: String?) {
        if (_state.value.opening || vendorId.isBlank()) return
        _state.update { it.copy(opening = true) }
        viewModelScope.launch {
            when (val r = chat.open(vendorId, productId)) {
                is ApiResult.Success -> _opened.send(r.data)
                is ApiResult.Failure -> _errors.send(r.message)
            }
            _state.update { it.copy(opening = false) }
        }
    }

    companion object {
        fun factory(vendorId: String) = viewModelFactory { initializer { SellerController(vendorId, Repositories.chat) } }
    }
}

/** Pastille de messages non lus (barre du haut de l'accueil, compte). Interroge toutes les 20 s. */
class UnreadController(private val chat: ChatRepository) : PollingController(intervalMs = 20_000) {
    private val _count = MutableStateFlow(0)
    val count = _count.asStateFlow()
    override suspend fun poll() {
        (chat.unreadCount() as? ApiResult.Success)?.let { _count.value = it.data }
    }
    companion object { val Factory = viewModelFactory { initializer { UnreadController(Repositories.chat) } } }
}
