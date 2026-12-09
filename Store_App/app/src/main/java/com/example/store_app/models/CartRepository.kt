package com.example.store_app.models

import kotlinx.coroutines.flow.Flow

/**
 * Panier. `items` est un Flow : chaque écran qui l'observe (badge, panier, paiement)
 * est prévenu automatiquement à chaque changement (patron Observateur).
 */
interface CartRepository {
    val items: Flow<List<CartItem>>
    suspend fun add(item: CartItem)
    suspend fun setQuantity(productId: String, quantity: Int)
    suspend fun remove(productId: String)
    suspend fun clear()
}
