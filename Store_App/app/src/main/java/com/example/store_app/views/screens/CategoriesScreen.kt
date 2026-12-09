package com.example.store_app.views.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.CategoriesController
import com.example.store_app.controllers.LoadState
import com.example.store_app.models.Category
import com.example.store_app.views.components.CategoryChip
import com.example.store_app.views.components.EmptyMessage
import com.example.store_app.views.components.InlineError

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesRoute(
    onCategoryClick: (Category) -> Unit,
    onBack: () -> Unit,
    controller: CategoriesController = viewModel(factory = CategoriesController.Factory),
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_categories)) },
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
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 88.dp), // 4 colonnes sur téléphone, plus sur tablette
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            when (val s = state) {
                LoadState.Loading -> item(span = { GridItemSpan(maxLineSpan) }) {
                    CircularProgressIndicator(Modifier.padding(32.dp))
                }
                is LoadState.Ready -> items(s.data, key = { it.id }, contentType = { "category" }) {
                    CategoryChip(it, onCategoryClick, iconSize = 80.dp)
                }
                is LoadState.Error -> item(span = { GridItemSpan(maxLineSpan) }) { InlineError(s.message, controller::onRetry) }
                LoadState.Empty -> item(span = { GridItemSpan(maxLineSpan) }) { EmptyMessage(stringResource(R.string.categories_empty)) }
            }
        }
    }
}
