package com.example.store_app.views.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.store_app.R

/** Sélecteur − n +. À 1, le bouton « − » devient une corbeille si `onRemoveAtOne` est fourni. */
@Composable
fun QuantityStepper(
    quantity: Int,
    max: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier,
    removeAtOne: Boolean = false,
    /** Valeur minimale (0 pour « aucun article », ex. remboursement). */
    min: Int = 1,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val showTrash = removeAtOne && quantity <= 1
            IconButton(onClick = onDecrease, enabled = showTrash || quantity > min) {
                if (showTrash) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.cart_remove), tint = MaterialTheme.colorScheme.error)
                } else {
                    Text("−", style = MaterialTheme.typography.titleMedium)
                }
            }
            Text(
                text = quantity.toString(),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 24.dp),
            )
            IconButton(onClick = onIncrease, enabled = quantity < max) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cart_increase))
            }
        }
    }
}
