package com.example.store_app.views.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.store_app.models.SubCategory

/** Carte d'une sous-catégorie : image carrée + nom. */
@Composable
fun SubCategoryTile(
    subCategory: SubCategory,
    onClick: (SubCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = { onClick(subCategory) },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = modifier,
    ) {
        Column {
            RemoteImage(
                url = subCategory.imageUrl,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            )
            Text(
                text = subCategory.name,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
fun SubCategoryTileSkeleton(pulse: State<Float>, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(0.82f) // même hauteur qu'une vraie carte : rien ne « saute » à l'arrivée des données
            .skeleton(pulse, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium),
    )
}
