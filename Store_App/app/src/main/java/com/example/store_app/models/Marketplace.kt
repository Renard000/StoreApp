package com.example.store_app.models

/** Statut de préparation, géré par CHAQUE vendeur pour ses articles. */
enum class Fulfillment(val apiValue: String) {
    PROCESSING("processing"), SHIPPED("shipped"), DELIVERED("delivered");

    val next: Fulfillment? get() = entries.getOrNull(ordinal + 1)

    companion object {
        fun from(value: String?) = entries.firstOrNull { it.apiValue == value } ?: PROCESSING
    }
}

data class VendorDashboard(
    val productCount: Int,
    val lowStock: Int,
    val revenue: Double,
    val todayRevenue: Double,
    val unitsSold: Int,
    val orderCount: Int,
    val toShip: Int,
)

/** Commande vue par un vendeur : uniquement SES articles. */
data class VendorOrder(
    val id: String,
    val receiptNumber: String,
    val createdAt: String,
    val buyerId: String,
    val shippingAddress: ShippingAddress,
    val items: List<OrderItem>,
    val subtotal: Double,
    val fulfillment: Fulfillment,
)

/** Ce que le vendeur saisit pour créer / modifier un produit. */
data class ProductDraft(
    val name: String,
    val price: Double,
    val quantity: Int,
    val description: String,
    val category: String,
    val subCategory: String,
    /** Références renvoyées par le serveur (/uploads/x.webp) ou URL https. */
    val imageRefs: List<String>,
)

data class Conversation(
    val id: String,
    val otherId: String,
    val otherName: String,
    val iAmVendor: Boolean,
    val productId: String?,
    val productName: String,
    val productImageUrl: String?,
    val lastMessage: String,
    val lastAt: String,
    val unread: Int,
)

data class ChatMessage(
    val id: String,
    val senderId: String,
    val text: String,
    val createdAt: String,
    /** Message en cours d'envoi (affiché tout de suite, confirmé par le serveur). */
    val pending: Boolean = false,
)

/** Compte de paiement Stripe Connect du vendeur. */
data class PayoutStatus(val connected: Boolean, val payoutsEnabled: Boolean, val detailsSubmitted: Boolean, val feePercent: Double)

enum class EarningState { PENDING, DUE, PAID }

data class Earning(val orderId: String, val receiptNumber: String, val date: String, val gross: Double, val net: Double, val state: EarningState)

data class Earnings(
    val feePercent: Double,
    /** Payé par le client, pas encore livré. */
    val pending: Double,
    /** Livré, virement en cours. */
    val due: Double,
    /** Déjà viré sur le compte Stripe du vendeur. */
    val paid: Double,
    val fees: Double,
    val history: List<Earning>,
)

interface VendorRepository {
    suspend fun payoutStatus(): ApiResult<PayoutStatus>
    /** Lien vers la page Stripe sécurisée (identité + compte bancaire). */
    suspend fun payoutOnboardingUrl(): ApiResult<String>
    suspend fun payoutDashboardUrl(): ApiResult<String>
    suspend fun earnings(): ApiResult<Earnings>
    suspend fun openStore(name: String, description: String): ApiResult<UserProfile>
    suspend fun dashboard(): ApiResult<VendorDashboard>
    suspend fun orders(): ApiResult<List<VendorOrder>>
    suspend fun updateOrder(orderId: String, status: Fulfillment): ApiResult<VendorOrder>
    suspend fun createProduct(draft: ProductDraft): ApiResult<Product>
    suspend fun updateProduct(id: String, draft: ProductDraft): ApiResult<Product>
    suspend fun deleteProduct(id: String): ApiResult<Unit>
    /** Envoie une image (octets JPEG/PNG…) ; le serveur la convertit en WebP et renvoie sa référence. */
    suspend fun uploadImage(bytes: ByteArray, mimeType: String): ApiResult<String>
}

interface ChatRepository {
    suspend fun open(vendorId: String, productId: String?): ApiResult<Conversation>
    /** Côté vendeur : écrire à un client qui a commandé. */
    suspend fun openWithBuyer(buyerId: String): ApiResult<Conversation>
    suspend fun conversations(): ApiResult<List<Conversation>>
    suspend fun unreadCount(): ApiResult<Int>
    suspend fun messages(conversationId: String, after: String? = null): ApiResult<List<ChatMessage>>
    suspend fun send(conversationId: String, text: String): ApiResult<ChatMessage>
}
