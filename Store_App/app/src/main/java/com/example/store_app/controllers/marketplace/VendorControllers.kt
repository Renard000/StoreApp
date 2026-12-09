package com.example.store_app.controllers.marketplace

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.controllers.LoadState
import com.example.store_app.controllers.ProductFeed
import com.example.store_app.controllers.ProductPager
import com.example.store_app.controllers.replacedBy
import com.example.store_app.controllers.toLoadState
import com.example.store_app.models.AccountRepository
import com.example.store_app.models.ApiResult
import com.example.store_app.models.Category
import com.example.store_app.models.CategoryRepository
import com.example.store_app.models.Fulfillment
import com.example.store_app.models.ProductDraft
import com.example.store_app.models.ProductQuery
import com.example.store_app.models.ProductRepository
import com.example.store_app.models.Repositories
import com.example.store_app.models.SubCategory
import com.example.store_app.models.UserProfile
import com.example.store_app.models.VendorDashboard
import com.example.store_app.models.VendorOrder
import com.example.store_app.models.VendorRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// =====================================================================
// Ouvrir sa boutique
// =====================================================================
@Immutable
data class OpenStoreUiState(
    val name: String = "",
    val description: String = "",
    val isSaving: Boolean = false,
    val error: String? = null,
) {
    val canSubmit get() = name.trim().length >= 2 && !isSaving
}

class OpenStoreController(private val vendor: VendorRepository) : ViewModel() {
    private val _state = MutableStateFlow(OpenStoreUiState())
    val state = _state.asStateFlow()
    private val _done = Channel<Unit>(Channel.BUFFERED)
    val done = _done.receiveAsFlow()

    fun onName(v: String) = _state.update { it.copy(name = v.take(60), error = null) }
    fun onDescription(v: String) = _state.update { it.copy(description = v.take(300)) }

    fun onSubmit() {
        val s = _state.value
        if (!s.canSubmit) return
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            when (val r = vendor.openStore(s.name, s.description)) {
                is ApiResult.Success -> { _state.update { it.copy(isSaving = false) }; _done.send(Unit) }
                is ApiResult.Failure -> _state.update { it.copy(isSaving = false, error = r.message) }
            }
        }
    }

    companion object { val Factory = viewModelFactory { initializer { OpenStoreController(Repositories.vendor) } } }
}

// =====================================================================
// Tableau de bord vendeur
// =====================================================================
@Immutable
data class VendorHomeUiState(
    val profile: UserProfile? = null,
    val dashboard: LoadState<VendorDashboard> = LoadState.Loading,
)

class VendorDashboardController(
    private val vendor: VendorRepository,
    private val account: AccountRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(VendorHomeUiState())
    val state = _state.asStateFlow()

    /** Appelé à chaque retour sur l'écran : les chiffres sont toujours à jour. */
    fun load() {
        viewModelScope.launch {
            (account.getProfile() as? ApiResult.Success)?.let { r -> _state.update { it.copy(profile = r.data) } }
        }
        viewModelScope.launch {
            val next = when (val r = vendor.dashboard()) {
                is ApiResult.Success -> LoadState.Ready(r.data)
                is ApiResult.Failure -> LoadState.Error(r.message)
            }
            _state.update { it.copy(dashboard = it.dashboard.replacedBy(next)) }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { VendorDashboardController(Repositories.vendor, Repositories.account) } }
    }
}

// =====================================================================
// Mes produits (vendeur)
// =====================================================================
class VendorProductsController(
    private val vendorId: String,
    products: ProductRepository,
    private val vendor: VendorRepository,
) : ViewModel() {
    private val pager = ProductPager(viewModelScope, products, ProductQuery(vendorId = vendorId, limit = 30))
    val feed: StateFlow<ProductFeed> = pager.feed

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** forceRefresh : on revient de l'éditeur, le cache de 2 min ne doit pas cacher la modification. */
    fun refresh() = pager.refresh()
    fun onLoadMore() = pager.loadMore()

    fun onDelete(productId: String) {
        viewModelScope.launch {
            when (val r = vendor.deleteProduct(productId)) {
                is ApiResult.Success -> pager.refresh()
                is ApiResult.Failure -> _messages.send(r.message)
            }
        }
    }

    companion object {
        fun factory(vendorId: String) = viewModelFactory {
            initializer { VendorProductsController(vendorId, Repositories.products, Repositories.vendor) }
        }
    }
}

