package com.example.store_app.models

import com.example.store_app.models.remote.ActivityBody
import com.example.store_app.models.remote.EngagementApi
import com.example.store_app.models.remote.NoteBody
import com.example.store_app.models.remote.RefundBody
import com.example.store_app.models.remote.RefundLineBody
import com.example.store_app.models.remote.VendorRefundBody
import com.example.store_app.models.remote.safeApiCall
import com.example.store_app.models.remote.toBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RemoteNotificationRepository(private val api: EngagementApi) : NotificationRepository {
    override suspend fun list() = safeApiCall { api.notifications().map { it.toDomain() } }
    override suspend fun unreadCount() = safeApiCall { api.unread().count }
    override suspend fun markAllRead() = safeApiCall { api.readAll(); Unit }
}

class RemoteApplicationRepository(private val api: EngagementApi) : ApplicationRepository {
    override suspend fun mine() = safeApiCall { api.myApplication().application?.toDomain() }
    override suspend fun submit(form: VendorApplicationForm) = safeApiCall { api.submitApplication(form.toBody()).toDomain() }
    override suspend fun update(form: VendorApplicationForm) = safeApiCall { api.updateApplication(form.toBody()).toDomain() }
    override suspend fun withdraw() = safeApiCall { api.withdrawApplication().toDomain() }
}

class RemoteRefundRepository(private val api: EngagementApi) : RefundRepository {
    override suspend fun options(orderId: String) = safeApiCall { api.refundOptions(orderId).toDomain() }
    override suspend fun request(orderId: String, items: Map<String, Int>, reason: String, details: String) = safeApiCall {
        api.requestRefund(RefundBody(orderId, items.filterValues { it > 0 }.map { RefundLineBody(it.key, it.value) }, reason, details.trim())).map { it.toDomain() }
    }
    override suspend fun escalate(refundId: String, note: String) = safeApiCall { api.escalate(refundId, NoteBody(note.trim())).toDomain() }
    override suspend fun cancel(refundId: String) = safeApiCall { api.cancelRefund(refundId).toDomain() }
    override suspend fun vendorList() = safeApiCall { api.vendorRefunds().map { it.toDomain() } }
    override suspend fun vendorApprove(refundId: String, amount: Double?, restock: Boolean, note: String) =
        safeApiCall { api.vendorDecide(refundId, VendorRefundBody("approve", note.trim(), amount, restock)).toDomain() }
    override suspend fun vendorReject(refundId: String, note: String) =
        safeApiCall { api.vendorDecide(refundId, VendorRefundBody("reject", note.trim())).toDomain() }
}

/** Envoi « tire et oublie » : jamais bloquant, une erreur réseau est ignorée (donnée de tendance, pas critique). */
class RemoteActivityTracker(private val api: EngagementApi) : ActivityTracker {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    override fun track(type: String, productId: String) {
        if (productId.isBlank()) return
        scope.launch { runCatching { api.activity(ActivityBody(type, productId)) } }
    }
}
