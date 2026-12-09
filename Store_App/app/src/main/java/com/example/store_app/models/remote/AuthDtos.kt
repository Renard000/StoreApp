package com.example.store_app.models.remote

import com.example.store_app.models.User
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * DTO = Data Transfer Object : le format EXACT du JSON échangé avec l'API Node.js.
 * On ne les utilise jamais dans la View : on les convertit en User (modèle de l'app).
 */

@Serializable
data class SignUpRequest(val fullName: String, val email: String, val password: String)

@Serializable
data class SignInRequest(val email: String, val password: String)

/** MongoDB nomme l'identifiant "_id" : @SerialName fait la correspondance. */
@Serializable
data class UserDto(
    @SerialName("_id") val id: String,
    val fullName: String,
    val email: String,
)

/** Réponse commune de /api/signup et /api/signin : { "token": "...", "user": { ... } } */
@Serializable
data class AuthResponse(val token: String, val user: UserDto)

fun UserDto.toDomain() = User(id = id, email = email, fullName = fullName)
/** Le backend renvoie { "msg": ... } (400) ou { "error": ... } (500). */
@Serializable
data class ApiError(val msg: String? = null, val error: String? = null)

/** Réponse de /api/signup : seul "user" nous intéresse (un éventuel "token" est ignoré).**/
@Serializable
data class SignUpResponse(val user: UserDto){
}