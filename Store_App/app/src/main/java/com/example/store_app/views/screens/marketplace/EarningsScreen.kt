package com.example.store_app.views.screens.marketplace

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.LoadState
import com.example.store_app.controllers.marketplace.EarningsController
import com.example.store_app.models.Earning
import com.example.store_app.models.EarningState
import com.example.store_app.models.PayoutStatus
import com.example.store_app.views.components.Formatters
import com.example.store_app.views.components.InlineError

private val Green = Color(0xFF00A884)
private val Orange = Color(0xFFF39C12)
private val Blue = Color(0xFF0984E3)

/**
 * Mes gains : l'argent du client est conservé par la plateforme, puis versé au vendeur
 * (moins la commission) dès qu'il marque la commande « livrée ».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EarningsRoute(
    onBack: () -> Unit,
    controller: EarningsController = viewModel(factory = EarningsController.Factory),
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    // Retour de la page Stripe → statut relu automatiquement.
    LifecycleResumeEffect(controller) { controller.load(); onPauseOrDispose { } }
    LaunchedEffect(controller) {
        controller.openUrl.collect { url -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
    LaunchedEffect(controller) { controller.messages.collect { snackbar.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.earnings_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "account") { PayoutAccountCard(state.status, state.openingLink, controller::onConnect, controller::onOpenStripeDashboard) }

            when (val e = state.earnings) {
                LoadState.Loading, LoadState.Empty -> item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                is LoadState.Error -> item(key = "error") { InlineError(e.message, controller::load) }
                is LoadState.Ready -> {
                    val d = e.data
                    item(key = "totals") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                                    .background(Brush.linearGradient(listOf(Color(0xFF00A884), Color(0xFF55EFC4)))).padding(20.dp),
                            ) {
                                Column {
                                    Text(stringResource(R.string.earnings_paid), color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelLarge)
                                    Text(Formatters.price(d.paid), color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
                                    Text(stringResource(R.string.earnings_fee_note, d.feePercent.toInt(), Formatters.price(d.fees)),
                                        color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Amount(stringResource(R.string.earnings_pending), Formatters.price(d.pending), stringResource(R.string.earnings_pending_hint), Orange, Modifier.weight(1f))
                                Amount(stringResource(R.string.earnings_due), Formatters.price(d.due), stringResource(R.string.earnings_due_hint), Blue, Modifier.weight(1f))
                            }
                        }
                    }
                    item(key = "how") { HowItWorks(d.feePercent.toInt()) }
                    if (d.history.isNotEmpty()) item(key = "history-title") {
                        Text(stringResource(R.string.earnings_history), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
                    }
                    items(d.history, key = { it.orderId }) { EarningRow(it) }
                }
            }
        }
    }
}

@Composable
private fun PayoutAccountCard(status: PayoutStatus?, busy: Boolean, onConnect: () -> Unit, onDashboard: () -> Unit) {
    val ready = status?.payoutsEnabled == true
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background((if (ready) Green else Orange).copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                    Icon(if (ready) Icons.Filled.CheckCircle else Icons.Filled.Lock, null, tint = if (ready) Green else Orange)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(when {
                            ready -> R.string.payout_ready
                            status?.connected == true -> R.string.payout_incomplete
                            else -> R.string.payout_not_connected
                        }),
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(if (ready) R.string.payout_ready_hint else R.string.payout_connect_hint),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            if (ready) {
                OutlinedButton(onClick = onDashboard, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.payout_open_stripe)) }
            } else {
                Button(onClick = onConnect, enabled = !busy && status != null, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else Text(stringResource(if (status?.connected == true) R.string.payout_continue else R.string.payout_connect))
                }
            }
        }
    }
}

@Composable
private fun Amount(label: String, value: String, hint: String, color: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp, modifier = modifier) {
        Column(Modifier.padding(14.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Les 3 étapes du paiement, expliquées au vendeur. */
@Composable
private fun HowItWorks(fee: Int) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.earnings_how_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            listOf(
                stringResource(R.string.earnings_step1),
                stringResource(R.string.earnings_step2),
                stringResource(R.string.earnings_step3, fee),
            ).forEachIndexed { i, text ->
                Row {
                    Text("${i + 1}", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = 7.dp, vertical = 2.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(text, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun EarningRow(e: Earning) {
    val (label, color) = when (e.state) {
        EarningState.PAID -> R.string.earning_state_paid to Green
        EarningState.DUE -> R.string.earning_state_due to Blue
        EarningState.PENDING -> R.string.earning_state_pending to Orange
    }
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Column(Modifier.weight(1f)) {
                Text("#${e.receiptNumber}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(Formatters.dateTime(e.date), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Formatters.price(e.net), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
                Text(stringResource(label), color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 2.dp))
            }
        }
    }
}
