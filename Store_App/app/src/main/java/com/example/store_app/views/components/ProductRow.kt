package com.example.store_app.views.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.store_app.controllers.LoadState
import com.example.store_app.models.Product

private val CARD_WIDTH = 150.dp

/** Section horizontale de l'accueil (Populaires, Recommandés). Disparaît si la liste est vide. */
@Composable
fun ProductRowSection(
    title: String,
    state: LoadState<List<Product>>,
    onProductClick: (Product) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    if (state is LoadState.Empty) return
    Column(modifier) {
        SectionHeader(title = subtitle?.let { "$title  $it" } ?: title, modifier = Modifier.padding(horizontal = 16.dp))
        when (state) {
            LoadState.Loading -> {
                val pulse = rememberPulseAlpha()
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    userScrollEnabled = false,
                ) { items(4) { ProductCardSkeleton(pulse, Modifier.width(CARD_WIDTH)) } }
            }
            is LoadState.Error -> InlineError(state.message, onRetry, Modifier.padding(16.dp))
            is LoadState.Ready -> LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.data, key = { it.id }, contentType = { "product" }) { product ->
                    ProductCard(product, onProductClick, Modifier.width(CARD_WIDTH))
                }
            }
            LoadState.Empty -> Unit
        }
    }
}
