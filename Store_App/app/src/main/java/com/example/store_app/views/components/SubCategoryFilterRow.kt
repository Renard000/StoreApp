package com.example.store_app.views.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.store_app.R
import com.example.store_app.controllers.LoadState
import com.example.store_app.models.SubCategory

private val TILE_WIDTH = 110.dp
private val TILE_IMAGE = 32.dp

/** Sous-catégories utilisées comme filtre : « Tout » puis chaque sous-catégorie. */
@Composable
fun SubCategoryFilterRow(
    state: LoadState<List<SubCategory>>,
    selected: String?,
    onSelect: (SubCategory?) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        LoadState.Loading -> {
            val pulse = rememberPulseAlpha()
            val color = MaterialTheme.colorScheme.surfaceVariant
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
                repeat(4) { Box(Modifier.size(TILE_WIDTH, 42.dp).skeleton(pulse, color, CircleShape)) }
            }
        }
        is LoadState.Error -> InlineError(state.message, onRetry, modifier)
        LoadState.Empty -> Unit // pas de sous-catégorie : pas de filtre, les produits suffisent
        is LoadState.Ready -> LazyRow(
            // La grille parente a déjà 16 dp de marge : pas de marge en plus ici.
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = modifier,
        ) {
            item(key = "all", contentType = "tile") {
                FilterTile(label = stringResource(R.string.filter_all), selected = selected == null, onClick = { onSelect(null) }) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(TILE_IMAGE).clip(CircleShape),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
            }
            items(state.data, key = { it.id }, contentType = { "tile" }) { sub ->
                FilterTile(label = sub.name, selected = sub.name == selected, onClick = { onSelect(sub) }) {
                    RemoteImage(sub.imageUrl, null, Modifier.size(TILE_IMAGE).clip(CircleShape))
                }
            }
        }
    }
}

/** Filtre en forme de pilule : petite image ronde + nom. Couleurs animées à la sélection. */
@Composable
private fun FilterTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    image: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(if (selected) colors.primary else colors.surface, label = "bg")
    val content by animateColorAsState(if (selected) colors.onPrimary else colors.onSurface, label = "fg")

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = background,
        shadowElevation = if (selected) 4.dp else 1.dp,
        modifier = Modifier.semantics { this.selected = selected },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 5.dp, end = 16.dp, top = 5.dp, bottom = 5.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(TILE_IMAGE).clip(CircleShape).background(colors.surfaceVariant),
            ) { image() }
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
