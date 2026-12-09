package com.example.store_app.views.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.store_app.controllers.LoadState
import com.example.store_app.controllers.ProductFeed
import com.example.store_app.models.Product

private const val PREFETCH = 6
private const val SKELETONS = 6
val FullSpan: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

/**
 * Grille de produits paginée, réutilisée par la boutique et la recherche.
 * `header` : contenu libre en haut de la grille (bannière, titre…), sur toute la largeur.
 */
@Composable
fun ProductGrid(
    feed: ProductFeed,
    onProductClick: (Product) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    emptyText: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    state: LazyGridState = rememberLazyGridState(),
    header: LazyGridScope.() -> Unit = {},
    empty: @Composable LazyGridItemScope.() -> Unit = { EmptyMessage(emptyText) },
) {
    InfiniteScroll(state, onLoadMore)
    val pulse = if (feed.items is LoadState.Loading) rememberPulseAlpha() else null

    LazyVerticalGrid(
        state = state,
        columns = GridCells.Adaptive(minSize = 156.dp),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        header()
        when (val items = feed.items) {
            LoadState.Loading -> items(SKELETONS, key = { "sk-$it" }, contentType = { "skeleton" }) {
                pulse?.let { ProductCardSkeleton(it) }
            }
            is LoadState.Ready -> {
                items(items.data, key = { it.id }, contentType = { "product" }) { product ->
                    ProductCard(product, onProductClick, Modifier.animateItem())
                }
                if (feed.isLoadingMore) item(key = "more", span = FullSpan) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                feed.loadMoreError?.let { msg -> item(key = "more-error", span = FullSpan) { InlineError(msg, onLoadMore) } }
            }
            is LoadState.Error -> item(key = "error", span = FullSpan) { InlineError(items.message, onRetry) }
            LoadState.Empty -> item(key = "empty", span = FullSpan, content = empty)
        }
    }
}

/** Charge la page suivante un peu avant la fin. derivedStateOf : recomposition seulement quand vrai/faux change. */
@Composable
fun InfiniteScroll(state: LazyGridState, onLoadMore: () -> Unit) {
    val latest by rememberUpdatedState(onLoadMore)
    val shouldLoad by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            info.totalItemsCount > 0 && last >= info.totalItemsCount - PREFETCH
        }
    }
    LaunchedEffect(shouldLoad) { if (shouldLoad) latest() }
}
