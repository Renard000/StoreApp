package com.example.store_app.controllers

import androidx.compose.runtime.Immutable
import com.example.store_app.models.ApiResult

/**
 * État d'un chargement, générique : un seul type pour les bannières, les catégories, les sous-catégories…
 * (remplace BannersState : même idée, mais réutilisable — principe DRY).
 */
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data object Empty : LoadState<Nothing>

    @Immutable
    data class Ready<T>(val data: T) : LoadState<T>

    data class Error(val message: String) : LoadState<Nothing>
}

/** Liste vide → Empty, liste remplie → Ready, échec → Error. */
fun <T> ApiResult<List<T>>.toLoadState(): LoadState<List<T>> = when (this) {
    is ApiResult.Success -> if (data.isEmpty()) LoadState.Empty else LoadState.Ready(data)
    is ApiResult.Failure -> LoadState.Error(message)
}

/**
 * Actualisation ratée alors que des données sont déjà affichées : on les garde.
 * L'utilisateur ne voit pas son écran se vider pour une coupure réseau passagère.
 */
fun <T> LoadState<T>.replacedBy(next: LoadState<T>): LoadState<T> =
    if (next is LoadState.Error && this is LoadState.Ready) this else next
