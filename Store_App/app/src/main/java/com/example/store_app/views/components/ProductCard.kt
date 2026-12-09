package com.example.store_app.views.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.store_app.R
import com.example.store_app.models.CartItem
import com.example.store_app.models.Product
import com.example.store_app.models.Repositories
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Fond clair fixe des vignettes : un produit sur fond blanc s'y fond, même en thème sombre. */
private val ThumbBackground = Color(0xFFF4F5F9)

/**
 * Carte produit :
 * - photo entière (Fit) et centrée sur un fond doux, jamais coupée ;
 * - la carte « s'enfonce » légèrement quand on appuie (retour tactile visuel) ;
 * - bouton + pour ajouter au panier sans ouvrir la fiche (devient ✓ une seconde).
 */
@Composable
fun ProductCard(product: Product, onClick: (Product) -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(stiffness = 600f), label = "press")

    Surface(
        onClick = { onClick(product) },
        interactionSource = interaction,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        Column(Modifier.padding(8.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ThumbBackground),
            ) {
                RemoteImage(
                    url = product.mainImageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(10.dp).graphicsLayer { alpha = if (product.inStock) 1f else 0.5f },
                )
                FavoriteButton(product, Modifier.align(Alignment.TopEnd), size = 30.dp)
                if (!product.inStock) {
                    Text(
                        text = stringResource(R.string.product_out_of_stock),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 2.dp)) {
                if (product.subCategory.isNotBlank() || product.category.isNotBlank()) {
                    Text(
                        text = product.subCategory.ifBlank { product.category }.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    minLines = 2, // hauteur identique pour toutes les cartes : grille bien alignée
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = Formatters.price(product.price),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    if (product.inStock) QuickAddButton(product)
                }
            }
        }
    }
}

@Composable
private fun QuickAddButton(product: Product) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var added by remember { mutableStateOf(false) }
    LaunchedEffect(added) { if (added) { delay(1200); added = false } }

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            added = true
            Repositories.activity.track("add_to_cart", product.id)
            scope.launch {
                Repositories.cart.add(
                    CartItem(
                        productId = product.id,
                        name = product.name,
                        imageUrl = product.mainImageUrl,
                        unitPrice = product.price,
                        quantity = 1,
                        maxQuantity = product.quantity,
                    ),
                )
            }
        },
        shape = CircleShape,
        color = if (added) Color(0xFF00A884) else MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(34.dp),
    ) {
        AnimatedContent(added, transitionSpec = { scaleIn() togetherWith scaleOut() }, label = "add") { done ->
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (done) Icons.Filled.Check else Icons.Filled.Add,
                    contentDescription = stringResource(R.string.product_add_to_cart),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun ProductCardSkeleton(pulse: State<Float>, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.surfaceVariant
    Column(modifier.padding(8.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).skeleton(pulse, color, RoundedCornerShape(14.dp)))
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth(0.4f).height(10.dp).skeleton(pulse, color, MaterialTheme.shapes.small))
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth(0.85f).height(12.dp).skeleton(pulse, color, MaterialTheme.shapes.small))
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(70.dp).height(16.dp).skeleton(pulse, color, MaterialTheme.shapes.small))
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(34.dp).skeleton(pulse, color, CircleShape))
        }
    }
}
