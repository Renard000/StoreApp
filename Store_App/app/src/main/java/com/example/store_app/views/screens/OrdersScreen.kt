package com.example.store_app.views.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.LoadState
import com.example.store_app.controllers.OrdersController
import com.example.store_app.models.Order
import com.example.store_app.models.OrderStatus
import com.example.store_app.views.components.BigEmptyState
import com.example.store_app.views.components.Formatters
import com.example.store_app.views.components.InlineError
import com.example.store_app.views.components.RemoteImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersRoute(
    onBack: () -> Unit,
    onOrderClick: (Order) -> Unit,
    onBrowse: () -> Unit,
    onRefund: (Order) -> Unit = {},
    controller: OrdersController = viewModel(factory = OrdersController.Factory),
) {
    val orders by controller.orders.collectAsStateWithLifecycle()
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.account_my_orders)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val s = orders) {
                LoadState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                is LoadState.Error -> InlineError(s.message, controller::onRetry, Modifier.padding(16.dp))
                LoadState.Empty -> BigEmptyState(
                    Icons.AutoMirrored.Filled.List,
                    stringResource(R.string.orders_empty_title),
                    stringResource(R.string.orders_empty_message),
                    Modifier.align(Alignment.Center),
                ) { Button(onClick = onBrowse) { Text(stringResource(R.string.action_discover)) } }
                is LoadState.Ready -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(s.data, key = { it.id }) { order -> OrderRow(order, onOrderClick, onRefund) }
                }
            }
        }
    }
}

@Composable
private fun OrderRow(order: Order, onClick: (Order) -> Unit, onRefund: (Order) -> Unit) {
    Surface(onClick = { onClick(order) }, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            RemoteImage(order.items.firstOrNull()?.imageUrl, null, Modifier.size(56.dp).clip(MaterialTheme.shapes.medium))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("#${order.receiptNumber}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(Formatters.dateTime(order.createdAt), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                val count = order.items.sumOf { it.quantity }
                Text(pluralStringResource(R.plurals.order_item_count, count, count), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Formatters.price(order.total), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
                StatusChip(order.status)
            }
            // Retour / remboursement : seulement pour une commande payée.
            if (order.status == OrderStatus.PAID) {
                IconButton(onClick = { onRefund(order) }) {
                    Icon(Icons.Filled.Refresh, stringResource(R.string.refund_title), tint = MaterialTheme.colorScheme.primary)
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun StatusChip(status: OrderStatus) {
    val (label, color) = when (status) {
        OrderStatus.PAID -> R.string.order_status_paid to Color(0xFF00A884)
        OrderStatus.PENDING -> R.string.order_status_pending to Color(0xFFF39C12)
        OrderStatus.FAILED -> R.string.order_status_failed to MaterialTheme.colorScheme.error
        OrderStatus.CANCELLED -> R.string.order_status_cancelled to MaterialTheme.colorScheme.onSurfaceVariant
        OrderStatus.UNKNOWN -> R.string.order_status_unknown to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        stringResource(label),
        color = color,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
