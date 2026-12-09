package com.example.store_app.views.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.absoluteValue

/** Palette de dégradés joyeux : chaque nom tombe toujours sur la même couleur (hash stable). */
private val Gradients = listOf(
    Color(0xFF6A5AF9) to Color(0xFF9B8CFF),
    Color(0xFFFF6B6B) to Color(0xFFFFA36C),
    Color(0xFF00B894) to Color(0xFF55EFC4),
    Color(0xFF0984E3) to Color(0xFF74B9FF),
    Color(0xFFE84393) to Color(0xFFFD79A8),
    Color(0xFFF39C12) to Color(0xFFFDCB6E),
    Color(0xFF00A8A8) to Color(0xFF81ECEC),
)

fun gradientFor(key: String): Brush {
    val (a, b) = Gradients[key.hashCode().absoluteValue % Gradients.size]
    return Brush.linearGradient(listOf(a, b))
}

@Composable
fun InitialsAvatar(initials: String, key: String, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    val brush = remember(key) { gradientFor(key) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size).clip(CircleShape).background(brush),
    ) {
        Text(
            text = initials.ifBlank { "?" },
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.38f).sp,
        )
    }
}

/** Grand pictogramme + titre + message : états vides accueillants plutôt qu'un écran blanc. */
@Composable
fun BigEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.padding(32.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(112.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
        }
        Spacer(Modifier.size(20.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.size(8.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.size(20.dp))
        action()
    }
}
