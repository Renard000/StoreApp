package com.example.store_app.controllers

import com.example.store_app.models.ApiResult
import com.example.store_app.models.ProductQuery
import com.example.store_app.models.ProductRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Défilement infini réutilisable (composition plutôt qu'héritage) :
 * la boutique et la recherche s'en servent sans dupliquer la logique de pagination.
 */
class ProductPager(
    private val scope: CoroutineScope,
    private val repository: ProductRepository,
    initialQuery: ProductQuery? = null,
) {
    private val _feed = MutableStateFlow(ProductFeed())
    val feed: StateFlow<ProductFeed> = _feed.asStateFlow()

    private var query: ProductQuery? = initialQuery
    private var job: Job? = null

    init {
        if (initialQuery != null) load(reset = true, forceRefresh = false)
    }

    /** Nouvelle recherche : l'ancienne requête est annulée, la liste repart de la page 1. */
    fun submit(newQuery: ProductQuery?, forceRefresh: Boolean = false) {
        query = newQuery
        if (newQuery == null) {
            job?.cancel()
            _feed.value = ProductFeed(items = LoadState.Empty)
            return
        }
        load(reset = true, forceRefresh = forceRefresh)
    }

    fun refresh() = submit(query, forceRefresh = true)

    fun loadMore() {
        val current = _feed.value
        if (query == null || !current.canLoadMore || current.isLoadingMore) return
        load(reset = false, forceRefresh = false)
    }

    private fun load(reset: Boolean, forceRefresh: Boolean) {
        val base = query ?: return
        if (reset) job?.cancel()
        val page = if (reset) 1 else _feed.value.page + 1
        _feed.update { if (reset) ProductFeed() else it.copy(isLoadingMore = true, loadMoreError = null) }

        job = scope.launch {
            when (val result = repository.getProducts(base.copy(page = page), forceRefresh)) {
                is ApiResult.Success -> _feed.update { feed ->
                    val previous = (feed.items as? LoadState.Ready)?.data.orEmpty()
                    val items = if (reset) result.data.items else previous + result.data.items
                    ProductFeed(
                        items = if (items.isEmpty()) LoadState.Empty else LoadState.Ready(items),
                        total = result.data.total,
                        page = result.data.page,
                        canLoadMore = result.data.hasMore,
                    )
                }
                is ApiResult.Failure -> _feed.update { feed ->
                    if (reset) ProductFeed(items = LoadState.Error(result.message))
                    else feed.copy(isLoadingMore = false, loadMoreError = result.message)
                }
            }
        }
    }
}
