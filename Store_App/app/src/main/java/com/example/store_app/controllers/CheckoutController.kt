package com.example.store_app.controllers

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.ApiResult
import com.example.store_app.models.CartItem
import com.example.store_app.models.CartRepository
import com.example.store_app.models.OrderRepository
import com.example.store_app.models.OrderStatus
import com.example.store_app.models.Repositories
import com.example.store_app.models.ShippingAddress
import com.example.store_app.models.ShippingField
import com.example.store_app.models.ShippingValidator
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Résultat du paiement, indépendant de Stripe : le contrôleur ne connaît pas le SDK (inversion des dépendances). */
sealed interface PaymentOutcome {
    data object Completed : PaymentOutcome
    data object Canceled : PaymentOutcome
    data class Failed(val message: String) : PaymentOutcome
}

@Immutable
data class CheckoutUiState(
    val address: ShippingAddress = ShippingAddress("", "", "", "", ""),
    val items: List<CartItem> = emptyList(),
    val errors: Set<ShippingField> = emptySet(),
    val submitAttempted: Boolean = false,
    val isPaying: Boolean = false,
    val message: String? = null,
) {
    val total: Double get() = items.sumOf { it.lineTotal }
    fun showError(field: ShippingField) = submitAttempted && field in errors
}

sealed interface CheckoutEvent {
    data class PresentPayment(val clientSecret: String) : CheckoutEvent
    data class Paid(val orderId: String) : CheckoutEvent
}

@Stable
interface CheckoutActions {
    fun onFieldChange(field: ShippingField, value: String)
    fun onPay()
}

/**
 * Étapes du paiement :
 * 1. valider l'adresse ; 2. le serveur crée la commande et l'intention de paiement Stripe ;
 * 3. la vue affiche la fiche de paiement Stripe ; 4. on vérifie auprès du serveur que la commande est payée ;
 * 5. on vide le panier et on ouvre le reçu.
 */
class CheckoutController(
    private val cart: CartRepository,
    private val orders: OrderRepository,
) : ViewModel(), CheckoutActions {

    private val _state = MutableStateFlow(CheckoutUiState())
    val state: StateFlow<CheckoutUiState> = _state.asStateFlow()

    private val _events = Channel<CheckoutEvent>(Channel.BUFFERED)
    val events: Flow<CheckoutEvent> = _events.receiveAsFlow()

    private var pendingOrderId: String? = null

    init {
        // Photo du panier au moment d'ouvrir la caisse.
        viewModelScope.launch { _state.update { it.copy(items = cart.items.first()) } }
    }

    override fun onFieldChange(field: ShippingField, value: String) = _state.update { state ->
        val a = state.address
        val address = when (field) {
            ShippingField.FULL_NAME -> a.copy(fullName = value)
            ShippingField.ADDRESS -> a.copy(address = value)
            ShippingField.CITY -> a.copy(city = value)
            ShippingField.POSTAL_CODE -> a.copy(postalCode = value.uppercase())
            ShippingField.PHONE -> a.copy(phone = value)
        }
        state.copy(address = address, errors = ShippingValidator.errors(address), message = null)
    }

    override fun onPay() {
        val current = _state.value
        if (current.isPaying || current.items.isEmpty()) return // pas de double paiement

        val errors = ShippingValidator.errors(current.address)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors, submitAttempted = true) }
            return
        }

        _state.update { it.copy(isPaying = true, message = null, submitAttempted = true) }
        viewModelScope.launch {
            when (val result = orders.checkout(current.items, current.address)) {
                is ApiResult.Success -> {
                    pendingOrderId = result.data.orderId
                    _events.send(CheckoutEvent.PresentPayment(result.data.clientSecret))
                }
                is ApiResult.Failure -> _state.update { it.copy(isPaying = false, message = result.message) }
            }
        }
    }

    /** Appelé par la vue quand la fiche de paiement Stripe se ferme. */
    fun onPaymentResult(outcome: PaymentOutcome) {
        val orderId = pendingOrderId
        when (outcome) {
            PaymentOutcome.Canceled -> _state.update { it.copy(isPaying = false, message = "Paiement annulé.") }
            is PaymentOutcome.Failed -> _state.update { it.copy(isPaying = false, message = outcome.message) }
            PaymentOutcome.Completed -> if (orderId != null) confirm(orderId)
        }
    }

    /**
     * Stripe a accepté la carte. On demande au SERVEUR de le confirmer (il vérifie auprès de Stripe) :
     * c'est lui, pas le téléphone, qui fait foi. Quelques essais, car la confirmation peut prendre une seconde.
     */
    private fun confirm(orderId: String) {
        viewModelScope.launch {
            for (attempt in 0 until CONFIRM_ATTEMPTS) {
                val order = (orders.getOrder(orderId) as? ApiResult.Success)?.data
                if (order?.status == OrderStatus.PAID) break
                if (attempt < CONFIRM_ATTEMPTS - 1) delay(CONFIRM_DELAY_MS)
            }
            cart.clear()
            // Même si la confirmation tarde, le reçu s'ouvre : il affichera « en cours de confirmation ».
            _events.send(CheckoutEvent.Paid(orderId))
        }
    }

    companion object {
        private const val CONFIRM_ATTEMPTS = 4
        private const val CONFIRM_DELAY_MS = 1_500L

        val Factory = viewModelFactory { initializer { CheckoutController(Repositories.cart, Repositories.orders) } }
    }
}