// =====================================================================
// Créer / modifier un produit
// =====================================================================
@Immutable
data class ProductEditorUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val uploading: Int = 0,
    val name: String = "",
    val price: String = "",
    val quantity: String = "1",
    val description: String = "",
    val categories: List<Category> = emptyList(),
    val category: Category? = null,
    val subCategories: List<SubCategory> = emptyList(),
    val subCategory: String = "",
    /** Références serveur des photos (/uploads/x.webp). */
    val images: List<String> = emptyList(),
    val errors: Set<String> = emptySet(),
    val error: String? = null,
) {
    val canSave get() = !isLoading && !isSaving && uploading == 0
}

class ProductEditorController(
    private val productId: String?,
    private val products: ProductRepository,
    private val categoriesRepo: CategoryRepository,
    private val vendor: VendorRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ProductEditorUiState(isLoading = productId != null))
    val state = _state.asStateFlow()
    private val _saved = Channel<Unit>(Channel.BUFFERED)
    val saved = _saved.receiveAsFlow()

    init {
        viewModelScope.launch {
            val cats = (categoriesRepo.getCategories() as? ApiResult.Success)?.data.orEmpty()
            _state.update { it.copy(categories = cats) }
            if (productId == null) return@launch
            when (val r = products.getProduct(productId, forceRefresh = true)) {
                is ApiResult.Success -> {
                    val p = r.data
                    val cat = cats.firstOrNull { it.name == p.category }
                    _state.update {
                        it.copy(
                            isLoading = false, name = p.name, price = p.price.toString(), quantity = p.quantity.toString(),
                            description = p.description, category = cat, subCategory = p.subCategory,
                            // Le serveur attend les références d'origine : on retire l'URL de base ajoutée pour l'affichage.
                            images = p.imageUrls.map(::toServerRef),
                        )
                    }
                    cat?.let { loadSubCategories(it) }
                }
                is ApiResult.Failure -> _state.update { it.copy(isLoading = false, error = r.message) }
            }
        }
    }

    fun onName(v: String) = _state.update { it.copy(name = v.take(120), errors = it.errors - "name") }
    fun onPrice(v: String) = _state.update { it.copy(price = v.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(10), errors = it.errors - "price") }
    fun onQuantity(v: String) = _state.update { it.copy(quantity = v.filter(Char::isDigit).take(6), errors = it.errors - "quantity") }
    fun onDescription(v: String) = _state.update { it.copy(description = v.take(2000), errors = it.errors - "description") }

    fun onCategory(c: Category) {
        _state.update { it.copy(category = c, subCategory = "", subCategories = emptyList(), errors = it.errors - "category") }
        loadSubCategories(c)
    }

    fun onSubCategory(name: String) = _state.update { it.copy(subCategory = name, errors = it.errors - "subCategory") }

    fun onRemoveImage(ref: String) = _state.update { it.copy(images = it.images - ref) }

    /** Lit chaque photo choisie (hors du thread principal) puis l'envoie au serveur. */
    fun onImagesPicked(uris: List<Uri>, resolver: ContentResolver) {
        val room = MAX_IMAGES - _state.value.images.size
        uris.take(room).forEach { uri ->
            _state.update { it.copy(uploading = it.uploading + 1, error = null) }
            viewModelScope.launch {
                val bytes = withContext(Dispatchers.IO) { runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull() }
                val mime = resolver.getType(uri) ?: "image/jpeg"
                val result = if (bytes == null) ApiResult.Failure("Image illisible.") else vendor.uploadImage(bytes, mime)
                _state.update {
                    when (result) {
                        is ApiResult.Success -> it.copy(uploading = it.uploading - 1, images = it.images + result.data, errors = it.errors - "images")
                        is ApiResult.Failure -> it.copy(uploading = it.uploading - 1, error = result.message)
                    }
                }
            }
        }
    }

    fun onSave() {
        val s = _state.value
        if (!s.canSave) return
        val price = s.price.replace(',', '.').toDoubleOrNull()
        val qty = s.quantity.toIntOrNull()
        val errors = buildSet {
            if (s.name.trim().length < 2) add("name")
            if (price == null || price < 0) add("price")
            if (qty == null) add("quantity")
            if (s.description.trim().length < 10) add("description")
            if (s.category == null) add("category")
            if (s.subCategory.isBlank()) add("subCategory")
            if (s.images.isEmpty()) add("images")
        }
        if (errors.isNotEmpty()) { _state.update { it.copy(errors = errors) }; return }

        val draft = ProductDraft(s.name, price!!, qty!!, s.description, s.category!!.name, s.subCategory, s.images)
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val r = if (productId == null) vendor.createProduct(draft) else vendor.updateProduct(productId, draft)
            when (r) {
                is ApiResult.Success -> { _state.update { it.copy(isSaving = false) }; _saved.send(Unit) }
                is ApiResult.Failure -> _state.update { it.copy(isSaving = false, error = r.message) }
            }
        }
    }

    private fun loadSubCategories(c: Category) {
        viewModelScope.launch {
            val subs = (categoriesRepo.getSubCategories(c.id) as? ApiResult.Success)?.data.orEmpty()
            _state.update { it.copy(subCategories = subs) }
        }
    }

    private fun toServerRef(url: String): String {
        val i = url.indexOf("/uploads/")
        return if (i >= 0) url.substring(i) else url
    }

    companion object {
        const val MAX_IMAGES = 6
        fun factory(productId: String?) = viewModelFactory {
            initializer { ProductEditorController(productId, Repositories.products, Repositories.categories, Repositories.vendor) }
        }
    }
}

