package com.example.store_app.models

/** Contrat d'accès aux bannières : le Controller ne sait pas d'où viennent les données. */
interface BannerRepository {
    suspend fun getBanners(forceRefresh: Boolean = false): ApiResult<List<Banner>>
}
