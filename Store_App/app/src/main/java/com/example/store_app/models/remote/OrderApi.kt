package com.example.store_app.models.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** Routes protégées : le jeton est ajouté par AuthInterceptor. */
interface OrderApi {

    @POST("api/orders/checkout")
    suspend fun checkout(@Body body: CheckoutRequestDto): CheckoutResponseDto

    @GET("api/orders")
    suspend fun getOrders(): List<OrderDto>

    @GET("api/orders/{id}")
    suspend fun getOrder(@Path("id") id: String): OrderDto
}
