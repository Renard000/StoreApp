package com.example.store_app.models

import com.example.store_app.models.remote.CatalogApi
import com.example.store_app.models.remote.safeApiCall
import com.example.store_app.models.remote.toDomain

class RemoteStoreRepository(private val api: CatalogApi) : StoreRepository {
    private val cache = TimedCache<Unit, List<Store>>(ttlMs = 5 * 60 * 1000L, maxEntries = 1)

    override suspend fun getStores(forceRefresh: Boolean) =
        cache.getOrLoad(Unit, forceRefresh) { safeApiCall { api.getStores().map { it.toDomain() } } }
}
