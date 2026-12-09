package com.example.store_app.models

enum class OrderStatus { PENDING, PAID, FAILED, CANCELLED, UNKNOWN }

data class ShippingAddress(
    val fullName: String,
    val address: String,
    val city: String,
    val postalCode: String,
    val phone: String,
)

data class OrderItem(
    val productId: String,
    val name: String,
    val imageUrl: String?,
    val unitPrice: Double,
    val quantity: Int,
) {
    val lineTotal: Double get() = unitPrice * quantity
}

/** Commande telle qu'enregistrée par le serveur : c'est elle qu'affiche le reçu. */
data class Order(
    val id: String,
    val receiptNumber: String,
    val items: List<OrderItem>,
    val total: Double,
    val status: OrderStatus,
    val shippingAddress: ShippingAddress,
    val createdAt: String,
    val paidAt: String?,
)

/** Ce que le serveur renvoie pour lancer le paiement Stripe. */
data class CheckoutSession(
    val orderId: String,
    val clientSecret: String,
    val total: Double,
)
