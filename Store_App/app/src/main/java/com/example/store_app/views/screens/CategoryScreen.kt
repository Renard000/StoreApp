package com.example.store_app.views.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.CategoryActions
import com.example.store_app.controllers.CategoryController
import com.example.store_app.controllers.CategoryUiState
import com.example.store_app.controllers.LoadState
import com.example.store_app.models.Product
import com.example.store_app.views.components.EmptyMessage
import com.example.store_app.views.components.InlineError
import com.example.store_app.views.components.ProductCard
import com.example.store_app.views.components.ProductCardSkeleton
import com.example.store_app.views.components.RemoteImage
import com.example.store_app.views.components.SectionHeader
import com.example.store_app.views.components.SubCategoryFilterRow
import com.example.store_app.views.components.rememberPulseAlpha

private const val BANNER_RATIO = 3f
private const val SKELETON_COUNT = 6

/** Charger la page suivante quand il reste moins de 6 éléments à afficher. */
private const val PREFETCH_DISTANCE = 6

@Composable
fun CategoryRoute(
    categoryId: String,
    categoryName: String,
    onBack: () -> Unit,
    onProductClick: (Product) -> Unit,
) {
    // Un contrôleur par catégorie, lié à cette entrée de la navigation : libéré au retour arrière.
    val controller: CategoryController = viewModel(factory = CategoryController.factory(categoryId, categoryName))
    val state by controller.state.collectAsStateWithLifecycle()
    CategoryScreen(state, controller, onBack, onProductClick)
}

/**
 * Écran d'une catégorie : bannière, sous-catégories (filtre), puis produits en grille.
 * Une seule zone défilante : seuls les éléments visibles sont composés,
 * et la page suivante se charge toute seule en approchant du bas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(
    state: CategoryUiState,
    actions: CategoryActions,
    onBack: () -> Unit,
    onProductClick: (Product) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val gridState = rememberLazyGridState()
    InfiniteScroll(gridState, onLoadMore = actions::onLoadMore)

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(state.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        val feed = state.products
        val pulse = if (feed.items is LoadState.Loading) rememberPulseAlpha() else null
        val full: (androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope) -> GridItemSpan = { GridItemSpan(it.maxLineSpan) }

        LazyVerticalGrid(
            state = gridState,
            // 2 colonnes sur téléphone, 3 ou plus sur tablette et en paysage.
            columns = GridCells.Adaptive(minSize = 156.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "banner", span = full, contentType = "banner") {
                CategoryBanner(name = state.name, bannerUrl = state.bannerUrl)
            }
            item(key = "subcategories", span = full, contentType = "filters") {
                // Le LazyRow va d'un bord de l'écran à l'autre : on annule la marge de la grille.
                SubCategoryFilterRow(
                    state = state.subCategories,
                    selected = state.selectedSubCategory,
                    onSelect = actions::onSubCategorySelected,
                    onRetry = actions::onRetry,
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
            }
            item(key = "products-title", span = full, contentType = "title") {
                SectionHeader(
                    title = state.selectedSubCategory ?: stringResource(R.string.category_all_products),
                    count = feed.total.takeIf { feed.items is LoadState.Ready },
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            when (val items = feed.items) {
                LoadState.Loading -> items(SKELETON_COUNT, key = { "skeleton-$it" }, contentType = { "skeleton" }) {
                    pulse?.let { ProductCardSkeleton(it) }
                }
                is LoadState.Ready -> {
                    items(items.data, key = { it.id }, contentType = { "product" }) { product ->
                        ProductCard(product, onProductClick)
                    }
                    if (feed.isLoadingMore) {
                        item(key = "loading-more", span = full) {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    feed.loadMoreError?.let { message ->
                        item(key = "load-more-error", span = full) { InlineError(message, actions::onLoadMore) }
                    }
                }
                is LoadState.Error -> item(key = "error", span = full) { InlineError(items.message, actions::onRetryProducts) }
                LoadState.Empty -> item(key = "empty", span = full) { EmptyMessage(stringResource(R.string.category_no_products)) }
            }
        }
    }
}

/**
 * Défilement infini. derivedStateOf : le calcul se fait à chaque défilement,
 * mais le composant ne se redessine que quand la réponse change (vrai/faux).
 */
@Composable
private fun InfiniteScroll(gridState: LazyGridState, onLoadMore: () -> Unit) {
    val shouldLoadMore by remember(gridState) {
        derivedStateOf {
            val info = gridState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            lastVisible >= info.totalItemsCount - PREFETCH_DISTANCE
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore() // le contrôleur ignore l'appel s'il n'y a plus rien à charger
    }
}

/** Bannière avec un dégradé sombre en bas pour que le nom reste lisible sur n'importe quelle image. */
@Composable
private fun CategoryBanner(name: String, bannerUrl: String?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(BANNER_RATIO)
            .clip(MaterialTheme.shapes.large),
    ) {
        RemoteImage(url = bannerUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val shade = Brush.verticalGradient(0.7f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.25f))
                    onDrawBehind { drawRect(shade) }
                },
        )
    }
}
