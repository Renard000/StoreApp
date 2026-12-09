package com.example.store_app.models

import com.example.store_app.models.remote.AuthExtrasApi
import com.example.store_app.models.remote.CodeBody
import com.example.store_app.models.remote.DeviceBody
import com.example.store_app.models.remote.GoogleTokenBody
import com.example.store_app.models.remote.safeApiCall

/** Résultat d'une connexion Google : compte créé ou existant. */
data class GoogleSignIn(val created: Boolean)

class AuthExtrasRepository(private val api: AuthExtrasApi, private val session: SessionStore) {
    suspend fun sendCode() = safeApiCall { api.sendCode() }
    suspend fun verify(code: String) = safeApiCall { api.verify(CodeBody(code)).verified }

    /** Échange le jeton Google contre une session StoreApp, enregistrée comme une connexion classique. */
    suspend fun signInWithGoogle(idToken: String): ApiResult<GoogleSignIn> = when (val r = safeApiCall { api.google(GoogleTokenBody(idToken)) }) {
        is ApiResult.Success -> {
            session.save(r.data.token, User(id = r.data.user.id, email = r.data.user.email, fullName = r.data.user.fullName))
            ApiResult.Success(GoogleSignIn(r.data.created))
        }
        is ApiResult.Failure -> r
    }

    suspend fun deletion() = safeApiCall { api.deletion() }
    suspend fun requestDeletion(reason: String, password: String?, confirmation: String?) =
        safeApiCall { api.requestDeletion(com.example.store_app.models.remote.DeletionBody(reason.trim(), password, confirmation)) }
    suspend fun cancelDeletion() = safeApiCall { api.cancelDeletion() }

    suspend fun registerDevice(token: String) = safeApiCall { api.registerDevice(DeviceBody(token)); Unit }
    suspend fun removeDevice(token: String) = safeApiCall { api.removeDevice(DeviceBody(token)); Unit }
}
