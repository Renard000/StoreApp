package com.example.store_app.views.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.CartActions
import com.example.store_app.controllers.CartController
import com.example.store_app.controllers.CartUiState
import com.example.store_app.models.CartItem
import com.example.store_app.views.components.Formatters
import com.example.store_app.views.components.PriceRow
import com.example.store_app.views.components.QuantityStepper
import com.example.store_app.views.components.RemoteImage

@Composable
fun CartRoute(
    onCheckout: () -> Unit,
    onBrowse: () -> Unit,
    controller: CartController = viewModel(factory = CartController.Factory),
) {
    val state by controller.state.collectAsStateWithLifecycle()
    CartScreen(state, controller, onCheckout, onBrowse)
}

@Composable
fun CartScreen(
    state: CartUiState,
    actions: CartActions,
    onCheckout: () -> Unit,
    onBrowse: () -> Unit,
) {
    if (state.isEmpty) {
        PlaceholderScreen(
            icon = Icons.Outlined.ShoppingCart,
            title = stringResource(R.string.nav_cart),
            message = stringResource(R.string.placeholder_cart),
        ) {
            OutlinedButton(onClick = onBrowse) { Text(stringResource(R.string.cart_browse)) }
        }
        return
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text(
            text = stringResource(R.string.nav_cart),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        )
        Text(
            text = pluralStringResource(R.plurals.cart_item_count, state.itemCount, state.itemCount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(state.items, key = { it.productId }, contentType = { "cart-item" }) { item ->
                // animateItem : l'article supprimé s'efface en douceur, les autres remontent.
                CartItemRow(item, actions, Modifier.animateItem())
            }
        }

        // Récapitulatif fixé en bas, toujours visible.
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
            Column(Modifier.padding(16.dp)) {
                PriceRow(stringResource(R.string.cart_subtotal), state.subtotal)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.cart_shipping_free),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                PriceRow(stringResource(R.string.cart_total), state.subtotal, emphasized = true)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onCheckout, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(stringResource(R.string.cart_checkout))
                }
            }
        }
    }
}

@Composable
private fun CartItemRow(item: CartItem, actions: CartActions, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            RemoteImage(item.imageUrl, null, Modifier.size(76.dp).clip(MaterialTheme.shapes.small))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(
                    Formatters.price(item.unitPrice),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                QuantityStepper(
                    quantity = item.quantity,
                    max = item.maxQuantity,
                    onDecrease = { if (item.quantity <= 1) actions.onRemove(item) else actions.onDecrease(item) },
                    onIncrease = { actions.onIncrease(item) },
                    removeAtOne = true,
                )
            }
        }
    }
}
