package com.example.store_app.models

import com.example.store_app.models.remote.CatalogApi
import com.example.store_app.models.remote.safeApiCall
import com.example.store_app.models.remote.toDomain

class RemoteProductRepository(private val api: CatalogApi) : ProductRepository {

    // Courte durée (le stock change), mémoire bornée.
    private val pageCache = TimedCache<ProductQuery, ProductPage>(ttlMs = TTL, maxEntries = 30)
    private val productCache = TimedCache<String, Product>(ttlMs = TTL, maxEntries = 100)
    private val listCache = TimedCache<String, List<Product>>(ttlMs = TTL, maxEntries = 2)

    override suspend fun getProducts(query: ProductQuery, forceRefresh: Boolean): ApiResult<ProductPage> {
        val result = pageCache.getOrLoad(query, forceRefresh) {
            safeApiCall {
                api.getProducts(
                    page = query.page,
                    limit = query.limit,
                    q = query.q,
                    category = query.category,
                    subCategory = query.subCategory,
                    vendorId = query.vendorId,
                ).toDomain()
            }
        }
        if (result is ApiResult.Success) remember(result.data.items)
        return result
    }

    override suspend fun getProduct(id: String, forceRefresh: Boolean): ApiResult<Product> =
        productCache.getOrLoad(id, forceRefresh) { safeApiCall { api.getProduct(id).toDomain() } }

    override suspend fun getPopular(forceRefresh: Boolean) =
        listCache.getOrLoad("popular", forceRefresh) { safeApiCall { api.getPopular().map { it.toDomain() } } }
            .also { if (it is ApiResult.Success) remember(it.data) }

    override suspend fun getRecommended(forceRefresh: Boolean) =
        listCache.getOrLoad("recommended", forceRefresh) { safeApiCall { api.getRecommended().map { it.toDomain() } } }
            .also { if (it is ApiResult.Success) remember(it.data) }

    /** Chaque produit vu dans une liste est gardé : sa fiche s'ouvre ensuite instantanément. */
    private suspend fun remember(products: List<Product>) = products.forEach { productCache.put(it.id, it) }

    private companion object {
        const val TTL = 2 * 60 * 1000L
    }
}
