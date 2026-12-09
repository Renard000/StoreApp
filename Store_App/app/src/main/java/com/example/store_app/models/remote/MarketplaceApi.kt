package com.example.store_app.models.remote

import com.example.store_app.models.ChatMessage
import com.example.store_app.models.Conversation
import com.example.store_app.models.Fulfillment
import com.example.store_app.models.OrderItem
import com.example.store_app.models.VendorDashboard
import com.example.store_app.models.VendorOrder
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

// ---------- DTO vendeur ----------
@Serializable
data class OpenStoreDto(val storeName: String, val storeDescription: String)

@Serializable
data class VendorDashboardDto(
    val productCount: Int = 0, val lowStock: Int = 0, val revenue: Long = 0, val todayRevenue: Long = 0,
    val unitsSold: Int = 0, val orderCount: Int = 0, val toShip: Int = 0,
) {
    fun toDomain() = VendorDashboard(productCount, lowStock, revenue / 100.0, todayRevenue / 100.0, unitsSold, orderCount, toShip)
}

@Serializable
data class VendorOrderItemDto(
    val productId: String, val productName: String, val image: String = "", val unitPrice: Long, val quantity: Int,
)

@Serializable
data class VendorOrderDto(
    @SerialName("_id") val id: String,
    val receiptNumber: String,
    val createdAt: String = "",
    val buyerId: String = "",
    val shippingAddress: ShippingAddressDto,
    val items: List<VendorOrderItemDto>,
    val subtotal: Long,
    val fulfillment: String = "processing",
) {
    fun toDomain() = VendorOrder(
        id = id, receiptNumber = receiptNumber, createdAt = createdAt, buyerId = buyerId,
        shippingAddress = shippingAddress.toDomain(),
        items = items.map { OrderItem(it.productId, it.productName, it.image.takeIf(String::isNotBlank)?.let(::resolveMediaUrl), it.unitPrice / 100.0, it.quantity) },
        subtotal = subtotal / 100.0,
        fulfillment = Fulfillment.from(fulfillment),
    )
}

@Serializable
data class FulfillmentDto(val status: String)

@Serializable
data class ProductBodyDto(
    val productName: String, val productPrice: Double, val quantity: Int, val description: String,
    val category: String, val subCategory: String, val images: List<String>,
)

@Serializable
data class UploadDto(val url: String)

// ---------- DTO messagerie ----------
@Serializable
data class OpenConversationDto(val vendorId: String? = null, val productId: String? = null, val buyerId: String? = null)

@Serializable
data class ConversationDto(
    @SerialName("_id") val id: String,
    val otherId: String,
    val otherName: String,
    val iAmVendor: Boolean = false,
    val productId: String? = null,
    val productName: String = "",
    val productImage: String = "",
    val lastMessage: String = "",
    val lastAt: String = "",
    val unread: Int = 0,
) {
    fun toDomain() = Conversation(
        id, otherId, otherName, iAmVendor, productId, productName,
        productImage.takeIf(String::isNotBlank)?.let(::resolveMediaUrl), lastMessage, lastAt, unread,
    )
}

@Serializable
data class MessageDto(@SerialName("_id") val id: String, val senderId: String, val text: String, val createdAt: String) {
    fun toDomain() = ChatMessage(id, senderId, text, createdAt)
}

@Serializable
data class SendMessageDto(val text: String)

@Serializable
data class UnreadDto(val count: Int = 0)

// ---------- DTO paiements vendeur ----------
@Serializable
data class PayoutStatusDto(val connected: Boolean = false, val payoutsEnabled: Boolean = false, val detailsSubmitted: Boolean = false, val feePercent: Double = 10.0) {
    fun toDomain() = com.example.store_app.models.PayoutStatus(connected, payoutsEnabled, detailsSubmitted, feePercent)
}

@Serializable
data class UrlDto(val url: String)

@Serializable
data class EarningDto(val orderId: String, val receiptNumber: String = "", val date: String = "", val gross: Long = 0, val net: Long = 0, val state: String = "pending")

@Serializable
data class EarningsDto(
    val feePercent: Double = 10.0, val pending: Long = 0, val due: Long = 0, val paid: Long = 0, val fees: Long = 0,
    val history: List<EarningDto> = emptyList(),
) {
    fun toDomain() = com.example.store_app.models.Earnings(
        feePercent, pending / 100.0, due / 100.0, paid / 100.0, fees / 100.0,
        history.map {
            com.example.store_app.models.Earning(
                it.orderId, it.receiptNumber, it.date, it.gross / 100.0, it.net / 100.0,
                when (it.state) { "paid" -> com.example.store_app.models.EarningState.PAID; "due" -> com.example.store_app.models.EarningState.DUE; else -> com.example.store_app.models.EarningState.PENDING },
            )
        },
    )
}

// ---------- Interfaces Retrofit ----------
interface VendorApi {
    @GET("api/vendor/stripe/status") suspend fun payoutStatus(): PayoutStatusDto
    @POST("api/vendor/stripe/onboard") suspend fun onboard(): UrlDto
    @POST("api/vendor/stripe/dashboard") suspend fun stripeDashboard(): UrlDto
    @GET("api/vendor/earnings") suspend fun earnings(): EarningsDto
    @GET("api/vendor/dashboard") suspend fun dashboard(): VendorDashboardDto
    @GET("api/vendor/orders") suspend fun orders(): List<VendorOrderDto>
    @PATCH("api/vendor/orders/{id}") suspend fun updateOrder(@Path("id") id: String, @Body body: FulfillmentDto): VendorOrderDto
    @POST("api/products") suspend fun createProduct(@Body body: ProductBodyDto): ProductDto
    @PATCH("api/products/{id}") suspend fun updateProduct(@Path("id") id: String, @Body body: ProductBodyDto): ProductDto
    @DELETE("api/products/{id}") suspend fun deleteProduct(@Path("id") id: String): retrofit2.Response<Unit>

    @Multipart
    @POST("api/uploads") suspend fun upload(@Part image: MultipartBody.Part): UploadDto
}

interface ChatApi {
    @POST("api/conversations") suspend fun open(@Body body: OpenConversationDto): ConversationDto
    @GET("api/conversations") suspend fun list(): List<ConversationDto>
    @GET("api/conversations/unread") suspend fun unread(): UnreadDto
    @GET("api/conversations/{id}/messages") suspend fun messages(@Path("id") id: String, @Query("after") after: String?): List<MessageDto>
    @POST("api/conversations/{id}/messages") suspend fun send(@Path("id") id: String, @Body body: SendMessageDto): MessageDto
}
