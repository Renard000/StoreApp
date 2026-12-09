package com.example.store_app.models

import android.content.Context
import com.example.store_app.models.remote.ApiClient

/**
 * Une seule instance de chaque repository pour toute l'app (un seul cache, un seul fichier par donnée).
 * `by lazy` : créé au premier usage seulement. init() est appelé UNE fois par StoreApplication.
 */
object Repositories {
    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    val banners: BannerRepository by lazy { RemoteBannerRepository(ApiClient.catalogApi) }
    val categories: CategoryRepository by lazy { RemoteCategoryRepository(ApiClient.catalogApi) }
    val products: ProductRepository by lazy { RemoteProductRepository(ApiClient.catalogApi) }
    val stores: StoreRepository by lazy { RemoteStoreRepository(ApiClient.catalogApi) }
    val cart: CartRepository by lazy { DataStoreCartRepository(appContext, ApiClient.json) }
    val favorites: FavoritesRepository by lazy { DataStoreFavoritesRepository(appContext, ApiClient.json) }
    val orders: OrderRepository by lazy { RemoteOrderRepository(ApiClient.orderApi) }
    val account: AccountRepository by lazy { RemoteAccountRepository(ApiClient.accountApi, ApiClient.orderApi) }
    val vendor: VendorRepository by lazy { RemoteVendorRepository(ApiClient.vendorApi) }
    val chat: ChatRepository by lazy { RemoteChatRepository(ApiClient.chatApi) }
    val notifications: NotificationRepository by lazy { RemoteNotificationRepository(ApiClient.engagementApi) }
    val applications: ApplicationRepository by lazy { RemoteApplicationRepository(ApiClient.engagementApi) }
    val refunds: RefundRepository by lazy { RemoteRefundRepository(ApiClient.engagementApi) }
    val activity: ActivityTracker by lazy { RemoteActivityTracker(ApiClient.engagementApi) }
    val authExtras: AuthExtrasRepository by lazy { AuthExtrasRepository(ApiClient.authExtrasApi, session) }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext) }
    val session: SessionStore by lazy { SessionStore(appContext) }
}
