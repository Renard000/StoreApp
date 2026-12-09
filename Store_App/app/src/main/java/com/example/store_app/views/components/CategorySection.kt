package com.example.store_app.views.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import com.example.store_app.R
import com.example.store_app.controllers.LoadState
import com.example.store_app.models.Category

private val SIDE_PADDING = 16.dp
private val SPACING = 8.dp
private val MAX_ICON = 72.dp

/** Jusqu'à 4 catégories : elles se partagent toute la largeur, sans défilement. */
private const val MAX_FIXED = 4

/** Au-delà : 4,5 catégories visibles. La moitié de la 5ᵉ montre qu'on peut faire défiler. */
private const val VISIBLE_WHEN_SCROLLING = 4.5f

@Composable
fun CategorySection(
    state: LoadState<List<Category>>,
    onCategoryClick: (Category) -> Unit,
    onSeeAll: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state is LoadState.Empty) return

    Column(modifier) {
        SectionHeader(
            title = stringResource(R.string.home_categories),
            count = (state as? LoadState.Ready)?.data?.size,
            actionLabel = if (state is LoadState.Ready) stringResource(R.string.action_see_all) else null,
            onAction = onSeeAll,
            modifier = Modifier.padding(start = SIDE_PADDING, end = 4.dp),
        )
        Spacer(Modifier.height(4.dp))
        AnimatedContent(
            targetState = state,
            contentKey = { it::class },
            transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(250)) },
            label = "categories",
        ) { current ->
            when (current) {
                LoadState.Loading -> CategoryRowSkeleton()
                is LoadState.Ready -> CategoryRow(current.data, onCategoryClick)
                is LoadState.Error -> InlineError(current.message, onRetry, Modifier.padding(horizontal = SIDE_PADDING))
                LoadState.Empty -> Unit
            }
        }
    }
}

/** Largeur d'un élément pour que `slots` éléments remplissent exactement l'écran. */
private fun itemWidth(maxWidth: Dp, slots: Float): Dp =
    (maxWidth - SIDE_PADDING * 2 - SPACING * (kotlin.math.ceil(slots).toInt() - 1)) / slots

@Composable
private fun CategoryRow(categories: List<Category>, onCategoryClick: (Category) -> Unit) {
    // BoxWithConstraints : on connaît la largeur réelle (téléphone, tablette, paysage).
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Calculé ICI, dans le scope de BoxWithConstraints : maxWidth n'est pas lisible dans Row.
        val fixedWidth = itemWidth(maxWidth, MAX_FIXED.toFloat())
        val scrollingWidth = itemWidth(maxWidth, VISIBLE_WHEN_SCROLLING)

        if (categories.size <= MAX_FIXED) {
            // Peu de catégories : réparties à parts égales, alignées d'un bord à l'autre.
            Row(
                horizontalArrangement = Arrangement.spacedBy(SPACING),
                modifier = Modifier.padding(horizontal = SIDE_PADDING),
            ) {
                categories.forEach { CategoryChip(it, onCategoryClick, Modifier.weight(1f), iconSize = fixedWidth) }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = SIDE_PADDING),
                horizontalArrangement = Arrangement.spacedBy(SPACING),
            ) {
                items(categories, key = { it.id }, contentType = { "category" }) { category ->
                    CategoryChip(category, onCategoryClick, Modifier.width(scrollingWidth), iconSize = scrollingWidth)
                }
            }
        }
    }
}

/** Icône ronde + nom. Public : réutilisé par l'écran « Toutes les catégories ». */
@Composable
fun CategoryChip(
    category: Category,
    onClick: (Category) -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = MAX_ICON,
) {
    val icon = (iconSize - 8.dp).coerceAtMost(MAX_ICON)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button) { onClick(category) }
            .padding(vertical = 6.dp),
    ) {
        RemoteImage(
            url = category.imageUrl,
            contentDescription = null,
            modifier = Modifier
                .size(icon)
                .clip(CircleShape),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = category.name,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
private fun CategoryRowSkeleton() {
    val pulse = rememberPulseAlpha()
    val color = MaterialTheme.colorScheme.surfaceVariant
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val icon = (itemWidth(maxWidth, MAX_FIXED.toFloat()) - 8.dp).coerceAtMost(MAX_ICON)
        Row(
            horizontalArrangement = Arrangement.spacedBy(SPACING),
            modifier = Modifier.padding(horizontal = SIDE_PADDING),
        ) {
            repeat(MAX_FIXED) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                ) {
                    Box(Modifier.size(icon).skeleton(pulse, color, CircleShape))
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.size(width = 48.dp, height = 10.dp).skeleton(pulse, color, MaterialTheme.shapes.small))
                }
            }
        }
    }
}
