package com.example.store_app.models

interface OrderRepository {
    suspend fun checkout(items: List<CartItem>, address: ShippingAddress): ApiResult<CheckoutSession>
    suspend fun getOrder(id: String): ApiResult<Order>
}
