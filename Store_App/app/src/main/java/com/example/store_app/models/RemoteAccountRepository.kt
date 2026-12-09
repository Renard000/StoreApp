package com.example.store_app.models

import com.example.store_app.models.remote.AccountApi
import com.example.store_app.models.remote.OrderApi
import com.example.store_app.models.remote.UpdateProfileDto
import com.example.store_app.models.remote.safeApiCall
import com.example.store_app.models.remote.toDomain

/** Données personnelles : jamais de cache, toujours à jour. */
class RemoteAccountRepository(
    private val accountApi: AccountApi,
    private val orderApi: OrderApi,
) : AccountRepository {

    override suspend fun getProfile() = safeApiCall { accountApi.getMe().toDomain() }

    override suspend fun updateProfile(update: ProfileUpdate) = safeApiCall {
        accountApi.updateMe(UpdateProfileDto(update.fullName.trim(), update.state.trim(), update.city.trim(), update.locality.trim())).toDomain()
    }

    override suspend fun getOrders() = safeApiCall { orderApi.getOrders().map { it.toDomain() } }
}
