package com.example.store_app.controllers

import androidx.compose.runtime.Immutable
import com.example.store_app.models.SubCategory

/**
 * État de l'écran d'une catégorie.
 * Le nom arrive avec la navigation : le titre s'affiche immédiatement, sans attendre le réseau.
 * selectedSubCategory = null : tous les produits de la catégorie.
 */
@Immutable
data class CategoryUiState(
    val name: String,
    val bannerUrl: String? = null,
    val subCategories: LoadState<List<SubCategory>> = LoadState.Loading,
    val selectedSubCategory: String? = null,
    val products: ProductFeed = ProductFeed(),
)
