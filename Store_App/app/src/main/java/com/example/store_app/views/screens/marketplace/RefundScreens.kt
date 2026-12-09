package com.example.store_app.views.screens.marketplace

import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.LoadState
import com.example.store_app.controllers.marketplace.OrderRefundController
import com.example.store_app.controllers.marketplace.VendorRefundsController
import com.example.store_app.models.Fulfillment
import com.example.store_app.models.RefundRequest
import com.example.store_app.models.RefundStatus
import com.example.store_app.views.components.BigEmptyState
import com.example.store_app.views.components.Formatters
import com.example.store_app.views.components.HistoryTimeline
import com.example.store_app.views.components.InlineError
import com.example.store_app.views.components.QuantityStepper
import com.example.store_app.views.components.RemoteImage
import com.example.store_app.views.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Bar(title: String, onBack: () -> Unit) = TopAppBar(
    title = { Text(title) },
    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
)

private val reasonLabels = mapOf(
    "not_received" to "Colis non reçu", "damaged" to "Article endommagé", "wrong_item" to "Mauvais article reçu",
    "not_as_described" to "Non conforme à la description", "changed_mind" to "Changement d'avis",
    "cancel_before_shipping" to "Annulation avant expédition", "other" to "Autre raison",
)

// =====================================================================
// ACHETEUR : demander un remboursement + suivre ses demandes
// =====================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrderRefundRoute(
    orderId: String,
    onBack: () -> Unit,
    controller: OrderRefundController = viewModel(key = "refund-$orderId", factory = OrderRefundController.factory(orderId)),
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var escalating by remember { mutableStateOf<RefundRequest?>(null) }
    LaunchedEffect(controller) { controller.messages.collect { snackbar.showSnackbar(it) } }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    // Après un envoi réussi : clavier fermé et retour en haut, où la demande apparaît avec son suivi.
    LaunchedEffect(state.notice, state.noticeIsError) {
        if (state.notice != null) { focus.clearFocus(); if (!state.noticeIsError) listState.animateScrollToItem(0) }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, contentWindowInsets = WindowInsets(0, 0, 0, 0), containerColor = MaterialTheme.colorScheme.background,
        topBar = { Bar(stringResource(R.string.refund_title), onBack) }) { padding ->
        when (val s = state.options) {
            LoadState.Loading, LoadState.Empty -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is LoadState.Error -> InlineError(s.message, controller::load, Modifier.padding(padding).padding(16.dp))
            is LoadState.Ready -> {
                val o = s.data
                val refundable = o.items.filter { it.refundableQuantity > 0 }
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
                ) {
                    item { Text("#${o.receiptNumber}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    if (state.notice != null && !state.noticeIsError) item { NoticeBox(state.notice!!, isError = false) }

                    // Demandes existantes, avec leur suivi complet.
                    items(o.requests, key = { it.id }) { r ->
                        RefundCard(r) {
                            if (r.status == RefundStatus.REJECTED_BY_VENDOR) Button(onClick = { escalating = r }, enabled = state.busyRefundId != r.id, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.refund_escalate)) }
                            if (r.status in listOf(RefundStatus.REQUESTED, RefundStatus.REJECTED_BY_VENDOR, RefundStatus.ESCALATED)) {
                                TextButton(onClick = { controller.cancel(r) }, enabled = state.busyRefundId != r.id) { Text(stringResource(R.string.refund_cancel_request)) }
                            }
                        }
                    }

                    if (!o.open) item { InfoBox(stringResource(R.string.refund_closed)) }
                    else if (refundable.isEmpty()) item { InfoBox(stringResource(R.string.refund_nothing_left)) }
                    else {
                        item {
                            Text(stringResource(R.string.refund_new), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.refund_deadline, Formatters.dateTime(o.deadline)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        items(refundable, key = { "item-${it.itemId}" }) { item ->
                            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                                    RemoteImage(item.imageUrl, null, Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFF4F5F9)), ContentScale.Fit)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(item.productName, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(Formatters.price(item.unitPrice), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        if (item.fulfillment == Fulfillment.PROCESSING) Text(stringResource(R.string.refund_not_shipped_hint), style = MaterialTheme.typography.labelSmall, color = Color(0xFF00A884))
                                    }
                                    QuantityStepper(
                                        quantity = state.quantities[item.itemId] ?: 0, max = item.refundableQuantity, min = 0,
                                        onDecrease = { controller.setQuantity(item.itemId, (state.quantities[item.itemId] ?: 0) - 1) },
                                        onIncrease = { controller.setQuantity(item.itemId, (state.quantities[item.itemId] ?: 0) + 1) },
                                    )
                                }
                            }
                        }
                        item {
                            Text(stringResource(R.string.refund_reason), style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                o.reasons.forEach { (value, label) -> FilterChip(selected = state.reason == value, onClick = { controller.setReason(value) }, label = { Text(label) }) }
                            }
                        }
                        item {
                            OutlinedTextField(state.details, controller::setDetails, label = { Text(stringResource(R.string.refund_details)) }, minLines = 3, modifier = Modifier.fillMaxWidth())
                        }
                        if (state.notice != null && state.noticeIsError) item { NoticeBox(state.notice!!, isError = true) }
                        if (!state.canSend && !state.sending) item {
                            val missing = buildList {
                                if (state.quantities.values.none { it > 0 }) add("choisissez au moins un article (bouton +)")
                                if (state.reason == null) add("choisissez un motif")
                            }
                            if (missing.isNotEmpty()) Text("Pour envoyer : " + missing.joinToString(" et ") + ".", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                        }
                        item {
                            Button(onClick = { focus.clearFocus(); controller.send() }, enabled = state.canSend, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                                if (state.sending) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                else Text(stringResource(R.string.refund_send, Formatters.price(state.selectedTotal)))
                            }
                            Text(stringResource(R.string.refund_how), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
        }
    }

    escalating?.let { r ->
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { escalating = null },
            title = { Text(stringResource(R.string.refund_escalate)) },
            text = { Column { Text(stringResource(R.string.refund_escalate_hint)); OutlinedTextField(note, { note = it }, minLines = 3, modifier = Modifier.padding(top = 8.dp)) } },
            confirmButton = { TextButton(onClick = { controller.escalate(r, note); escalating = null }) { Text(stringResource(R.string.refund_escalate_send)) } },
            dismissButton = { TextButton(onClick = { escalating = null }) { Text(stringResource(R.string.dialog_cancel)) } },
        )
    }
}

@Composable
private fun InfoBox(text: String) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) { Text(text, modifier = Modifier.padding(16.dp)) }
}

