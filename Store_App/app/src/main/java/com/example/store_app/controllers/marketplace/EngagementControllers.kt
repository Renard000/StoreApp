package com.example.store_app.controllers.marketplace

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.controllers.LoadState
import com.example.store_app.controllers.replacedBy
import com.example.store_app.controllers.toLoadState
import com.example.store_app.models.AppNotification
import com.example.store_app.models.ApiResult
import com.example.store_app.models.ApplicationRepository
import com.example.store_app.models.Category
import com.example.store_app.models.NotificationRepository
import com.example.store_app.models.RefundOptions
import com.example.store_app.models.RefundRepository
import com.example.store_app.models.RefundRequest
import com.example.store_app.models.Repositories
import com.example.store_app.models.VendorApplication
import com.example.store_app.models.VendorApplicationForm
import com.example.store_app.models.VendorRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// =====================================================================
// Notifications (cloche)
// =====================================================================
class NotificationsController(private val repo: NotificationRepository) : PollingController(intervalMs = 15_000) {
    private val _items = MutableStateFlow<LoadState<List<AppNotification>>>(LoadState.Loading)
    val items = _items.asStateFlow()

    override suspend fun poll() {
        val next = repo.list().toLoadState()
        _items.update { it.replacedBy(next) }
    }

    /** Ouvrir l'écran = tout marquer comme lu (la pastille disparaît). */
    fun markAllRead() {
        com.example.store_app.models.remote.LiveNotifications.markAllRead()
        viewModelScope.launch { repo.markAllRead() }
    }

    init {
        // Nouvelle notification reçue en direct → ajoutée en tête de liste immédiatement.
        viewModelScope.launch {
            com.example.store_app.models.remote.LiveNotifications.incoming.collect { n ->
                _items.update { s ->
                    val list = (s as? LoadState.Ready)?.data.orEmpty()
                    LoadState.Ready(listOf(n) + list.filterNot { it.id == n.id })
                }
            }
        }
    }

    companion object { val Factory = viewModelFactory { initializer { NotificationsController(Repositories.notifications) } } }
}

/** Pastille de la cloche (compte, accueil). */
class NotificationBadgeController(private val repo: NotificationRepository) : PollingController(intervalMs = 60_000) {
    /** Temps réel : la pastille suit le flux /api/me/live (le sondage n'est qu'un filet de sécurité). */
    val count = com.example.store_app.models.remote.LiveNotifications.unread
    override suspend fun poll() { repo.unreadCount() }
    companion object { val Factory = viewModelFactory { initializer { NotificationBadgeController(Repositories.notifications) } } }
}

// =====================================================================
// Dossier « Devenir vendeur » : suivi + formulaire en étapes
// =====================================================================
@Immutable
data class ApplicationUiState(
    val loading: Boolean = true,
    /** Dossier existant (suivi), null = pas encore de dossier. */
    val application: VendorApplication? = null,
    /** Le formulaire est affiché (nouveau dossier, ou compléments demandés). */
    val editing: Boolean = false,
    val step: Int = 0,
    val form: VendorApplicationForm = VendorApplicationForm(),
    val categories: List<Category> = emptyList(),
    val uploading: String? = null, // quel document est en cours d'envoi
    val saving: Boolean = false,
    val error: String? = null,
    val fieldErrors: Set<String> = emptySet(),
)

