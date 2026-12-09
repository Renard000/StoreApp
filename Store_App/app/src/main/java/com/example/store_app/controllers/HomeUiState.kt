package com.example.store_app.controllers

import androidx.compose.runtime.Immutable
import com.example.store_app.models.Banner
import com.example.store_app.models.Category
import com.example.store_app.models.Product

/** État de l'accueil : chaque section a son propre état, elles se chargent indépendamment. */
@Immutable
data class HomeUiState(
    val banners: LoadState<List<Banner>> = LoadState.Loading,
    val categories: LoadState<List<Category>> = LoadState.Loading,
    val popular: LoadState<List<Product>> = LoadState.Loading,
    val recommended: LoadState<List<Product>> = LoadState.Loading,
    val isRefreshing: Boolean = false,
)
