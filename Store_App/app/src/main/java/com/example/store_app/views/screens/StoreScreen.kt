package com.example.store_app.views.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.StoreController
import com.example.store_app.models.Product
import com.example.store_app.views.components.FullSpan
import com.example.store_app.views.components.InitialsAvatar
import com.example.store_app.views.components.ProductGrid
import com.example.store_app.views.components.SectionHeader
import com.example.store_app.views.components.gradientFor

/** Vitrine d'une boutique : en-tête coloré + tous ses produits (défilement infini). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreRoute(
    storeId: String,
    storeName: String,
    onBack: () -> Unit,
    onProductClick: (Product) -> Unit,
    onOpenChat: (com.example.store_app.models.Conversation) -> Unit = {},
    controller: StoreController = viewModel(key = "store-$storeId", factory = StoreController.factory(storeId)),
) {
    val feed by controller.products.collectAsStateWithLifecycle()
    val store by controller.store.collectAsStateWithLifecycle()
    val brush = remember(storeId) { gradientFor(storeId) }
    val initials = remember(storeName) {
        storeName.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(storeName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        ProductGrid(
            feed = feed,
            onProductClick = onProductClick,
            onLoadMore = controller::onLoadMore,
            onRetry = controller::onRetry,
            emptyText = stringResource(R.string.store_no_products),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = 24.dp),
            header = {
                item(key = "store-header", span = FullSpan) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(brush).padding(18.dp),
                    ) {
                        Box(Modifier.clip(androidx.compose.foundation.shape.CircleShape).background(Color.White).padding(3.dp)) {
                            InitialsAvatar(initials, storeId, size = 60.dp)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(storeName, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            store?.let { s ->
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (s.city.isNotBlank()) {
                                        Icon(Icons.Filled.LocationOn, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.height(16.dp))
                                        Text("${s.city}  •  ", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelLarge)
                                    }
                                    Text(
                                        pluralStringResource(R.plurals.store_product_count, s.productCount, s.productCount),
                                        color = Color.White.copy(alpha = 0.9f),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }
                }
                item(key = "contact", span = FullSpan) { Column {
                    store?.description?.takeIf(String::isNotBlank)?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    com.example.store_app.views.components.ContactSellerButton(storeId, onOpenChat, Modifier.fillMaxWidth())
                } }
                item(key = "title", span = FullSpan) {
                    SectionHeader(stringResource(R.string.store_products), count = feed.total.takeIf { it > 0 }, modifier = Modifier.padding(top = 6.dp))
                }
            },
        )
    }
}
