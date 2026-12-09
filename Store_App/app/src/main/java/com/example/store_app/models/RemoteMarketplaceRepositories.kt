package com.example.store_app.models

import com.example.store_app.models.remote.ChatApi
import com.example.store_app.models.remote.FulfillmentDto
import com.example.store_app.models.remote.OpenConversationDto
import com.example.store_app.models.remote.OpenStoreDto
import com.example.store_app.models.remote.ProductBodyDto
import com.example.store_app.models.remote.SendMessageDto
import com.example.store_app.models.remote.VendorApi
import com.example.store_app.models.remote.safeApiCall
import com.example.store_app.models.remote.toDomain
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.http.Body
import retrofit2.http.POST

/** Route « ouvrir ma boutique », rangée ici pour ne pas toucher AccountApi. */
interface StoreSetupApi {
    @POST("api/me/store") suspend fun openStore(@Body body: OpenStoreDto): com.example.store_app.models.remote.UserProfileDto
}

class RemoteVendorRepository(private val api: VendorApi) : VendorRepository {

    private val setupApi: StoreSetupApi by lazy { com.example.store_app.models.remote.ApiClient.create(StoreSetupApi::class.java) }

    override suspend fun openStore(name: String, description: String) =
        safeApiCall { setupApi.openStore(OpenStoreDto(name.trim(), description.trim())).toDomain() }

    override suspend fun payoutStatus() = safeApiCall { api.payoutStatus().toDomain() }
    override suspend fun payoutOnboardingUrl() = safeApiCall { api.onboard().url }
    override suspend fun payoutDashboardUrl() = safeApiCall { api.stripeDashboard().url }
    override suspend fun earnings() = safeApiCall { api.earnings().toDomain() }
    override suspend fun dashboard() = safeApiCall { api.dashboard().toDomain() }
    override suspend fun orders() = safeApiCall { api.orders().map { it.toDomain() } }
    override suspend fun updateOrder(orderId: String, status: Fulfillment) =
        safeApiCall { api.updateOrder(orderId, FulfillmentDto(status.apiValue)).toDomain() }

    override suspend fun createProduct(draft: ProductDraft) = safeApiCall { api.createProduct(draft.toBody()).toDomain() }
    override suspend fun updateProduct(id: String, draft: ProductDraft) = safeApiCall { api.updateProduct(id, draft.toBody()).toDomain() }

    override suspend fun deleteProduct(id: String) = safeApiCall {
        val response = api.deleteProduct(id)
        if (!response.isSuccessful) throw retrofit2.HttpException(response)
    }

    override suspend fun uploadImage(bytes: ByteArray, mimeType: String) = safeApiCall {
        val body = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
        api.upload(MultipartBody.Part.createFormData("image", "photo", body)).url
    }

    private fun ProductDraft.toBody() = ProductBodyDto(name.trim(), price, quantity, description.trim(), category, subCategory, imageRefs)
}

class RemoteChatRepository(private val api: ChatApi) : ChatRepository {
    override suspend fun open(vendorId: String, productId: String?) = safeApiCall { api.open(OpenConversationDto(vendorId, productId)).toDomain() }
    override suspend fun openWithBuyer(buyerId: String) = safeApiCall { api.open(OpenConversationDto(buyerId = buyerId)).toDomain() }
    override suspend fun conversations() = safeApiCall { api.list().map { it.toDomain() } }
    override suspend fun unreadCount() = safeApiCall { api.unread().count }
    override suspend fun messages(conversationId: String, after: String?) = safeApiCall { api.messages(conversationId, after).map { it.toDomain() } }
    override suspend fun send(conversationId: String, text: String) = safeApiCall { api.send(conversationId, SendMessageDto(text.trim())).toDomain() }
}
