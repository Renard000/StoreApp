package com.example.store_app.models

import com.example.store_app.models.remote.CatalogApi
import com.example.store_app.models.remote.safeApiCall
import com.example.store_app.models.remote.toDomain

/**
 * Catégories et sous-catégories venant de l'API, avec cache.
 * Les sous-catégories sont demandées par IDENTIFIANT de catégorie (pas par nom) :
 * renommer une catégorie dans le panneau admin ne casse rien dans l'app.
 */
class RemoteCategoryRepository(private val api: CatalogApi) : CategoryRepository {

    private val categoriesCache = TimedCache<Unit, List<Category>>(CACHE_TTL_MS, maxEntries = 1)
    private val subCategoriesCache = TimedCache<String, List<SubCategory>>(CACHE_TTL_MS, maxEntries = 20)

    override suspend fun getCategories(forceRefresh: Boolean) =
        categoriesCache.getOrLoad(Unit, forceRefresh) {
            safeApiCall { api.getCategories().map { it.toDomain() } }
        }

    override suspend fun getSubCategories(categoryId: String, forceRefresh: Boolean) =
        subCategoriesCache.getOrLoad(categoryId, forceRefresh) {
            safeApiCall { api.getSubCategories(categoryId).map { it.toDomain() } }
        }

    private companion object {
        const val CACHE_TTL_MS = 5 * 60 * 1000L
    }
}
