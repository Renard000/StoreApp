package com.example.store_app.models

import com.example.store_app.models.remote.CatalogApi
import com.example.store_app.models.remote.safeApiCall
import com.example.store_app.models.remote.toDomain
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Bannières venant de l'API Node.js, avec un petit cache en mémoire.
 * Revenir sur l'accueil pendant 5 minutes ne relance pas de requête : moins de réseau, moins de batterie.
 */
class RemoteBannerRepository(
    private val api: CatalogApi,
    private val clock: () -> Long = System::currentTimeMillis,
) : BannerRepository {

    private val mutex = Mutex() // deux appels simultanés = une seule requête
    private var cache: List<Banner>? = null
    private var cachedAt = 0L

    override suspend fun getBanners(forceRefresh: Boolean): ApiResult<List<Banner>> = mutex.withLock {
        val cached = cache
        if (!forceRefresh && cached != null && clock() - cachedAt < CACHE_TTL_MS) {
            return@withLock ApiResult.Success(cached)
        }

        val result = safeApiCall {
            api.getBanners()
                .map { it.toDomain() }
                .filter { it.imageUrl.isNotBlank() } // une bannière sans image ne s'affiche pas
        }
        if (result is ApiResult.Success) {
            cache = result.data
            cachedAt = clock()
        }
        result
    }

    private companion object {
        const val CACHE_TTL_MS = 5 * 60 * 1000L
    }
}
