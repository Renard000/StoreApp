package com.example.store_app.controllers

import androidx.compose.runtime.Immutable
import com.example.store_app.models.Product

/**
 * Liste de produits paginée (« défilement infini »).
 * Réutilisable par tout écran qui affiche des produits : catégorie, recherche, boutique…
 */
@Immutable
data class ProductFeed(
    val items: LoadState<List<Product>> = LoadState.Loading,
    val total: Int = 0,
    val page: Int = 0,
    val canLoadMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: String? = null,
)
