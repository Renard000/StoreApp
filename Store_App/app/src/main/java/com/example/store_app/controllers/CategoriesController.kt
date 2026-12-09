package com.example.store_app.controllers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.Category
import com.example.store_app.models.CategoryRepository
import com.example.store_app.models.Repositories
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Écran « Toutes les catégories ». Les données viennent du cache déjà rempli par l'accueil : affichage instantané. */
class CategoriesController(private val repository: CategoryRepository) : ViewModel() {

    private val _state = MutableStateFlow<LoadState<List<Category>>>(LoadState.Loading)
    val state: StateFlow<LoadState<List<Category>>> = _state.asStateFlow()

    init { load(forceRefresh = false) }

    fun onRetry() {
        _state.value = LoadState.Loading
        load(forceRefresh = true)
    }

    private fun load(forceRefresh: Boolean) {
        viewModelScope.launch { _state.value = repository.getCategories(forceRefresh).toLoadState() }
    }

    companion object {
        val Factory = viewModelFactory { initializer { CategoriesController(Repositories.categories) } }
    }
}
