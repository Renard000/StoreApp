package com.example.store_app.models.remote

import com.example.store_app.models.AppNotification
import com.example.store_app.models.ApplicationStatus
import com.example.store_app.models.Fulfillment
import com.example.store_app.models.HistoryStep
import com.example.store_app.models.RefundLine
import com.example.store_app.models.RefundOptions
import com.example.store_app.models.RefundRequest
import com.example.store_app.models.RefundStatus
import com.example.store_app.models.RefundableItem
import com.example.store_app.models.VendorApplication
import com.example.store_app.models.VendorApplicationForm
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

private fun img(ref: String?) = ref?.takeIf(String::isNotBlank)?.let(::resolveMediaUrl)

// ---------------- Notifications ----------------
@Serializable
data class NotificationDto(
    @SerialName("_id") val id: String,
    val type: String = "",
    val title: String = "",
    val body: String = "",
    val createdAt: String = "",
    val read: Boolean = false,
    val data: JsonObject? = null,
) {
    fun toDomain(): AppNotification {
        fun str(key: String) = (data?.get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content
        val ids = runCatching { data?.get("productIds")?.jsonArray?.map { it.jsonPrimitive.content } }.getOrNull().orEmpty()
        return AppNotification(id, type, title, body, createdAt, read, str("applicationId"), str("refundId"), str("orderId"), ids)
    }
}

@Serializable data class CountDto(val count: Int = 0)
@Serializable data class ReadAllDto(val all: Boolean = true)

// ---------------- Dossier vendeur ----------------
@Serializable
data class HistoryDto(val status: String = "", val note: String = "", val by: String = "", val at: String = "") {
    fun toDomain() = HistoryStep(status, note, by, at)
}

@Serializable
data class AddressDto(val line1: String = "", val city: String = "", val state: String = "", val postalCode: String = "", val country: String = "Canada")

@Serializable
data class DocumentsDto(val identity: String = "", val proofOfAddress: String = "", val businessRegistration: String = "")

@Serializable
data class ApplicationBodyDto(
    val storeName: String, val description: String, val businessType: String, val legalName: String,
    val businessNumber: String, val phone: String, val address: AddressDto, val categories: List<String>,
    val documents: DocumentsDto, val acceptTerms: Boolean,
)

@Serializable
data class ApplicationDto(
    @SerialName("_id") val id: String,
    val status: String = "submitted",
    val storeName: String = "", val description: String = "", val businessType: String = "individual",
    val legalName: String = "", val businessNumber: String = "", val phone: String = "",
    val address: AddressDto = AddressDto(), val categories: List<String> = emptyList(),
    val documents: DocumentsDto = DocumentsDto(), val acceptTerms: Boolean = false,
    val missing: List<String> = emptyList(), val decisionReason: String = "",
    val history: List<HistoryDto> = emptyList(), val createdAt: String = "",
) {
    fun toDomain() = VendorApplication(
        id, ApplicationStatus.from(status),
        VendorApplicationForm(storeName, description, businessType, legalName, businessNumber, phone,
            address.line1, address.city, address.state, address.postalCode, categories,
            documents.identity, documents.proofOfAddress, documents.businessRegistration, acceptTerms),
        missing, decisionReason, history.map { it.toDomain() }, createdAt,
    )
}

fun VendorApplicationForm.toBody() = ApplicationBodyDto(
    storeName.trim(), description.trim(), businessType, legalName.trim(), businessNumber.trim(), phone.trim(),
    AddressDto(line1.trim(), city.trim(), state.trim(), postalCode.trim()), categories,
    DocumentsDto(identityDoc, addressDoc, registrationDoc), acceptTerms,
)

@Serializable data class MyApplicationDto(val application: ApplicationDto? = null)

// ---------------- Remboursements ----------------
@Serializable
data class RefundItemDto(val itemId: String, val productName: String = "", val image: String = "", val unitPrice: Double = 0.0, val quantity: Int = 0)

@Serializable
data class RefundDto(
    @SerialName("_id") val id: String,
    val orderId: String,
    val receiptNumber: String = "",
    val status: String = "requested",
    val reason: String = "",
    val details: String = "",
    val requestedAmount: Double = 0.0,
    val refundedAmount: Double = 0.0,
    val items: List<RefundItemDto> = emptyList(),
    val history: List<HistoryDto> = emptyList(),
    val createdAt: String = "",
) {
    fun toDomain() = RefundRequest(
        id, orderId, receiptNumber, RefundStatus.from(status), reason, details, requestedAmount / 100.0, refundedAmount / 100.0,
        items.map { RefundLine(it.itemId, it.productName, img(it.image), it.unitPrice / 100.0, it.quantity) },
        history.map { it.toDomain() }, createdAt,
    )
}

@Serializable data class ReasonDto(val value: String, val label: String)

@Serializable
data class RefundableItemDto(
    val itemId: String, val productName: String = "", val image: String = "", val unitPrice: Double = 0.0,
    val quantity: Int = 0, val refundableQuantity: Int = 0, val fulfillment: String = "processing",
)

@Serializable
data class RefundOptionsDto(
    val orderId: String, val receiptNumber: String = "", val open: Boolean = false, val deadline: String = "",
    val reasons: List<ReasonDto> = emptyList(), val items: List<RefundableItemDto> = emptyList(), val requests: List<RefundDto> = emptyList(),
) {
    fun toDomain() = RefundOptions(
        orderId, receiptNumber, open, deadline, reasons.map { it.value to it.label },
        items.map { RefundableItem(it.itemId, it.productName, img(it.image), it.unitPrice / 100.0, it.quantity, it.refundableQuantity, Fulfillment.from(it.fulfillment)) },
        requests.map { it.toDomain() },
    )
}

@Serializable data class RefundLineBody(val itemId: String, val quantity: Int)
@Serializable data class RefundBody(val orderId: String, val items: List<RefundLineBody>, val reason: String, val details: String)
@Serializable data class NoteBody(val note: String = "")
@Serializable data class VendorRefundBody(val action: String, val note: String, val amount: Double? = null, val restock: Boolean = false)
@Serializable data class ActivityBody(val type: String, val productId: String)

// ---------------- Retrofit ----------------
interface EngagementApi {
    @GET("api/notifications") suspend fun notifications(): List<NotificationDto>
    @GET("api/notifications/unread") suspend fun unread(): CountDto
    @POST("api/notifications/read") suspend fun readAll(@Body body: ReadAllDto = ReadAllDto()): Response<Unit>

    @GET("api/vendor-applications/me") suspend fun myApplication(): MyApplicationDto
    @POST("api/vendor-applications") suspend fun submitApplication(@Body body: ApplicationBodyDto): ApplicationDto
    @PATCH("api/vendor-applications/me") suspend fun updateApplication(@Body body: ApplicationBodyDto): ApplicationDto
    @POST("api/vendor-applications/me/withdraw") suspend fun withdrawApplication(): ApplicationDto

    @GET("api/orders/{id}/refund-options") suspend fun refundOptions(@Path("id") orderId: String): RefundOptionsDto
    @POST("api/refunds") suspend fun requestRefund(@Body body: RefundBody): List<RefundDto>
    @POST("api/refunds/{id}/escalate") suspend fun escalate(@Path("id") id: String, @Body body: NoteBody): RefundDto
    @POST("api/refunds/{id}/cancel") suspend fun cancelRefund(@Path("id") id: String, @Body body: NoteBody = NoteBody()): RefundDto
    @GET("api/vendor/refunds") suspend fun vendorRefunds(): List<RefundDto>
    @POST("api/vendor/refunds/{id}") suspend fun vendorDecide(@Path("id") id: String, @Body body: VendorRefundBody): RefundDto

    @POST("api/activity") suspend fun activity(@Body body: ActivityBody): Response<Unit>
}