class VendorApplicationController(
    private val repo: ApplicationRepository,
    private val vendor: VendorRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(ApplicationUiState())
    val state = _state.asStateFlow()
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        viewModelScope.launch {
            val cats = (Repositories.categories.getCategories() as? ApiResult.Success)?.data.orEmpty()
            _state.update { it.copy(categories = cats) }
        }
    }

    /** Relu à chaque retour sur l'écran : l'utilisateur voit l'avancement en direct. */
    fun load() {
        viewModelScope.launch {
            when (val r = repo.mine()) {
                is ApiResult.Success -> _state.update { s ->
                    val app = r.data
                    s.copy(
                        loading = false, application = app, error = null,
                        editing = if (app == null) true else s.editing && app.status == com.example.store_app.models.ApplicationStatus.NEEDS_INFO,
                        form = if (s.editing) s.form else app?.form ?: s.form,
                    )
                }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun startEditing() = _state.update { it.copy(editing = true, step = 0, form = it.application?.form ?: it.form) }
    fun startNew() = _state.update { it.copy(editing = true, step = 0, application = null, form = VendorApplicationForm()) }
    fun cancelEditing() = _state.update { it.copy(editing = it.application == null, step = 0) }
    fun edit(transform: (VendorApplicationForm) -> VendorApplicationForm) = _state.update { it.copy(form = transform(it.form), fieldErrors = emptySet()) }
    fun back() = _state.update { it.copy(step = (it.step - 1).coerceAtLeast(0)) }

    /** Étape suivante seulement si l'étape courante est complète (erreurs affichées sinon). */
    fun next() {
        val s = _state.value
        val errors = validate(s.form, s.step)
        if (errors.isNotEmpty()) { _state.update { it.copy(fieldErrors = errors) }; return }
        if (s.step < LAST_STEP) _state.update { it.copy(step = it.step + 1, fieldErrors = emptySet()) } else submit()
    }

    fun onDocumentPicked(slot: String, uri: Uri, resolver: ContentResolver) {
        _state.update { it.copy(uploading = slot) }
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull() }
            val result = if (bytes == null) ApiResult.Failure("Image illisible.") else vendor.uploadImage(bytes, resolver.getType(uri) ?: "image/jpeg")
            when (result) {
                is ApiResult.Success -> edit { f ->
                    when (slot) {
                        "identity" -> f.copy(identityDoc = result.data)
                        "address" -> f.copy(addressDoc = result.data)
                        else -> f.copy(registrationDoc = result.data)
                    }
                }
                is ApiResult.Failure -> _messages.send(result.message)
            }
            _state.update { it.copy(uploading = null) }
        }
    }

    fun withdraw() {
        viewModelScope.launch {
            when (val r = repo.withdraw()) {
                is ApiResult.Success -> _state.update { it.copy(application = r.data) }
                is ApiResult.Failure -> _messages.send(r.message)
            }
        }
    }

    private fun submit() {
        val s = _state.value
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val needsInfo = s.application?.status?.isOpen == true
            val r = if (needsInfo) repo.update(s.form) else repo.submit(s.form)
            when (r) {
                is ApiResult.Success -> {
                    _state.update { it.copy(saving = false, editing = false, step = 0, application = r.data) }
                    _messages.send(if (needsInfo) "Compléments envoyés : votre dossier repart en examen." else "Dossier envoyé ! Vous serez notifié à chaque étape.")
                }
                is ApiResult.Failure -> _state.update { it.copy(saving = false, error = r.message) }
            }
        }
    }

    private fun validate(f: VendorApplicationForm, step: Int): Set<String> = buildSet {
        when (step) {
            0 -> {
                if (f.storeName.trim().length < 2) add("storeName")
                if (f.description.trim().length < 20) add("description")
                if (f.categories.isEmpty()) add("categories")
            }
            1 -> {
                if (f.legalName.trim().length < 2) add("legalName")
                if (f.businessType == "company" && f.businessNumber.isBlank()) add("businessNumber")
                if (f.phone.filter(Char::isDigit).length < 10) add("phone")
                if (f.line1.isBlank()) add("line1")
                if (f.city.isBlank()) add("city")
                if (f.postalCode.isBlank()) add("postalCode")
            }
            2 -> {
                if (f.identityDoc.isBlank()) add("identity")
                if (f.addressDoc.isBlank()) add("address")
                if (f.businessType == "company" && f.registrationDoc.isBlank()) add("registration")
            }
            3 -> if (!f.acceptTerms) add("terms")
        }
    }

    companion object {
        const val LAST_STEP = 3
        val Factory = viewModelFactory { initializer { VendorApplicationController(Repositories.applications, Repositories.vendor) } }
    }
}

// =====================================================================
// Remboursement — côté acheteur (pour une commande)
// =====================================================================
@Immutable
data class OrderRefundUiState(
    val options: LoadState<RefundOptions> = LoadState.Loading,
    val quantities: Map<String, Int> = emptyMap(),
    val reason: String? = null,
    val details: String = "",
    val sending: Boolean = false,
    val busyRefundId: String? = null,
    /** Résultat du dernier envoi, affiché DANS la page (le snackbar peut être caché par le clavier). */
    val notice: String? = null,
    val noticeIsError: Boolean = false,
) {
    val selectedTotal: Double
        get() = (options as? LoadState.Ready)?.data?.items?.sumOf { it.unitPrice * (quantities[it.itemId] ?: 0) } ?: 0.0
    val canSend get() = !sending && reason != null && quantities.values.any { it > 0 }
}

