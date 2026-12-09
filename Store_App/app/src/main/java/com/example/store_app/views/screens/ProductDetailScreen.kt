package com.example.store_app.views.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.LoadState
import com.example.store_app.controllers.ProductDetailController
import com.example.store_app.controllers.ProductDetailEvent
import com.example.store_app.models.Product
import com.example.store_app.views.components.FavoriteButton
import com.example.store_app.views.components.Formatters
import com.example.store_app.views.components.InlineError
import com.example.store_app.views.components.QuantityStepper
import com.example.store_app.views.components.RemoteImage
import com.example.store_app.views.components.SellerCard
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

/** Fond clair fixe derrière les photos : un produit détouré (fond blanc) se fond dedans, même en thème sombre. */
private val PhotoBackground = Color(0xFFF4F5F9)

@Composable
fun ProductDetailRoute(
    productId: String,
    productName: String,
    onBack: () -> Unit,
    onOpenCart: () -> Unit,
    onOpenStore: (id: String, name: String) -> Unit = { _, _ -> },
    onOpenChat: (com.example.store_app.models.Conversation) -> Unit = {},
) {
    val controller: ProductDetailController = viewModel(factory = ProductDetailController.factory(productId))
    val state by controller.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val currentOnOpenCart by rememberUpdatedState(onOpenCart)
    val addedMessage = stringResource(R.string.cart_added)
    val viewCart = stringResource(R.string.cart_view)
    val scope = rememberCoroutineScope()

    // Événement ponctuel : un seul message par ajout, même après une rotation.
    LaunchedEffect(controller) {
        controller.events.collect { event ->
            if (event is ProductDetailEvent.AddedToCart) {
                val result = snackbar.showSnackbar(addedMessage, actionLabel = viewCart, duration = SnackbarDuration.Short)
                if (result == SnackbarResult.ActionPerformed) currentOnOpenCart()
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val s = state) {
                LoadState.Loading, LoadState.Empty -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                is LoadState.Error -> Column(Modifier.statusBarsPadding()) {
                    RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back), onBack, Modifier.padding(12.dp))
                    InlineError(s.message, controller::onRetry, Modifier.padding(16.dp))
                }
                is LoadState.Ready -> ProductDetailContent(s.data, onBack, controller::onAddToCart) {
                    SellerCard(
                        vendorId = s.data.vendorId,
                        productId = s.data.id,
                        onOpenStore = onOpenStore,
                        onOpenChat = onOpenChat,
                        onError = { msg -> scope.launch { snackbar.showSnackbar(msg) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductDetailContent(product: Product, onBack: () -> Unit, onAddToCart: (Int) -> Unit, seller: @Composable () -> Unit) {
    var quantity by rememberSaveable(product.id) { mutableIntStateOf(1) }
    // Visionneuse plein écran : index de la photo ouverte, ou null.
    var viewerIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    val images = product.imageUrls.ifEmpty { listOf("") }
    val pagerState = rememberPagerState { images.size }
    val context = LocalContext.current

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            // ----- Galerie : barre d'actions flottante au-dessus du carrousel -----
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                    .background(PhotoBackground),
            ) {
                Column(Modifier.statusBarsPadding().padding(top = 64.dp, bottom = 12.dp)) {
                    Carousel3D(images, pagerState, onImageClick = { viewerIndex = it })
                    Spacer(Modifier.height(12.dp))
                    if (images.size > 1) Thumbnails(images, pagerState)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back), onBack)
                    Spacer(Modifier.weight(1f))
                    RoundIconButton(Icons.Filled.Share, stringResource(R.string.product_share), {
                        val text = "${product.name} — ${Formatters.price(product.price)}"
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
                    })
                    Spacer(Modifier.width(8.dp))
                    Surface(shape = CircleShape, color = Color.White, shadowElevation = 3.dp) {
                        FavoriteButton(product, withBackground = false, size = 30.dp)
                    }
                }
            }

            // ----- Informations -----
            Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(product.category, product.subCategory).filter(String::isNotBlank).forEach { Tag(it) }
                }
                Spacer(Modifier.height(12.dp))
                Text(product.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        Formatters.price(product.price),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.weight(1f))
                    StockBadge(product)
                }

                Spacer(Modifier.height(18.dp))
                seller()
                Spacer(Modifier.height(14.dp))
                Perks()

                if (product.description.isNotBlank()) {
                    Spacer(Modifier.height(20.dp))
                    Text(stringResource(R.string.product_description), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    ExpandableText(product.description)
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        // ----- Barre d'achat fixe -----
        Surface(shadowElevation = 12.dp, color = MaterialTheme.colorScheme.surface) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                if (product.inStock) {
                    QuantityStepper(
                        quantity = quantity,
                        max = product.quantity,
                        onDecrease = { quantity = (quantity - 1).coerceAtLeast(1) },
                        onIncrease = { quantity = (quantity + 1).coerceAtMost(product.quantity) },
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Button(
                    onClick = { onAddToCart(quantity) },
                    enabled = product.inStock,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.weight(1f).height(54.dp),
                ) {
                    Icon(Icons.Outlined.ShoppingCart, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.product_add_to_cart), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        // Total en direct : prix × quantité.
                        if (product.inStock && quantity > 1) {
                            Text(Formatters.price(product.price * quantity), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    viewerIndex?.let { start ->
        ImageViewer(images, start, onDismiss = { viewerIndex = null })
    }
}

/**
 * Carrousel « 3D » : la photo voisine pivote (rotationY) et rétrécit pendant le glissement.
 * Tout passe par graphicsLayer : seul le GPU travaille, pas de recomposition pendant le défilement.
 * Chaque photo peut aussi être inclinée au doigt (effet 3D) puis revient en place avec un ressort.
 */
@Composable
private fun Carousel3D(images: List<String>, pagerState: PagerState, onImageClick: (Int) -> Unit) {
    HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(horizontal = 40.dp),
        pageSpacing = 12.dp,
        modifier = Modifier.fillMaxWidth(),
    ) { page ->
        val tiltX = remember { Animatable(0f) }
        val tiltY = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()

        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .graphicsLayer {
                    val offset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                    val fraction = offset.absoluteValue.coerceIn(0f, 1f)
                    rotationY = offset.coerceIn(-1f, 1f) * -35f + tiltY.value
                    rotationX = tiltX.value
                    val scale = lerp(1f, 0.82f, fraction)
                    scaleX = scale; scaleY = scale
                    alpha = lerp(1f, 0.55f, fraction)
                    cameraDistance = 12f * density // perspective plus douce
                }
                .shadow(10.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White)
                .pointerInput(page) { detectTapGestures(onTap = { onImageClick(page) }) }
                .pointerInput(page) {
                    // Appui long puis glisser : la photo s'incline en 3D.
                    detectDragGesturesAfterLongPressTilt(
                        onDrag = { dx, dy ->
                            scope.launch { tiltY.snapTo((tiltY.value + dx / 8f).coerceIn(-30f, 30f)) }
                            scope.launch { tiltX.snapTo((tiltX.value - dy / 8f).coerceIn(-30f, 30f)) }
                        },
                        onEnd = {
                            val bounce = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy)
                            scope.launch { tiltX.animateTo(0f, bounce) }
                            scope.launch { tiltY.animateTo(0f, bounce) }
                        },
                    )
                },
        ) {
            // Fit + marge : la photo entière est visible et centrée, jamais coupée.
            RemoteImage(
                url = images[page].ifBlank { null },
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().background(Color.White).padding(16.dp),
            )
        }
    }
}

/** Glisser après un appui long (sinon le glissement horizontal sert à changer de photo). */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.detectDragGesturesAfterLongPressTilt(
    onDrag: (Float, Float) -> Unit,
    onEnd: () -> Unit,
) {
    detectDragGesturesAfterLongPress(
        onDrag = { change, amount ->
            change.consume()
            onDrag(amount.x, amount.y)
        },
        onDragEnd = onEnd,
        onDragCancel = onEnd,
    )
}

/** Miniatures synchronisées avec le carrousel : la sélection suit le glissement, et un toucher y saute. */
@Composable
private fun Thumbnails(images: List<String>, pagerState: PagerState) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    LaunchedEffect(pagerState.currentPage) { listState.animateScrollToItem((pagerState.currentPage - 2).coerceAtLeast(0)) }

    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 40.dp),
    ) {
        itemsIndexed(images) { index, url ->
            val selected = index == pagerState.currentPage
            val size by animateDpAsState(if (selected) 60.dp else 52.dp, label = "thumb")
            RemoteImage(
                url = url.ifBlank { null },
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .border(
                        BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color(0x22000000)),
                        RoundedCornerShape(14.dp),
                    )
                    .clickable { scope.launch { pagerState.animateScrollToPage(index) } }
                    .padding(4.dp),
            )
        }
    }
}

/** Visionneuse plein écran : pincer pour zoomer, double-toucher pour zoomer ×2.5, glisser pour se déplacer. */
@Composable
private fun ImageViewer(images: List<String>, start: Int, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val pager = rememberPagerState(initialPage = start) { images.size }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                var scale by remember { mutableFloatStateOf(1f) }
                var offset by remember { mutableStateOf(Offset.Zero) }
                RemoteImage(
                    url = images[page].ifBlank { null },
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .pointerInput(Unit) {
                            detectTapGestures(onDoubleTap = {
                                if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f
                            })
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 5f)
                                offset = if (scale == 1f) Offset.Zero else offset + pan
                            }
                        }
                        .graphicsLayer {
                            scaleX = scale; scaleY = scale
                            translationX = offset.x; translationY = offset.y
                        },
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.statusBarsPadding().padding(8.dp).align(Alignment.TopEnd)) {
                Icon(Icons.Filled.Close, stringResource(R.string.product_close), tint = Color.White)
            }
            Text(
                "${pager.currentPage + 1} / ${images.size}",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.BottomCenter).padding(32.dp)
                    .clip(CircleShape).background(Color.White.copy(alpha = 0.15f)).padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, shape = CircleShape, color = Color.White, shadowElevation = 3.dp, modifier = modifier.size(42.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, description, tint = Color(0xFF1B1B1F)) }
    }
}

@Composable
private fun Tag(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
private fun StockBadge(product: Product) {
    val color = if (product.inStock) Color(0xFF00A884) else MaterialTheme.colorScheme.error
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(
            if (product.inStock) stringResource(R.string.product_in_stock, product.quantity) else stringResource(R.string.product_out_of_stock),
            color = color,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Trois arguments rassurants, en un coup d'œil. */
@Composable
private fun Perks() {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Perk(Icons.Filled.CheckCircle, stringResource(R.string.product_perk_delivery))
            Perk(Icons.Filled.Refresh, stringResource(R.string.product_perk_return))
            Perk(Icons.Filled.Lock, stringResource(R.string.product_perk_secure))
        }
    }
}

@Composable
private fun Perk(icon: ImageVector, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(96.dp)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** Description repliée à 4 lignes, « Voir plus » si elle est plus longue. */
@Composable
private fun ExpandableText(text: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var overflows by remember { mutableStateOf(false) }
    Column(Modifier.animateContentSize()) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
        )
        AnimatedVisibility(visible = overflows || expanded, enter = fadeIn(), exit = fadeOut()) {
            TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp)) {
                Text(stringResource(if (expanded) R.string.product_see_less else R.string.product_see_more))
            }
        }
    }
}
