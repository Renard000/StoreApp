package com.example.store_app.controllers

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.FavoriteProduct
import com.example.store_app.models.FavoritesRepository
import com.example.store_app.models.Product
import com.example.store_app.models.Repositories
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Favoris de toute l'app (un seul contrôleur, partagé par tous les écrans).
 * Observer : chaque cœur observe `ids` ; un clic n'importe où met à jour tous les cœurs à la fois.
 */
class FavoritesController(private val repository: FavoritesRepository) : ViewModel() {

    val items: StateFlow<List<FavoriteProduct>> = repository.items
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Set : savoir si un produit est aimé coûte O(1), même avec 200 favoris. */
    val ids: StateFlow<Set<String>> = repository.items
        .map { list -> list.mapTo(HashSet(list.size)) { it.id } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    fun toggle(product: Product) {
        // Un nouveau favori est un signal fort pour les recommandations.
        if (product.id !in ids.value) Repositories.activity.track("favorite", product.id)
        viewModelScope.launch { repository.toggle(product) }
    }

    fun remove(productId: String) {
        viewModelScope.launch { repository.remove(productId) }
    }

    companion object {
        val Factory = viewModelFactory { initializer { FavoritesController(Repositories.favorites) } }
    }
}

/** Fourni une fois par MainScaffold, lu par n'importe quel composant (pas de paramètre à faire descendre partout). */
val LocalFavorites = staticCompositionLocalOf<FavoritesController> {
    error("LocalFavorites non fourni : envelopper l'écran dans MainScaffold.")
}
