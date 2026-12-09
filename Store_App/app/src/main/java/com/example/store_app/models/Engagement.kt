package com.example.store_app.models

// =====================================================================
// Notifications
// =====================================================================
data class AppNotification(
    val id: String,
    val type: String,
    val title: String,
    val body: String,
    val createdAt: String,
    val read: Boolean,
    /** Pour ouvrir le bon écran au toucher. */
    val applicationId: String? = null,
    val refundId: String? = null,
    val orderId: String? = null,
    val productIds: List<String> = emptyList(),
)

interface NotificationRepository {
    suspend fun list(): ApiResult<List<AppNotification>>
    suspend fun unreadCount(): ApiResult<Int>
    suspend fun markAllRead(): ApiResult<Unit>
}

// =====================================================================
// Dossier vendeur
// =====================================================================
enum class ApplicationStatus(val api: String) {
    SUBMITTED("submitted"), UNDER_REVIEW("under_review"), NEEDS_INFO("needs_info"),
    APPROVED("approved"), REJECTED("rejected"), WITHDRAWN("withdrawn");

    val isOpen get() = this == SUBMITTED || this == UNDER_REVIEW || this == NEEDS_INFO

    companion object { fun from(v: String?) = entries.firstOrNull { it.api == v } ?: SUBMITTED }
}

data class HistoryStep(val status: String, val note: String, val by: String, val at: String)

data class VendorApplicationForm(
    val storeName: String = "",
    val description: String = "",
    val businessType: String = "individual", // individual | company
    val legalName: String = "",
    val businessNumber: String = "",
    val phone: String = "",
    val line1: String = "",
    val city: String = "",
    val state: String = "",
    val postalCode: String = "",
    val categories: List<String> = emptyList(),
    val identityDoc: String = "",
    val addressDoc: String = "",
    val registrationDoc: String = "",
    val acceptTerms: Boolean = false,
)

data class VendorApplication(
    val id: String,
    val status: ApplicationStatus,
    val form: VendorApplicationForm,
    val missing: List<String>,
    val decisionReason: String,
    val history: List<HistoryStep>,
    val createdAt: String,
)

interface ApplicationRepository {
    /** null = aucun dossier. */
    suspend fun mine(): ApiResult<VendorApplication?>
    suspend fun submit(form: VendorApplicationForm): ApiResult<VendorApplication>
    suspend fun update(form: VendorApplicationForm): ApiResult<VendorApplication>
    suspend fun withdraw(): ApiResult<VendorApplication>
}

// =====================================================================
// Remboursements
// =====================================================================
enum class RefundStatus(val api: String) {
    REQUESTED("requested"), REJECTED_BY_VENDOR("rejected_by_vendor"), ESCALATED("escalated"),
    REFUNDED("refunded"), REJECTED("rejected"), CANCELLED("cancelled"), FAILED("failed");

    companion object { fun from(v: String?) = entries.firstOrNull { it.api == v } ?: REQUESTED }
}

data class RefundLine(val itemId: String, val productName: String, val imageUrl: String?, val unitPrice: Double, val quantity: Int)

data class RefundRequest(
    val id: String,
    val orderId: String,
    val receiptNumber: String,
    val status: RefundStatus,
    val reason: String,
    val details: String,
    val requestedAmount: Double,
    val refundedAmount: Double,
    val items: List<RefundLine>,
    val history: List<HistoryStep>,
    val createdAt: String,
)

data class RefundableItem(
    val itemId: String,
    val productName: String,
    val imageUrl: String?,
    val unitPrice: Double,
    val quantity: Int,
    val refundableQuantity: Int,
    val fulfillment: Fulfillment,
)

data class RefundOptions(
    val orderId: String,
    val receiptNumber: String,
    val open: Boolean,
    val deadline: String,
    val reasons: List<Pair<String, String>>, // valeur → libellé
    val items: List<RefundableItem>,
    val requests: List<RefundRequest>,
)

interface RefundRepository {
    suspend fun options(orderId: String): ApiResult<RefundOptions>
    suspend fun request(orderId: String, items: Map<String, Int>, reason: String, details: String): ApiResult<List<RefundRequest>>
    suspend fun escalate(refundId: String, note: String): ApiResult<RefundRequest>
    suspend fun cancel(refundId: String): ApiResult<RefundRequest>
    // Vendeur
    suspend fun vendorList(): ApiResult<List<RefundRequest>>
    suspend fun vendorApprove(refundId: String, amount: Double?, restock: Boolean, note: String): ApiResult<RefundRequest>
    suspend fun vendorReject(refundId: String, note: String): ApiResult<RefundRequest>
}

/** Envoie au serveur les actions que lui seul ne voit pas (panier, favori) : nourrit les recommandations. */
interface ActivityTracker {
    fun track(type: String, productId: String)
}
