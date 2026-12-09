package com.example.store_app.controllers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.Category
import com.example.store_app.models.CategoryRepository
import com.example.store_app.models.ProductQuery
import com.example.store_app.models.ProductRepository
import com.example.store_app.models.Repositories
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Recherche « pendant la frappe ».
 * debounce(350 ms) : une requête quand l'utilisateur fait une pause, pas une par lettre tapée.
 */
@OptIn(FlowPreview::class)
class SearchController(
    productRepository: ProductRepository,
    categoryRepository: CategoryRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val pager = ProductPager(viewModelScope, productRepository)
    val results: StateFlow<ProductFeed> = pager.feed

    /** Suggestions affichées avant la saisie. */
    private val _suggestions = MutableStateFlow<List<Category>>(emptyList())
    val suggestions: StateFlow<List<Category>> = _suggestions.asStateFlow()

    init {
        pager.submit(null)
        _query
            .drop(1)
            .map { it.trim() }
            .debounce(DEBOUNCE_MS)
            .distinctUntilChanged()
            .onEach { q -> pager.submit(q.takeIf { it.length >= MIN_CHARS }?.let { ProductQuery(q = it) }) }
            .launchIn(viewModelScope)

        viewModelScope.launch {
            val result = categoryRepository.getCategories()
            if (result is com.example.store_app.models.ApiResult.Success) _suggestions.value = result.data.take(8)
        }
    }

    fun onQueryChange(value: String) { _query.value = value.take(MAX_LENGTH) }
    fun onClear() { _query.value = "" }
    fun onLoadMore() = pager.loadMore()
    fun onRetry() = pager.refresh()

    companion object {
        private const val DEBOUNCE_MS = 350L
        private const val MIN_CHARS = 2
        private const val MAX_LENGTH = 60

        val Factory = viewModelFactory {
            initializer { SearchController(Repositories.products, Repositories.categories) }
        }
    }
}
