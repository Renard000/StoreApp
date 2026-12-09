package com.example.store_app.views.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.store_app.R
import com.example.store_app.controllers.LoadState
import com.example.store_app.models.Banner
import kotlinx.coroutines.delay

/** Même format que celui conseillé dans le panneau admin : 1200 × 400 px. */
private const val BANNER_RATIO = 3f
private const val AUTO_SCROLL_DELAY_MS = 4_000L
private const val SLIDE_DURATION_MS = 600

/**
 * Nombre de pages « virtuelles » pour défiler à l'infini.
 * Le pager ne compose que la page visible : 10 000 pages ne coûtent rien en mémoire.
 */
private const val LOOP_PAGE_COUNT = 10_000

/** Section complète : chargement, erreur, vide ou carrousel, avec un fondu entre les états. */
@Composable
fun BannerSection(
    state: LoadState<List<Banner>>,
    onRetry: () -> Unit,
    onBannerClick: (Banner) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = state,
        // On anime seulement quand le TYPE d'état change (Loading → Ready…).
        contentKey = { it::class },
        transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(250)) },
        label = "banners",
        modifier = modifier,
    ) { current ->
        when (current) {
            LoadState.Loading -> BannerPlaceholder()
            is LoadState.Ready -> BannerCarousel(current.data, onBannerClick)
            is LoadState.Error -> InlineError(current.message, onRetry)
            LoadState.Empty -> Unit // aucune bannière : la section disparaît
        }
    }
}

@Composable
fun BannerCarousel(
    banners: List<Banner>,
    onBannerClick: (Banner) -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = banners.size
    val looping = count > 1
    val pagerState = rememberPagerState(initialPage = if (looping) middlePageFor(count) else 0) {
        if (looping) LOOP_PAGE_COUNT else count
    }

    AutoScroll(pagerState, enabled = looping)

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(BANNER_RATIO)
                .clip(MaterialTheme.shapes.large),
        ) { page ->
            val index = page % count
            val banner = banners[index]
            RemoteImage(
                url = banner.imageUrl,
                contentDescription = stringResource(R.string.home_banner_description, index + 1, count),
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onBannerClick(banner) },
            )
        }

        if (looping) {
            PagerIndicator(
                count = count,
                currentIndex = { pagerState.currentPage % count },
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

/**
 * Défilement automatique, qui respecte le cycle de vie :
 * - s'arrête dès que l'utilisateur fait glisser une bannière, puis reprend ;
 * - s'arrête quand l'app passe en arrière-plan (repeatOnLifecycle RESUMED) ;
 * - s'arrête aussi quand la section sort de l'écran, car la LazyColumn retire alors le composant.
 */
@Composable
private fun AutoScroll(pagerState: PagerState, enabled: Boolean) {
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(pagerState, enabled, isDragged, lifecycleOwner) {
        if (!enabled || isDragged) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(AUTO_SCROLL_DELAY_MS)
                pagerState.animateScrollToPage(
                    page = pagerState.currentPage + 1,
                    animationSpec = tween(SLIDE_DURATION_MS),
                )
            }
        }
    }
}

@Composable
private fun PagerIndicator(count: Int, currentIndex: () -> Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val current = currentIndex() // seule cette rangée se redessine au changement de page
        repeat(count) { index ->
            val selected = index == current
            val width by animateDpAsState(if (selected) 20.dp else 6.dp, label = "dotWidth")
            val color by animateColorAsState(
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                label = "dotColor",
            )
            Box(
                Modifier
                    .height(6.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

/** Squelette pendant le chargement. L'animation s'arrête dès qu'il disparaît. */
@Composable
private fun BannerPlaceholder() {
    val pulse = rememberPulseAlpha()
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(BANNER_RATIO)
            .skeleton(pulse, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.large),
    )
}

/** Page de départ au milieu, alignée sur la première bannière (on peut glisser dans les deux sens). */
private fun middlePageFor(count: Int): Int {
    val middle = LOOP_PAGE_COUNT / 2
    return middle - middle % count
}
