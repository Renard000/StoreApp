package com.example.store_app.models.remote

import kotlinx.serialization.Serializable

/**
 * Article du panier. @Serializable : le panier est enregistré sur le téléphone et survit à la fermeture de l'app.
 * Le prix ici sert uniquement à l'AFFICHAGE : le serveur recalcule le vrai montant au paiement.
 */
@Serializable
data class CartItem(
    val productId: String,
    val name: String,
    val imageUrl: String?,
    val unitPrice: Double,
    val quantity: Int,
    val maxQuantity: Int, // stock connu au moment de l'ajout
) {
    val lineTotal: Double get() = unitPrice * quantity
}
