package com.example.store_app.views.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Fond « aurore » : deux halos qui dérivent lentement.
 * Les pinceaux sont créés une seule fois (drawWithCache) ; l'animation n'est lue
 * qu'en phase de dessin, donc aucune recomposition ni allocation par image.
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val drift by rememberInfiniteTransition(label = "aurora").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "drift",
    )

    Box(
        content = content,
        modifier = modifier.drawWithCache {
            val r1 = size.minDimension * 0.75f
            val r2 = size.minDimension * 0.65f
            val halo1 = Brush.radialGradient(
                listOf(colors.primary.copy(alpha = 0.20f), Color.Transparent), Offset.Zero, r1,
            )
            val halo2 = Brush.radialGradient(
                listOf(colors.tertiary.copy(alpha = 0.16f), Color.Transparent), Offset.Zero, r2,
            )
            onDrawBehind {
                drawRect(colors.background)
                translate(size.width * (0.05f + 0.25f * drift), size.height * (0.02f + 0.08f * drift)) {
                    drawCircle(halo1, r1, Offset.Zero)
                }
                translate(size.width * (0.95f - 0.25f * drift), size.height * (0.92f - 0.10f * drift)) {
                    drawCircle(halo2, r2, Offset.Zero)
                }
            }
        },
    )
}

/**
 * Illustration vectorielle dessinée au Canvas : aucun PNG à décoder,
 * nette sur tous les écrans et compatible thème sombre.
 */
@Composable
fun AuthIllustration(modifier: Modifier = Modifier, size: Dp = 168.dp) {
    val colors = MaterialTheme.colorScheme
    val float by rememberInfiniteTransition(label = "float").animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(2_800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "floatY",
    )

    Spacer(
        modifier = modifier
            .size(size)
            .graphicsLayer { translationY = float.dp.toPx() }
            .drawWithCache {
                val w = this.size.width
                val h = this.size.height
                val primary = colors.primary
                val tertiary = colors.tertiary

                val halo = Brush.radialGradient(listOf(primary.copy(alpha = 0.18f), Color.Transparent))
                val cardPos = Offset(w * 0.2f, h * 0.14f)
                val cardSize = Size(w * 0.6f, h * 0.7f)
                val corner = CornerRadius(w * 0.08f)
                val pill = CornerRadius(h)

                val avatarC = Offset(w / 2f, h * 0.34f)
                val avatarR = w * 0.1f
                val avatarBrush = Brush.linearGradient(
                    listOf(primary, tertiary), avatarC - Offset(avatarR, avatarR), avatarC + Offset(avatarR, avatarR),
                )
                val avatarClip = Path().apply { addOval(Rect(avatarC, avatarR)) }

                val badgeC = Offset(w * 0.77f, h * 0.76f)
                val badgeR = w * 0.11f
                val badgeBrush = Brush.linearGradient(
                    listOf(primary, tertiary), badgeC - Offset(badgeR, badgeR), badgeC + Offset(badgeR, badgeR),
                )
                val lockBody = Size(badgeR * 0.9f, badgeR * 0.7f)
                val lockTop = badgeC.y - lockBody.height * 0.15f

                val lineW = cardSize.width * 0.7f
                val lineX = w / 2f - lineW / 2f
                val stroke = Stroke(1.dp.toPx())

                onDrawBehind {
                    drawCircle(halo)

                    // Carte + ombre douce
                    drawRoundRect(Color.Black.copy(alpha = 0.06f), cardPos + Offset(0f, 6.dp.toPx()), cardSize, corner)
                    drawRoundRect(colors.surface, cardPos, cardSize, corner)
                    drawRoundRect(colors.outline, cardPos, cardSize, corner, style = stroke)

                    // Avatar
                    drawCircle(avatarBrush, avatarR, avatarC)
                    clipPath(avatarClip) {
                        drawCircle(Color.White, avatarR * 0.34f, avatarC - Offset(0f, avatarR * 0.2f))
                        drawOval(
                            Color.White,
                            Offset(avatarC.x - avatarR * 0.6f, avatarC.y + avatarR * 0.28f),
                            Size(avatarR * 1.2f, avatarR * 1.1f),
                        )
                    }

                    // Champs et bouton miniatures
                    drawRoundRect(primary.copy(alpha = 0.12f), Offset(lineX, h * 0.52f), Size(lineW, h * 0.06f), pill)
                    drawRoundRect(primary.copy(alpha = 0.12f), Offset(lineX, h * 0.61f), Size(lineW, h * 0.06f), pill)
                    drawRoundRect(primary, Offset(lineX, h * 0.71f), Size(lineW * 0.55f, h * 0.055f), pill)

                    // Badge cadenas
                    drawCircle(colors.surface, badgeR + 3.dp.toPx(), badgeC)
                    drawCircle(badgeBrush, badgeR, badgeC)
                    drawArc(
                        Color.White, 180f, 180f, false,
                        topLeft = Offset(badgeC.x - badgeR * 0.3f, lockTop - badgeR * 0.4f),
                        size = Size(badgeR * 0.6f, badgeR * 0.8f),
                        style = Stroke(badgeR * 0.14f),
                    )
                    drawRoundRect(
                        Color.White,
                        Offset(badgeC.x - lockBody.width / 2f, lockTop),
                        lockBody,
                        CornerRadius(badgeR * 0.15f),
                    )
                    drawCircle(primary, badgeR * 0.1f, Offset(badgeC.x, lockTop + lockBody.height * 0.45f))

                    // Étincelles
                    drawCircle(tertiary.copy(alpha = 0.5f), w * 0.02f, Offset(w * 0.14f, h * 0.3f))
                    drawCircle(primary.copy(alpha = 0.4f), w * 0.014f, Offset(w * 0.86f, h * 0.2f))
                    drawCircle(tertiary.copy(alpha = 0.35f), w * 0.012f, Offset(w * 0.12f, h * 0.78f))
                }
            },
    )
}