/** Carte d'une demande : statut, montant, articles, frise de suivi, actions. */
@Composable
private fun RefundCard(r: RefundRequest, actions: @Composable () -> Unit = {}) {
    var expanded by remember { mutableStateOf(r.status !in listOf(RefundStatus.REFUNDED, RefundStatus.CANCELLED, RefundStatus.REJECTED)) }
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp, onClick = { expanded = !expanded }) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(reasonLabels[r.reason] ?: r.reason, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (r.status == RefundStatus.REFUNDED) stringResource(R.string.refund_amount_done, Formatters.price(r.refundedAmount))
                        else stringResource(R.string.refund_amount_asked, Formatters.price(r.requestedAmount)),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(r.status.api)
            }
            Text(r.items.joinToString(" · ") { "${it.quantity} × ${it.productName}" }, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (expanded) {
                HorizontalDivider()
                HistoryTimeline(r.history.reversed())
                actions()
            }
        }
    }
}

// =====================================================================
// VENDEUR : répondre aux demandes
// =====================================================================
@Composable
fun VendorRefundsRoute(
    onBack: () -> Unit,
    controller: VendorRefundsController = viewModel(factory = VendorRefundsController.Factory),
) {
    val list by controller.list.collectAsStateWithLifecycle()
    val busy by controller.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var deciding by remember { mutableStateOf<Pair<RefundRequest, Boolean>?>(null) } // (demande, accepter ?)
    LifecycleResumeEffect(controller) { controller.load(); onPauseOrDispose { } }
    LaunchedEffect(controller) { controller.messages.collect { snackbar.showSnackbar(it) } }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, contentWindowInsets = WindowInsets(0, 0, 0, 0), containerColor = MaterialTheme.colorScheme.background,
        topBar = { Bar(stringResource(R.string.vendor_refunds), onBack) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val s = list) {
                LoadState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                is LoadState.Error -> InlineError(s.message, controller::load, Modifier.padding(16.dp))
                LoadState.Empty -> BigEmptyState(Icons.Filled.Refresh, stringResource(R.string.vendor_refunds_empty_title), stringResource(R.string.vendor_refunds_empty_message), Modifier.align(Alignment.Center))
                is LoadState.Ready -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(s.data, key = { it.id }) { r ->
                        Column {
                            Text("#${r.receiptNumber}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
                            RefundCard(r) {
                                if (r.details.isNotBlank()) Text("« ${r.details} »", style = MaterialTheme.typography.bodyMedium)
                                if (r.status == RefundStatus.REQUESTED) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = { deciding = r to false }, enabled = busy != r.id, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.refund_vendor_reject)) }
                                    Button(onClick = { deciding = r to true }, enabled = busy != r.id, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.refund_vendor_accept)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deciding?.let { (r, accept) ->
        var note by remember(r.id) { mutableStateOf("") }
        var amount by remember(r.id) { mutableStateOf(String.format(java.util.Locale.US, "%.2f", r.requestedAmount)) }
        var restock by remember(r.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { deciding = null },
            title = { Text(stringResource(if (accept) R.string.refund_vendor_accept else R.string.refund_vendor_reject)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (accept) {
                        OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(stringResource(R.string.refund_vendor_amount)) },
                            suffix = { Text("$") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(restock, { restock = it }); Text(stringResource(R.string.refund_vendor_restock)) }
                    }
                    OutlinedTextField(note, { note = it }, label = { Text(stringResource(if (accept) R.string.refund_vendor_note else R.string.refund_vendor_reason)) }, minLines = 2)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = accept || note.trim().length >= 5,
                    onClick = {
                        if (accept) controller.approve(r, amount.toDoubleOrNull(), restock, note) else controller.reject(r, note)
                        deciding = null
                    },
                ) { Text(stringResource(R.string.refund_vendor_confirm)) }
            },
            dismissButton = { TextButton(onClick = { deciding = null }) { Text(stringResource(R.string.dialog_cancel)) } },
        )
    }
}


/** Message affiché dans la page : vert si succès, rouge si erreur. */
@Composable
private fun NoticeBox(text: String, isError: Boolean) {
    val color = if (isError) MaterialTheme.colorScheme.error else Color(0xFF00A884)
    Surface(shape = RoundedCornerShape(14.dp), color = color.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
            androidx.compose.material3.Icon(
                if (isError) androidx.compose.material.icons.Icons.Filled.Warning else androidx.compose.material.icons.Icons.Filled.CheckCircle,
                null, tint = color,
            )
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = color, fontWeight = FontWeight.Medium)
        }
    }
}
