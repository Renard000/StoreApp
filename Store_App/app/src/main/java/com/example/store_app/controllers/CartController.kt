package com.example.store_app.controllers

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.CartItem
import com.example.store_app.models.CartRepository
import com.example.store_app.models.Repositories
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class CartUiState(
    val items: List<CartItem> = emptyList(),
    val isLoaded: Boolean = false,
) {
    val itemCount: Int get() = items.sumOf { it.quantity }
    val subtotal: Double get() = items.sumOf { it.lineTotal }
    val isEmpty: Boolean get() = isLoaded && items.isEmpty()
}

@Stable
interface CartActions {
    fun onIncrease(item: CartItem)
    fun onDecrease(item: CartItem)
    fun onRemove(item: CartItem)
}

class CartController(private val cart: CartRepository) : ViewModel(), CartActions {

    /**
     * Observateur du panier. WhileSubscribed(5 s) : l'observation s'arrête quand l'écran n'est plus affiché
     * (économie de batterie), mais survit à une rotation (qui dure moins de 5 s).
     */
    val state: StateFlow<CartUiState> = cart.items
        .map { CartUiState(items = it, isLoaded = true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CartUiState())

    override fun onIncrease(item: CartItem) = change { cart.setQuantity(item.productId, item.quantity + 1) }
    override fun onDecrease(item: CartItem) = change { cart.setQuantity(item.productId, item.quantity - 1) }
    override fun onRemove(item: CartItem) = change { cart.remove(item.productId) }

    private fun change(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    companion object {
        val Factory = viewModelFactory { initializer { CartController(Repositories.cart) } }
    }
}
