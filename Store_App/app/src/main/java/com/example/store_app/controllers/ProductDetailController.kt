package com.example.store_app.controllers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.ApiResult
import com.example.store_app.models.CartItem
import com.example.store_app.models.CartRepository
import com.example.store_app.models.Product
import com.example.store_app.models.ProductRepository
import com.example.store_app.models.Repositories
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Événement ponctuel : afficher « Ajouté au panier » une seule fois (pas à chaque rotation). */
sealed interface ProductDetailEvent {
    data class AddedToCart(val quantity: Int) : ProductDetailEvent
}

/** Fiche produit. Souvent instantanée : le produit est déjà en cache depuis la liste. */
class ProductDetailController(
    private val productId: String,
    private val products: ProductRepository,
    private val cart: CartRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<LoadState<Product>>(LoadState.Loading)
    val state: StateFlow<LoadState<Product>> = _state.asStateFlow()

    private val _events = Channel<ProductDetailEvent>(Channel.BUFFERED)
    val events: Flow<ProductDetailEvent> = _events.receiveAsFlow()

    init { load(forceRefresh = false) }

    fun onRetry() {
        _state.value = LoadState.Loading
        load(forceRefresh = true)
    }

    fun onAddToCart(quantity: Int) {
        val product = (_state.value as? LoadState.Ready)?.data ?: return
        if (!product.inStock) return
        com.example.store_app.models.Repositories.activity.track("add_to_cart", product.id) // tendances + recommandations
        viewModelScope.launch {
            cart.add(
                CartItem(
                    productId = product.id,
                    name = product.name,
                    imageUrl = product.mainImageUrl,
                    unitPrice = product.price,
                    quantity = quantity,
                    maxQuantity = product.quantity,
                ),
            )
            _events.send(ProductDetailEvent.AddedToCart(quantity))
        }
    }

    private fun load(forceRefresh: Boolean) {
        viewModelScope.launch {
            _state.value = when (val result = products.getProduct(productId, forceRefresh)) {
                is ApiResult.Success -> LoadState.Ready(result.data)
                is ApiResult.Failure -> LoadState.Error(result.message)
            }
        }
    }

    companion object {
        fun factory(productId: String) = viewModelFactory {
            initializer { ProductDetailController(productId, Repositories.products, Repositories.cart) }
        }
    }
}
