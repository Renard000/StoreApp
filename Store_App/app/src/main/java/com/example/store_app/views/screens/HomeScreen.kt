package com.example.store_app.views.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.example.store_app.R
import com.example.store_app.models.Product
import com.example.store_app.models.Repositories
import com.example.store_app.views.components.ProductRowSection
import kotlinx.coroutines.flow.map
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.controllers.HomeActions
import com.example.store_app.controllers.HomeController
import com.example.store_app.controllers.HomeUiState
import com.example.store_app.controllers.LoadState
import com.example.store_app.models.Banner
import com.example.store_app.models.Category
import com.example.store_app.ui.theme.Store_AppTheme
import com.example.store_app.views.components.BannerSection
import com.example.store_app.views.components.CategorySection
import com.example.store_app.views.components.HomeHeader

/** Relie le contrôleur à la vue. La navigation arrive de l'extérieur (le graphe de navigation). */
@Composable
fun HomeRoute(
    onCategoryClick: (Category) -> Unit,
    onSeeAllCategories: () -> Unit,
    onProductClick: (Product) -> Unit,
    onSearchClick: () -> Unit,
    onMessagesClick: () -> Unit = {},
    onNotificationsClick: () -> Unit = {},
    controller: HomeController = viewModel(factory = HomeController.Factory),
) {
    val state by controller.state.collectAsStateWithLifecycle()
    // Prénom de l'utilisateur pour le message d'accueil (lu une fois depuis la session).
    val firstName by remember { Repositories.session.user.map { it?.fullName?.substringBefore(' ').orEmpty() } }
        .collectAsStateWithLifecycle("")
    HomeScreen(
        state = state,
        actions = controller,
        onCategoryClick = onCategoryClick,
        onSeeAllCategories = onSeeAllCategories,
        onProductClick = onProductClick,
        onSearchClick = onSearchClick,
        onCameraClick = onSearchClick,
        onMessagesClick = onMessagesClick,
        onNotificationsClick = onNotificationsClick,
        firstName = firstName,
    )
}

/**
 * Vue sans état. LazyColumn : seules les sections visibles sont composées.
 * Tirer vers le bas recharge toutes les sections, sans vider ce qui est déjà affiché.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    actions: HomeActions,
    onCategoryClick: (Category) -> Unit,
    onSeeAllCategories: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    onCameraClick: () -> Unit = {},
    onNotificationsClick: () -> Unit = {},
    onMessagesClick: () -> Unit = {},
    onProductClick: (Product) -> Unit = {},
    firstName: String = "",
) {
    val refreshState = rememberPullToRefreshState()

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = actions::onRefresh,
            state = refreshState,
            // L'indicateur apparaît sous la barre d'état, pas derrière.
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = refreshState,
                    isRefreshing = state.isRefreshing,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding(),
                )
            },
        ) {
            // Pas d'espace en bas : le Scaffold réserve déjà la hauteur de la barre de navigation.
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                item(key = "header", contentType = "header") {
                    HomeHeader(onSearchClick, onCameraClick, onNotificationsClick, onMessagesClick)
                }
                item(key = "greeting", contentType = "greeting") {
                    Greeting(firstName, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
                }
                item(key = "banners", contentType = "banners") {
                    BannerSection(
                        state = state.banners,
                        onRetry = actions::onRetryBanners,
                        onBannerClick = actions::onBannerClick,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                item(key = "categories", contentType = "categories") {
                    CategorySection(
                        state = state.categories,
                        onCategoryClick = onCategoryClick,
                        onSeeAll = onSeeAllCategories,
                        onRetry = actions::onRetryCategories,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                }
                item(key = "popular", contentType = "products") {
                    ProductRowSection(
                        title = stringResource(R.string.home_popular),
                        subtitle = "",
                        state = state.popular,
                        onProductClick = onProductClick,
                        onRetry = actions::onRetryPopular,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                item(key = "recommended", contentType = "products") {
                    ProductRowSection(
                        title = stringResource(R.string.home_recommended),
                        subtitle = "",
                        state = state.recommended,
                        onProductClick = onProductClick,
                        onRetry = actions::onRetryRecommended,
                        modifier = Modifier.padding(bottom = 24.dp),
                    )
                }
            }
        }
    }
}

/** « Bonjour, Prénom » selon l'heure : petite touche chaleureuse. */
@Composable
private fun Greeting(firstName: String, modifier: Modifier = Modifier) {
    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val res = when (hour) {
        in 5..11 -> R.string.home_greeting_morning
        in 12..17 -> R.string.home_greeting_afternoon
        else -> R.string.home_greeting_evening
    }
    Column(modifier) {
        Text(
            text = (if (firstName.isBlank()) stringResource(R.string.home_greeting_generic) else stringResource(res, firstName)) + " !",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            stringResource(R.string.home_greeting_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------- Aperçus ----------

private object PreviewHomeActions : HomeActions {
    override fun onRefresh() = Unit
    override fun onRetryBanners() = Unit
    override fun onRetryCategories() = Unit
    override fun onRetryPopular() = Unit
    override fun onRetryRecommended() = Unit
    override fun onBannerClick(banner: Banner) = Unit
}

@AuthPreviews
@Composable
private fun HomeLoadingPreview() = Store_AppTheme {
    HomeScreen(HomeUiState(), PreviewHomeActions, onCategoryClick = {})
}

@AuthPreviews
@Composable
private fun HomeErrorPreview() = Store_AppTheme {
    HomeScreen(
        HomeUiState(
            banners = LoadState.Empty,
            categories = LoadState.Error("Impossible de joindre le serveur."),
        ),
        PreviewHomeActions,
        onCategoryClick = {},
    )
}
