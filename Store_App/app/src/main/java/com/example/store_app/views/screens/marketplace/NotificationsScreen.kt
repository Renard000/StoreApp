package com.example.store_app.views.screens.marketplace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.LoadState
import com.example.store_app.controllers.marketplace.NotificationsController
import com.example.store_app.models.AppNotification
import com.example.store_app.views.components.BigEmptyState
import com.example.store_app.views.components.Formatters
import com.example.store_app.views.components.InlineError

private fun styleOf(type: String): Pair<ImageVector, Color> = when (type) {
    "welcome" -> Icons.Filled.Star to Color(0xFF00A884)
    "application" -> Icons.Filled.Info to Color(0xFF6A5AF9)
    "refund" -> Icons.Filled.Refresh to Color(0xFFF39C12)
    "order", "payout" -> Icons.Filled.ShoppingCart to Color(0xFF0984E3)
    "recommendation" -> Icons.Filled.Star to Color(0xFFE84393)
    "moderation" -> Icons.Filled.CheckCircle to Color(0xFF00A884)
    else -> Icons.Filled.Notifications to Color(0xFF5F6368)
}

/** Toutes les notifications (dossier, remboursements, commandes, sélections de l'équipe…). Un toucher ouvre l'écran concerné. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsRoute(
    onBack: () -> Unit,
    onOpen: (AppNotification) -> Unit,
    controller: NotificationsController = viewModel(factory = NotificationsController.Factory),
) {
    val state by controller.items.collectAsStateWithLifecycle()
    LifecycleResumeEffect(controller) {
        controller.start()
        onPauseOrDispose { controller.stop(); controller.markAllRead() }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.notifications_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val s = state) {
                LoadState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                is LoadState.Error -> InlineError(s.message, { controller.start() }, Modifier.padding(16.dp))
                LoadState.Empty -> BigEmptyState(Icons.Filled.Notifications, stringResource(R.string.notifications_empty_title), stringResource(R.string.notifications_empty_message), Modifier.align(Alignment.Center))
                is LoadState.Ready -> LazyColumn(contentPadding = PaddingValues(12.dp)) {
                    items(s.data, key = { it.id }) { n -> NotificationRow(n, onOpen, Modifier.animateItem()) }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(n: AppNotification, onOpen: (AppNotification) -> Unit, modifier: Modifier = Modifier) {
    val (icon, color) = styleOf(n.type)
    Surface(
        onClick = { onOpen(n) },
        shape = MaterialTheme.shapes.large,
        color = if (n.read) Color.Transparent else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        modifier = modifier.fillMaxWidth().padding(vertical = 3.dp),
    ) {
        Row(Modifier.padding(12.dp)) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = if (n.read) FontWeight.Medium else FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (!n.read) Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                }
                if (n.body.isNotBlank()) Text(n.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(Formatters.dateTime(n.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
