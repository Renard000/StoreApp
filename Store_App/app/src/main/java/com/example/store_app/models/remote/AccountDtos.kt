package com.example.store_app.models.remote

import com.example.store_app.models.Store
import com.example.store_app.models.UserProfile
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH

@Serializable
data class UserProfileDto(
    @SerialName("_id") val id: String,
    val fullName: String,
    val email: String,
    val role: String = "buyer",
    val state: String = "",
    val city: String = "",
    val locality: String = "",
    val storeName: String = "",
    val emailVerified: Boolean = true,
    val avatarUrl: String = "",
) {
    fun toDomain() = UserProfile(id, fullName, email, role, state, city, locality, storeName, emailVerified, avatarUrl)
}

@Serializable
data class UpdateProfileDto(val fullName: String, val state: String, val city: String, val locality: String)

@Serializable
data class StoreDto(
    @SerialName("_id") val id: String,
    val name: String,
    val city: String = "",
    val productCount: Int = 0,
    val image: String = "",
    val description: String = "",
)

fun StoreDto.toDomain() = Store(
    id = id,
    name = name,
    city = city,
    productCount = productCount,
    coverImageUrl = image.takeIf(String::isNotBlank)?.let(::resolveMediaUrl),
    description = description,
)

/** Routes du compte connecté (jeton ajouté par AuthInterceptor). */
interface AccountApi {
    @GET("api/me")
    suspend fun getMe(): UserProfileDto

    @PATCH("api/me")
    suspend fun updateMe(@Body body: UpdateProfileDto): UserProfileDto
}
