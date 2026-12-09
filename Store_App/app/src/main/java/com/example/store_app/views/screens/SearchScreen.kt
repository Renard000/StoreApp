package com.example.store_app.views.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.LoadState
import com.example.store_app.controllers.SearchController
import com.example.store_app.models.Category
import com.example.store_app.models.Product
import com.example.store_app.views.components.BigEmptyState
import com.example.store_app.views.components.FullSpan
import com.example.store_app.views.components.ProductGrid

/** Recherche : le clavier s'ouvre tout de suite, les résultats arrivent pendant la frappe. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchRoute(
    onBack: () -> Unit,
    onProductClick: (Product) -> Unit,
    onCategoryClick: (Category) -> Unit,
    controller: SearchController = viewModel(factory = SearchController.Factory),
) {
    val query by controller.query.collectAsStateWithLifecycle()
    val feed by controller.results.collectAsStateWithLifecycle()
    val suggestions by controller.suggestions.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) { focus.requestFocus() }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp)) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) }
                OutlinedTextField(
                    value = query,
                    onValueChange = controller::onQueryChange,
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = controller::onClear) {
                            Icon(Icons.Filled.Clear, stringResource(R.string.search_clear))
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier.weight(1f).focusRequester(focus),
                )
            }

            if (query.trim().length < 2) {
                // Avant la saisie : idées de recherche (catégories).
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.search_ideas), style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        suggestions.forEach { c -> SuggestionChip(onClick = { onCategoryClick(c) }, label = { Text(c.name) }) }
                    }
                }
            } else {
                ProductGrid(
                    feed = feed,
                    onProductClick = { keyboard?.hide(); onProductClick(it) },
                    onLoadMore = controller::onLoadMore,
                    onRetry = controller::onRetry,
                    emptyText = "",
                    contentPadding = PaddingValues(16.dp),
                    header = {
                        if (feed.items is LoadState.Ready) item(key = "count", span = FullSpan) {
                            Text(
                                pluralStringResource(R.plurals.search_result_count, feed.total, feed.total, query.trim()),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    empty = {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            BigEmptyState(Icons.Outlined.Search, stringResource(R.string.search_no_result_title),
                                stringResource(R.string.search_no_result_message, query.trim()))
                        }
                    },
                )
            }
        }
    }
}
