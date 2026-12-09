package com.example.store_app.views.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.LoadState
import com.example.store_app.controllers.ReceiptController
import com.example.store_app.models.Order
import com.example.store_app.models.OrderStatus
import com.example.store_app.views.components.Formatters
import com.example.store_app.views.components.InlineError
import com.example.store_app.views.components.PriceRow

private val SuccessGreen = Color(0xFF16A34A)

@Composable
fun ReceiptRoute(orderId: String, onDone: () -> Unit) {
    val controller: ReceiptController = viewModel(factory = ReceiptController.factory(orderId))
    val state by controller.state.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        when (val s = state) {
            LoadState.Loading, LoadState.Empty -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            is LoadState.Error -> InlineError(s.message, controller::onRetry, Modifier.padding(16.dp))
            is LoadState.Ready -> ReceiptContent(s.data, onDone)
        }
    }
}

@Composable
private fun ReceiptContent(order: Order, onDone: () -> Unit) {
    val paid = order.status == OrderStatus.PAID
    Column(Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(if (paid) SuccessGreen else MaterialTheme.colorScheme.tertiary),
            ) {
                Icon(if (paid) Icons.Filled.Check else Icons.Filled.Info, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(if (paid) R.string.receipt_thanks else R.string.receipt_pending),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(if (paid) R.string.receipt_paid_message else R.string.receipt_pending_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))

            // Le reçu
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReceiptLine(stringResource(R.string.receipt_number), order.receiptNumber)
                    ReceiptLine(stringResource(R.string.receipt_date), Formatters.dateTime(order.paidAt ?: order.createdAt))
                    ReceiptLine(stringResource(R.string.receipt_payment), stringResource(R.string.receipt_payment_card))
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    order.items.forEach { item ->
                        Row(Modifier.fillMaxWidth()) {
                            Text("${item.quantity} × ${item.name}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(Formatters.price(item.lineTotal), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    PriceRow(stringResource(R.string.cart_total), order.total, emphasized = true)
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text(stringResource(R.string.receipt_ship_to), style = MaterialTheme.typography.labelLarge)
                    val a = order.shippingAddress
                    Text(
                        "${a.fullName}\n${a.address}\n${a.city}, ${a.postalCode}\n${a.phone}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp)) {
            Text(stringResource(R.string.receipt_continue))
        }
    }
}

@Composable
private fun ReceiptLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End)
    }
}
