package com.example.store_app.models.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

@Serializable data class CodeBody(val code: String)
@Serializable data class VerifyResultDto(val verified: Boolean = false, val sent: Boolean = false, val resendIn: Int = 60)
@Serializable data class GoogleTokenBody(val idToken: String)
@Serializable data class DeviceBody(val token: String)

@Serializable
data class SessionUserDto(@SerialName("_id") val id: String, val fullName: String = "", val email: String = "")

@Serializable
data class GoogleSessionDto(val token: String, val user: SessionUserDto, val created: Boolean = false)

@Serializable data class DeletionHistoryDto(val status: String = "", val note: String = "", val by: String = "", val at: String = "")
@Serializable data class DeletionDto(
    @SerialName("_id") val id: String, val status: String = "pending", val reason: String = "",
    val decisionNote: String = "", val history: List<DeletionHistoryDto> = emptyList(), val createdAt: String = "",
)
@Serializable data class DeletionStateDto(val request: DeletionDto? = null, val blockers: List<String> = emptyList(), val provider: String = "password")
@Serializable data class DeletionBody(val reason: String, val password: String? = null, val confirmation: String? = null)

/** Vérification du courriel, connexion Google, appareils pour les notifications push. */
interface AuthExtrasApi {
    @POST("api/auth/email/send") suspend fun sendCode(): VerifyResultDto
    @POST("api/auth/email/verify") suspend fun verify(@Body body: CodeBody): VerifyResultDto
    @POST("api/auth/google") suspend fun google(@Body body: GoogleTokenBody): GoogleSessionDto
    @POST("api/me/devices") suspend fun registerDevice(@Body body: DeviceBody): Response<Unit>
    @POST("api/me/devices/remove") suspend fun removeDevice(@Body body: DeviceBody): Response<Unit>

    @retrofit2.http.GET("api/me/deletion") suspend fun deletion(): DeletionStateDto
    @POST("api/me/deletion") suspend fun requestDeletion(@Body body: DeletionBody): DeletionStateDto
    @POST("api/me/deletion/cancel") suspend fun cancelDeletion(): DeletionStateDto
}
