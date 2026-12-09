package com.example.store_app.models

/** Une boutique = un vendeur de la marketplace. */
data class Store(
    val id: String,
    val name: String,
    val city: String,
    val productCount: Int,
    val coverImageUrl: String?,
    val description: String = "",
) {
    val initials: String
        get() = name.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
}

interface StoreRepository {
    suspend fun getStores(forceRefresh: Boolean = false): ApiResult<List<Store>>
}
