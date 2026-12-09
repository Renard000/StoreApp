package com.example.store_app.views.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.LoadState
import com.example.store_app.controllers.StoresController
import com.example.store_app.models.Store
import com.example.store_app.views.components.AppIcons
import com.example.store_app.views.components.BigEmptyState
import com.example.store_app.views.components.FullSpan
import com.example.store_app.views.components.InlineError
import com.example.store_app.views.components.StoreCard
import com.example.store_app.views.components.rememberPulseAlpha
import com.example.store_app.views.components.skeleton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoresRoute(
    onStoreClick: (Store) -> Unit,
    controller: StoresController = viewModel(factory = StoresController.Factory),
) {
    val state by controller.state.collectAsStateWithLifecycle()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_stores)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        val pulse = if (state.stores is LoadState.Loading) rememberPulseAlpha() else null
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = controller::onRefresh,
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        ) {
            // 1 colonne sur téléphone, 2+ sur tablette.
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 300.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "search", span = FullSpan) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = controller::onQueryChange,
                        placeholder = { Text(stringResource(R.string.stores_search_hint)) },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        trailingIcon = {
                            if (state.query.isNotEmpty()) IconButton(onClick = { controller.onQueryChange("") }) {
                                Icon(Icons.Filled.Clear, stringResource(R.string.search_clear))
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                when (val s = state.stores) {
                    LoadState.Loading -> items(4, key = { "sk-$it" }) {
                        if (pulse != null) Box(Modifier.fillMaxWidth().height(160.dp)
                            .skeleton(pulse, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.large))
                    }
                    is LoadState.Error -> item(key = "error", span = FullSpan) { InlineError(s.message, controller::onRetry) }
                    LoadState.Empty -> item(key = "empty", span = FullSpan) {
                        BigEmptyState(AppIcons.Storefront, stringResource(R.string.stores_empty_title), stringResource(R.string.stores_empty_message))
                    }
                    is LoadState.Ready -> {
                        if (s.data.isEmpty()) item(key = "no-match", span = FullSpan) {
                            BigEmptyState(Icons.Outlined.Search, stringResource(R.string.search_no_result_title),
                                stringResource(R.string.stores_no_match, state.query))
                        }
                        items(s.data, key = { it.id }, contentType = { "store" }) { store ->
                            StoreCard(store, onStoreClick, Modifier.animateItem())
                        }
                    }
                }
            }
        }
    }
}
