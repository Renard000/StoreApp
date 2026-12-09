package com.example.store_app.models.remote

import com.example.store_app.models.CheckoutSession
import com.example.store_app.models.Order
import com.example.store_app.models.OrderItem
import com.example.store_app.models.OrderStatus
import com.example.store_app.models.ShippingAddress
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CheckoutLineDto(val productId: String, val quantity: Int)

@Serializable
data class ShippingAddressDto(
    val fullName: String,
    val address: String,
    val city: String,
    val postalCode: String,
    val phone: String,
) {
    fun toDomain() = ShippingAddress(fullName, address, city, postalCode, phone)

    companion object {
        fun from(a: ShippingAddress) = ShippingAddressDto(a.fullName.trim(), a.address.trim(), a.city.trim(), a.postalCode.trim(), a.phone.trim())
    }
}

@Serializable
data class CheckoutRequestDto(val items: List<CheckoutLineDto>, val shippingAddress: ShippingAddressDto)

/** Le serveur compte en cents (entiers) : aucune erreur d'arrondi sur l'argent. */
@Serializable
data class CheckoutResponseDto(val orderId: String, val clientSecret: String, val total: Long)

@Serializable
data class OrderItemDto(
    val productId: String,
    val productName: String,
    val image: String = "",
    val unitPrice: Long,
    val quantity: Int,
)

@Serializable
data class OrderDto(
    @SerialName("_id") val id: String,
    val receiptNumber: String,
    val items: List<OrderItemDto>,
    val total: Long,
    val status: String,
    val shippingAddress: ShippingAddressDto,
    val createdAt: String,
    val paidAt: String? = null,
)

private fun Long.centsToDollars(): Double = this / 100.0

fun CheckoutResponseDto.toDomain() = CheckoutSession(orderId, clientSecret, total.centsToDollars())

fun OrderDto.toDomain() = Order(
    id = id,
    receiptNumber = receiptNumber,
    items = items.map {
        OrderItem(
            productId = it.productId,
            name = it.productName,
            imageUrl = it.image.takeIf(String::isNotBlank)?.let(::resolveMediaUrl),
            unitPrice = it.unitPrice.centsToDollars(),
            quantity = it.quantity,
        )
    },
    total = total.centsToDollars(),
    status = when (status) {
        "pending" -> OrderStatus.PENDING
        "paid" -> OrderStatus.PAID
        "failed" -> OrderStatus.FAILED
        "cancelled" -> OrderStatus.CANCELLED
        else -> OrderStatus.UNKNOWN
    },
    shippingAddress = shippingAddress.toDomain(),
    createdAt = createdAt,
    paidAt = paidAt,
)
