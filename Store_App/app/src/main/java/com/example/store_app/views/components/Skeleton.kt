package com.example.store_app.views.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Une SEULE animation partagée par tous les squelettes d'une section : ils pulsent ensemble.
 * L'animation n'existe que tant que les squelettes sont affichés.
 */
@Composable
fun rememberPulseAlpha(): State<Float> =
    rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "pulseAlpha",
    )

/** Zone grise qui pulse. L'opacité est lue en phase de dessin : aucune recomposition à chaque image. */
fun Modifier.skeleton(alpha: State<Float>, color: Color, shape: Shape): Modifier =
    this
        .graphicsLayer { this.alpha = alpha.value }
        .clip(shape)
        .background(color)
