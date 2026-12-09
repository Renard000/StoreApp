package com.example.store_app.views.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.store_app.R
import com.example.store_app.controllers.LocalFavorites
import com.example.store_app.models.Product
import kotlinx.coroutines.launch

val FavoriteRed = Color(0xFFE53950)

/**
 * Cœur animé : rebond (ressort) + vibration légère au clic.
 * L'animation passe par graphicsLayer : seule la phase de dessin travaille, pas la mise en page.
 */
@Composable
fun FavoriteButton(
    product: Product,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    withBackground: Boolean = true,
) {
    val favorites = LocalFavorites.current
    val ids by favorites.ids.collectAsStateWithLifecycle()
    val isFavorite = product.id in ids
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    IconButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            favorites.toggle(product)
            scope.launch {
                scale.snapTo(0.6f)
                scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMedium))
            }
        },
        modifier = modifier.size(size + 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .then(if (withBackground) Modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)) else Modifier),
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
                tint = if (isFavorite) FavoriteRed else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(size * 0.58f)
                    .graphicsLayer { scaleX = scale.value; scaleY = scale.value },
            )
        }
    }
}
