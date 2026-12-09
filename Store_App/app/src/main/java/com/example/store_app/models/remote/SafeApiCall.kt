package com.example.store_app.models.remote

import com.example.store_app.models.ApiResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException

/**
 * Exécute un appel Retrofit et transforme toute erreur en ApiResult.Failure.
 * Écrit une seule fois, réutilisé par tous les repositories (DRY).
 */
internal suspend fun <T> safeApiCall(block: suspend () -> T): ApiResult<T> =
    withContext(Dispatchers.IO) {
        try {
            ApiResult.Success(block())
        } catch (e: CancellationException) {
            throw e // écran fermé : on laisse la coroutine s'arrêter normalement
        } catch (e: HttpException) {
            ApiResult.Failure(messageFor(e))
        } catch (e: IOException) {
            ApiResult.Failure("Impossible de joindre le serveur. Vérifiez votre connexion.")
        } catch (e: SerializationException) {
            android.util.Log.e("StoreApp/API", "JSON illisible : ${e.message}", e)
            ApiResult.Failure("Réponse inattendue du serveur.")
        }
    }

/** Lit le champ "msg" envoyé par le backend. */
private fun messageFor(e: HttpException): String {
    val body = e.response()?.errorBody()?.string()
    val message = body
        ?.let { runCatching { ApiClient.json.decodeFromString<ApiError>(it) }.getOrNull() }
        ?.msg
    return message
        ?: if (e.code() >= 500) "Erreur du serveur. Réessayez plus tard." else "Requête refusée (code ${e.code()})."
}
