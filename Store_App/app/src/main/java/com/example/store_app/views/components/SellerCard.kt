package com.example.store_app.views.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.marketplace.SellerController
import com.example.store_app.models.Conversation

/**
 * « Vendu par … » : la boutique derrière le produit, avec « Voir la boutique » et « Contacter ».
 * C'est ce qui rend la marketplace visible pour l'acheteur.
 */
@Composable
fun SellerCard(
    vendorId: String,
    productId: String?,
    onOpenStore: (id: String, name: String) -> Unit,
    onOpenChat: (Conversation) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (vendorId.isBlank()) return
    val controller: SellerController = viewModel(key = "seller-$vendorId", factory = SellerController.factory(vendorId))
    val state by controller.state.collectAsStateWithLifecycle()
    val open by rememberUpdatedState(onOpenChat)
    val err by rememberUpdatedState(onError)
    LaunchedEffect(controller) { controller.opened.collect { open(it) } }
    LaunchedEffect(controller) { controller.errors.collect { err(it) } }
    val name = state.storeName ?: stringResource(R.string.seller_unknown)
    val initials = name.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")

    Surface(
        onClick = { onOpenStore(vendorId, name) },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InitialsAvatar(initials, vendorId, size = 46.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.seller_sold_by), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val details = listOfNotNull(
                        state.city.takeIf(String::isNotBlank),
                        if (state.productCount > 0) pluralStringResource(R.plurals.store_product_count, state.productCount, state.productCount) else null,
                    ).joinToString(" · ")
                    if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!state.isMine) {
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(onClick = { controller.onContact(productId) }, enabled = !state.opening, modifier = Modifier.fillMaxWidth()) {
                    if (state.opening) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else {
                        Icon(AppIcons.Chat, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.seller_contact))
                    }
                }
            }
        }
    }
}

/** Bouton seul « Contacter la boutique » (vitrine d'une boutique). Caché sur sa propre boutique. */
@Composable
fun ContactSellerButton(
    vendorId: String,
    onOpenChat: (Conversation) -> Unit,
    modifier: Modifier = Modifier,
) {
    val controller: SellerController = viewModel(key = "seller-$vendorId", factory = SellerController.factory(vendorId))
    val state by controller.state.collectAsStateWithLifecycle()
    val open by rememberUpdatedState(onOpenChat)
    LaunchedEffect(controller) { controller.opened.collect { open(it) } }
    if (state.isMine) return
    FilledTonalButton(onClick = { controller.onContact(null) }, enabled = !state.opening, modifier = modifier) {
        Icon(AppIcons.Chat, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.seller_contact))
    }
}