// =====================================================================
// Commandes reçues (vendeur)
// =====================================================================
class VendorOrdersController(
    private val vendor: VendorRepository,
    private val chat: com.example.store_app.models.ChatRepository,
) : ViewModel() {
    /** Discussion ouverte avec un client → l'écran navigue vers le chat. */
    private val _openChat = Channel<com.example.store_app.models.Conversation>(Channel.BUFFERED)
    val openChat = _openChat.receiveAsFlow()

    fun onContactBuyer(order: VendorOrder) {
        viewModelScope.launch {
            when (val r = chat.openWithBuyer(order.buyerId)) {
                is ApiResult.Success -> _openChat.send(r.data)
                is ApiResult.Failure -> _messages.send(r.message)
            }
        }
    }

    private val _orders = MutableStateFlow<LoadState<List<VendorOrder>>>(LoadState.Loading)
    val orders = _orders.asStateFlow()
    private val _updating = MutableStateFlow<Set<String>>(emptySet())
    val updating = _updating.asStateFlow()
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            val next = vendor.orders().toLoadState()
            _orders.update { it.replacedBy(next) }
        }
    }

    /** Fait avancer la commande d'une étape (préparation → expédiée → livrée). */
    fun onAdvance(order: VendorOrder) {
        val next = order.fulfillment.next ?: return
        if (order.id in _updating.value) return
        _updating.update { it + order.id }
        viewModelScope.launch {
            when (val r = vendor.updateOrder(order.id, next)) {
                is ApiResult.Success -> _orders.update { s ->
                    (s as? LoadState.Ready)?.let { ready -> LoadState.Ready(ready.data.map { if (it.id == order.id) r.data else it }) } ?: s
                }
                is ApiResult.Failure -> _messages.send(r.message)
            }
            _updating.update { it - order.id }
        }
    }

    companion object { val Factory = viewModelFactory { initializer { VendorOrdersController(Repositories.vendor, Repositories.chat) } } }
}

// =====================================================================
// Mes gains (Stripe Connect) — le vendeur est payé APRÈS la livraison
// =====================================================================
@Immutable
data class EarningsUiState(
    val status: com.example.store_app.models.PayoutStatus? = null,
    val earnings: LoadState<com.example.store_app.models.Earnings> = LoadState.Loading,
    val openingLink: Boolean = false,
)

class EarningsController(private val vendor: VendorRepository) : ViewModel() {
    private val _state = MutableStateFlow(EarningsUiState())
    val state = _state.asStateFlow()
    /** Lien Stripe à ouvrir dans le navigateur. */
    private val _openUrl = Channel<String>(Channel.BUFFERED)
    val openUrl = _openUrl.receiveAsFlow()
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Appelé à chaque retour sur l'écran : au retour de Stripe, le statut est relu. */
    fun load() {
        viewModelScope.launch {
            (vendor.payoutStatus() as? ApiResult.Success)?.let { r -> _state.update { it.copy(status = r.data) } }
        }
        viewModelScope.launch {
            val next = when (val r = vendor.earnings()) {
                is ApiResult.Success -> LoadState.Ready(r.data)
                is ApiResult.Failure -> LoadState.Error(r.message)
            }
            _state.update { it.copy(earnings = it.earnings.replacedBy(next)) }
        }
    }

    fun onConnect() = openLink { vendor.payoutOnboardingUrl() }
    fun onOpenStripeDashboard() = openLink { vendor.payoutDashboardUrl() }

    private fun openLink(fetch: suspend () -> ApiResult<String>) {
        if (_state.value.openingLink) return
        _state.update { it.copy(openingLink = true) }
        viewModelScope.launch {
            when (val r = fetch()) {
                is ApiResult.Success -> _openUrl.send(r.data)
                is ApiResult.Failure -> _messages.send(r.message)
            }
            _state.update { it.copy(openingLink = false) }
        }
    }

    companion object { val Factory = viewModelFactory { initializer { EarningsController(Repositories.vendor) } } }
}
