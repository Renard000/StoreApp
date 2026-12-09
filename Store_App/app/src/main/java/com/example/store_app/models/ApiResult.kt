package com.example.store_app.models

/**
 * Résultat générique d'un appel réseau : succès avec des données, ou échec avec un message lisible.
 * Le Controller est obligé de traiter les deux cas (le `when` ne compile pas sinon).
 */
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Failure(val message: String) : ApiResult<Nothing>
}
