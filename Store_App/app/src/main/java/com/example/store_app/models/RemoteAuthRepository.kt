package com.example.store_app.models

import com.example.store_app.models.remote.ApiClient
import com.example.store_app.models.remote.ApiError
import com.example.store_app.models.remote.AuthApi
import com.example.store_app.models.remote.AuthResponse
import com.example.store_app.models.remote.SignInRequest
import com.example.store_app.models.remote.SignUpRequest
import com.example.store_app.models.remote.toDomain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException

/**
 * Implémentation réelle de AuthRepository : parle à l'API Node.js.
 * Le Controller et la View ne changent pas : seule la Factory choisit cette classe.
 */
class RemoteAuthRepository(
    private val api: AuthApi,
    private val session: SessionStore,
    private val json: Json = ApiClient.json,
) : AuthRepository {

    /** Les deux routes renvoient la même forme : un seul endroit pour enregistrer la session. */
    private suspend fun saveSession(response: AuthResponse): AuthResult {
        val user = response.user.toDomain()
        session.save(response.token, user)
        return AuthResult.Success(user)
    }

    override suspend fun login(email: String, password: String): AuthResult = safeCall {
        saveSession(api.signIn(SignInRequest(email, password)))
    }

    /** /api/signup ne renvoie pas de jeton : on se connecte juste après pour en obtenir un. */
    /** Crée le compte SANS ouvrir de session : l'utilisateur se connectera ensuite. */
    override suspend fun signUp(fullName: String, email: String, password: String): AuthResult = safeCall {
        val response = api.signUp(SignUpRequest(fullName, email, password))
        AuthResult.Success(response.user.toDomain())
    }

    /** Transforme toute erreur technique en AuthResult.Failure : l'app ne plante jamais. */
    private suspend fun safeCall(block: suspend () -> AuthResult): AuthResult =
        withContext(Dispatchers.IO) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e // l'écran a été fermé : on laisse la coroutine s'arrêter normalement
            } catch (e: HttpException) {
                AuthResult.Failure(messageFor(e))
            } catch (e: IOException) {
                AuthResult.Failure("Impossible de joindre le serveur. Vérifiez votre connexion.")
            } catch (e: SerializationException) {
                AuthResult.Failure("Réponse inattendue du serveur.")
            }
        }

    /** Lit le JSON d'erreur du backend et le traduit pour l'utilisateur. */
    private fun messageFor(e: HttpException): String {
        val body = e.response()?.errorBody()?.string()
        val apiError = body?.let { runCatching { json.decodeFromString<ApiError>(it) }.getOrNull() }

        return apiError?.msg
            ?: if (e.code() >= 500) "Erreur du serveur. Réessayez plus tard."
            else "Requête refusée (code ${e.code()})."
    }
}
