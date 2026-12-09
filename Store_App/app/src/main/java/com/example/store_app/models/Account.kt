package com.example.store_app.models

data class UserProfile(
    val id: String,
    val fullName: String,
    val email: String,
    val role: String,
    val state: String,
    val city: String,
    val locality: String,
    val storeName: String = "",
    val emailVerified: Boolean = true,
    val avatarUrl: String = "",
) {
    val initials: String
        get() = fullName.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
    val isVendor: Boolean get() = role == "vendor" || role == "admin"
}

data class ProfileUpdate(val fullName: String, val state: String, val city: String, val locality: String)

interface AccountRepository {
    suspend fun getProfile(): ApiResult<UserProfile>
    suspend fun updateProfile(update: ProfileUpdate): ApiResult<UserProfile>
    suspend fun getOrders(): ApiResult<List<Order>>
}
