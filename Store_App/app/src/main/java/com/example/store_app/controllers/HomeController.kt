package com.example.store_app.controllers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.Banner
import com.example.store_app.models.BannerRepository
import com.example.store_app.models.CategoryRepository
import com.example.store_app.models.ProductRepository
import com.example.store_app.models.Repositories
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/** Contrôleur de l'accueil : charge bannières et catégories EN PARALLÈLE et expose un état unique. */
class HomeController(
    private val bannerRepository: BannerRepository,
    private val categoryRepository: CategoryRepository,
    private val productRepository: ProductRepository,
) : ViewModel(), HomeActions {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var bannersJob: Job? = null
    private var categoriesJob: Job? = null
    private var popularJob: Job? = null
    private var recommendedJob: Job? = null

    init {
        // Deux coroutines indépendantes : la plus rapide s'affiche sans attendre l'autre.
        loadBanners(forceRefresh = false)
        loadCategories(forceRefresh = false)
        loadPopular(forceRefresh = false)
        loadRecommended(forceRefresh = false)
    }

    /** Tirer pour actualiser : les deux sections en même temps, les données affichées restent visibles. */
    override fun onRefresh() {
        if (_state.value.isRefreshing) return
        viewModelScope.launch {
            _state.update { it.copy(isRefreshing = true) }
            joinAll(
                loadBanners(forceRefresh = true),
                loadCategories(forceRefresh = true),
                loadPopular(forceRefresh = true),
                loadRecommended(forceRefresh = true),
            )
            _state.update { it.copy(isRefreshing = false) }
        }
    }

    override fun onRetryBanners() {
        _state.update { it.copy(banners = LoadState.Loading) }
        loadBanners(forceRefresh = true)
    }

    override fun onRetryCategories() {
        _state.update { it.copy(categories = LoadState.Loading) }
        loadCategories(forceRefresh = true)
    }

    override fun onRetryPopular() {
        _state.update { it.copy(popular = LoadState.Loading) }
        loadPopular(forceRefresh = true)
    }

    override fun onRetryRecommended() {
        _state.update { it.copy(recommended = LoadState.Loading) }
        loadRecommended(forceRefresh = true)
    }

    override fun onBannerClick(banner: Banner) {
        // TODO : ouvrir la promotion liée à la bannière.
    }

    /** La requête la plus récente gagne : l'ancienne est annulée (pas de réponse périmée qui écrase la nouvelle). */
    private fun loadBanners(forceRefresh: Boolean): Job {
        bannersJob?.cancel()
        return viewModelScope.launch {
            val next = bannerRepository.getBanners(forceRefresh).toLoadState()
            _state.update { it.copy(banners = it.banners.replacedBy(next)) }
        }.also { bannersJob = it }
    }

    private fun loadCategories(forceRefresh: Boolean): Job {
        categoriesJob?.cancel()
        return viewModelScope.launch {
            val next = categoryRepository.getCategories(forceRefresh).toLoadState()
            _state.update { it.copy(categories = it.categories.replacedBy(next)) }
        }.also { categoriesJob = it }
    }

    private fun loadPopular(forceRefresh: Boolean): Job {
        popularJob?.cancel()
        return viewModelScope.launch {
            val next = productRepository.getPopular(forceRefresh).toLoadState()
            _state.update { it.copy(popular = it.popular.replacedBy(next)) }
        }.also { popularJob = it }
    }

    private fun loadRecommended(forceRefresh: Boolean): Job {
        recommendedJob?.cancel()
        return viewModelScope.launch {
            val next = productRepository.getRecommended(forceRefresh).toLoadState()
            _state.update { it.copy(recommended = it.recommended.replacedBy(next)) }
        }.also { recommendedJob = it }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { HomeController(Repositories.banners, Repositories.categories, Repositories.products) }
        }
    }
}