class OrderRefundController(private val orderId: String, private val repo: RefundRepository) : ViewModel() {
    private val _state = MutableStateFlow(OrderRefundUiState())
    val state = _state.asStateFlow()
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            val next = when (val r = repo.options(orderId)) {
                is ApiResult.Success -> LoadState.Ready(r.data)
                is ApiResult.Failure -> LoadState.Error(r.message)
            }
            _state.update { it.copy(options = it.options.replacedBy(next), quantities = emptyMap()) }
        }
    }

    fun setQuantity(itemId: String, qty: Int) = _state.update { s ->
        val max = (s.options as? LoadState.Ready)?.data?.items?.firstOrNull { it.itemId == itemId }?.refundableQuantity ?: 0
        s.copy(quantities = s.quantities + (itemId to qty.coerceIn(0, max)))
    }
    fun setReason(value: String) = _state.update { it.copy(reason = value, notice = null) }
    fun setDetails(value: String) = _state.update { it.copy(details = value.take(1000), notice = null) }

    fun send() {
        val s = _state.value
        if (!s.canSend) return
        _state.update { it.copy(sending = true, notice = null) }
        viewModelScope.launch {
            when (val r = repo.request(orderId, s.quantities, s.reason!!, s.details)) {
                is ApiResult.Success -> {
                    val instant = r.data.any { it.status == com.example.store_app.models.RefundStatus.REFUNDED }
                    val msg = if (instant) "Commande annulée et remboursée : les articles n'étaient pas encore expédiés." else "Demande envoyée au vendeur. Vous serez notifié de sa réponse."
                    _state.update { it.copy(sending = false, reason = null, details = "", notice = msg, noticeIsError = false) }
                    load()
                }
                is ApiResult.Failure -> _state.update { it.copy(sending = false, notice = r.message, noticeIsError = true) }
            }
        }
    }

    fun escalate(refund: RefundRequest, note: String) = act(refund.id) { repo.escalate(refund.id, note) }
    fun cancel(refund: RefundRequest) = act(refund.id) { repo.cancel(refund.id) }

    private fun act(id: String, call: suspend () -> ApiResult<RefundRequest>) {
        _state.update { it.copy(busyRefundId = id) }
        viewModelScope.launch {
            val r = call()
            if (r is ApiResult.Failure) _messages.send(r.message)
            _state.update { it.copy(busyRefundId = null) }
            load()
        }
    }

    companion object {
        fun factory(orderId: String) = viewModelFactory { initializer { OrderRefundController(orderId, Repositories.refunds) } }
    }
}

// =====================================================================
// Remboursements — côté vendeur
// =====================================================================
class VendorRefundsController(private val repo: RefundRepository) : ViewModel() {
    private val _list = MutableStateFlow<LoadState<List<RefundRequest>>>(LoadState.Loading)
    val list = _list.asStateFlow()
    private val _busy = MutableStateFlow<String?>(null)
    val busy = _busy.asStateFlow()
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        viewModelScope.launch {
            val next = repo.vendorList().toLoadState()
            _list.update { it.replacedBy(next) }
        }
    }

    fun approve(r: RefundRequest, amount: Double?, restock: Boolean, note: String) = decide(r.id) { repo.vendorApprove(r.id, amount, restock, note) }
    fun reject(r: RefundRequest, note: String) = decide(r.id) { repo.vendorReject(r.id, note) }

    private fun decide(id: String, call: suspend () -> ApiResult<RefundRequest>) {
        _busy.value = id
        viewModelScope.launch {
            when (val r = call()) {
                is ApiResult.Success -> _messages.send(if (r.data.status == com.example.store_app.models.RefundStatus.REFUNDED) "Client remboursé." else "Réponse envoyée au client.")
                is ApiResult.Failure -> _messages.send(r.message)
            }
            _busy.value = null
            load()
        }
    }

    companion object { val Factory = viewModelFactory { initializer { VendorRefundsController(Repositories.refunds) } } }
}
