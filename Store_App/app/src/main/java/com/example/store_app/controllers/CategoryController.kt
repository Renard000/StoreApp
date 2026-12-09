package com.example.store_app.controllers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.ApiResult
import com.example.store_app.models.CategoryRepository
import com.example.store_app.models.ProductQuery
import com.example.store_app.models.ProductRepository
import com.example.store_app.models.Repositories
import com.example.store_app.models.SubCategory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Contrôleur de l'écran d'une catégorie : sous-catégories + produits paginés, filtrables.
 * Il reçoit ses paramètres par le constructeur : il ne connaît pas la navigation (couche View).
 */
class CategoryController(
    private val categoryId: String,
    private val categoryName: String,
    private val categoryRepository: CategoryRepository,
    private val productRepository: ProductRepository,
) : ViewModel(), CategoryActions {

    private val _state = MutableStateFlow(CategoryUiState(name = categoryName))
    val state: StateFlow<CategoryUiState> = _state.asStateFlow()

    private var subCategoriesJob: Job? = null
    private var productsJob: Job? = null

    init {
        // Trois chargements indépendants, en parallèle.
        loadCategoryDetails()
        loadSubCategories(forceRefresh = false)
        loadProducts(reset = true, forceRefresh = false)
    }

    override fun onRetry() {
        _state.update { it.copy(subCategories = LoadState.Loading) }
        loadSubCategories(forceRefresh = true)
    }

    override fun onRetryProducts() = loadProducts(reset = true, forceRefresh = true)

    /** Toucher la sous-catégorie déjà choisie la désélectionne (retour à « Tout »). */
    override fun onSubCategorySelected(subCategory: SubCategory?) {
        val next = subCategory?.name?.takeIf { it != _state.value.selectedSubCategory }
        if (next == _state.value.selectedSubCategory) return
        _state.update { it.copy(selectedSubCategory = next) }
        loadProducts(reset = true, forceRefresh = false)
    }

    override fun onLoadMore() {
        val feed = _state.value.products
        if (!feed.canLoadMore || feed.isLoadingMore) return // pas de requête en double pendant le défilement
        loadProducts(reset = false, forceRefresh = false)
    }

    private fun loadCategoryDetails() {
        viewModelScope.launch {
            val result = categoryRepository.getCategories()
            if (result !is ApiResult.Success) return@launch
            val category = result.data.firstOrNull { it.id == categoryId } ?: return@launch
            _state.update { it.copy(name = category.name, bannerUrl = category.bannerUrl) }
        }
    }

    private fun loadSubCategories(forceRefresh: Boolean) {
        subCategoriesJob?.cancel()
        subCategoriesJob = viewModelScope.launch {
            val next = categoryRepository.getSubCategories(categoryId, forceRefresh).toLoadState()
            _state.update { it.copy(subCategories = it.subCategories.replacedBy(next)) }
        }
    }

    /**
     * reset = true : première page (nouveau filtre) ; la requête précédente est annulée.
     * reset = false : page suivante, ajoutée à la fin de la liste.
     */
    private fun loadProducts(reset: Boolean, forceRefresh: Boolean) {
        if (reset) productsJob?.cancel()
        val current = _state.value
        val page = if (reset) 1 else current.products.page + 1
        val query = ProductQuery(category = categoryName, subCategory = current.selectedSubCategory, page = page)

        _state.update {
            it.copy(
                products = if (reset) ProductFeed() else it.products.copy(isLoadingMore = true, loadMoreError = null),
            )
        }

        productsJob = viewModelScope.launch {
            when (val result = productRepository.getProducts(query, forceRefresh)) {
                is ApiResult.Success -> _state.update { state ->
                    val previous = (state.products.items as? LoadState.Ready)?.data.orEmpty()
                    val items = if (reset) result.data.items else previous + result.data.items
                    state.copy(
                        products = ProductFeed(
                            items = if (items.isEmpty()) LoadState.Empty else LoadState.Ready(items),
                            total = result.data.total,
                            page = result.data.page,
                            canLoadMore = result.data.hasMore,
                        ),
                    )
                }
                is ApiResult.Failure -> _state.update { state ->
                    state.copy(
                        products = if (reset) {
                            ProductFeed(items = LoadState.Error(result.message))
                        } else {
                            // Les produits déjà affichés restent ; seule la page suivante a échoué.
                            state.products.copy(isLoadingMore = false, loadMoreError = result.message)
                        },
                    )
                }
            }
        }
    }

    companion object {
        /** Fabrique avec paramètres : un contrôleur par catégorie ouverte. */
        fun factory(categoryId: String, categoryName: String) = viewModelFactory {
            initializer {
                CategoryController(categoryId, categoryName, Repositories.categories, Repositories.products)
            }
        }
    }
}
