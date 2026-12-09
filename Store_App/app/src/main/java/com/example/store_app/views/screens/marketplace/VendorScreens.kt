package com.example.store_app.views.screens.marketplace

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.LoadState
import com.example.store_app.controllers.marketplace.OpenStoreController
import com.example.store_app.controllers.marketplace.ProductEditorController
import com.example.store_app.controllers.marketplace.VendorDashboardController
import com.example.store_app.controllers.marketplace.VendorOrdersController
import com.example.store_app.controllers.marketplace.VendorProductsController
import com.example.store_app.models.Fulfillment
import com.example.store_app.models.Product
import com.example.store_app.models.VendorOrder
import com.example.store_app.views.components.AppIcons
import com.example.store_app.views.components.BigEmptyState
import com.example.store_app.views.components.Formatters
import com.example.store_app.views.components.InitialsAvatar
import com.example.store_app.views.components.InlineError
import com.example.store_app.views.components.RemoteImage
import com.example.store_app.views.components.gradientFor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleTopBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}

// =====================================================================
// Devenir vendeur
// =====================================================================
@Composable
fun OpenStoreRoute(
    onBack: () -> Unit,
    onOpened: () -> Unit,
    controller: OpenStoreController = viewModel(factory = OpenStoreController.Factory),
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val currentOnOpened by rememberUpdatedState(onOpened)
    LaunchedEffect(controller) { controller.done.collect { currentOnOpened() } }
    val brush = remember(state.name) { gradientFor(state.name.ifBlank { "store" }) }

    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0), containerColor = MaterialTheme.colorScheme.background,
        topBar = { SimpleTopBar(stringResource(R.string.vendor_open_title), onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(20.dp)) {
            // Aperçu en direct de la future boutique.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(brush).padding(20.dp),
            ) {
                Box(Modifier.clip(CircleShape).background(Color.White).padding(3.dp)) {
                    InitialsAvatar(state.name.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString(""), state.name.ifBlank { "store" }, size = 60.dp)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(state.name.ifBlank { stringResource(R.string.vendor_store_preview) }, color = Color.White,
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(state.description.ifBlank { stringResource(R.string.vendor_store_preview_desc) }, color = Color.White.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.vendor_open_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(state.name, controller::onName, label = { Text(stringResource(R.string.vendor_store_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(state.description, controller::onDescription, label = { Text(stringResource(R.string.vendor_store_description)) },
                minLines = 3, maxLines = 5, supportingText = { Text("${state.description.length}/300") }, modifier = Modifier.fillMaxWidth())
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(20.dp))
            Button(onClick = controller::onSubmit, enabled = state.canSubmit, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(54.dp)) {
                if (state.isSaving) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Text(stringResource(R.string.vendor_open_button))
            }
        }
    }
}

// =====================================================================
// Tableau de bord vendeur
// =====================================================================
@Composable
fun VendorDashboardRoute(
    onBack: () -> Unit,
    onProducts: (vendorId: String) -> Unit,
    onAddProduct: () -> Unit,
    onOrders: () -> Unit,
    onMessages: () -> Unit,
    onViewStore: (id: String, name: String) -> Unit,
    onEarnings: () -> Unit = {},
    onRefunds: () -> Unit = {},
    controller: VendorDashboardController = viewModel(factory = VendorDashboardController.Factory),
) {
    val state by controller.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(controller) { controller.load(); onPauseOrDispose { } }
    val profile = state.profile
    val storeName = profile?.let { it.storeName.ifBlank { it.fullName } }.orEmpty()
    val brush = remember(profile?.id) { gradientFor(profile?.id ?: "x") }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(brush).statusBarsPadding().padding(16.dp)) {
                Column {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back), tint = Color.White) }
                    Text(stringResource(R.string.vendor_space), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge)
                    Text(storeName, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    val d = (state.dashboard as? LoadState.Ready)?.data
                    Text(stringResource(R.string.vendor_today), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                    Text(d?.let { Formatters.price(it.todayRevenue) } ?: "—", color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(24.dp))
                }
            }
            when (val s = state.dashboard) {
                is LoadState.Error -> InlineError(s.message, controller::load, Modifier.padding(16.dp))
                else -> {
                    val d = (s as? LoadState.Ready)?.data
                    Column(Modifier.padding(horizontal = 16.dp).padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Stat(stringResource(R.string.vendor_revenue), d?.let { Formatters.price(it.revenue) } ?: "—", Color(0xFF00A884), Modifier.weight(1f))
                            Stat(stringResource(R.string.vendor_units_sold), d?.unitsSold?.toString() ?: "—", Color(0xFF6A5AF9), Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Stat(stringResource(R.string.vendor_to_ship), d?.toShip?.toString() ?: "—", Color(0xFFF39C12), Modifier.weight(1f))
                            Stat(stringResource(R.string.vendor_products), d?.productCount?.toString() ?: "—", Color(0xFF0984E3), Modifier.weight(1f))
                        }
                        if ((d?.lowStock ?: 0) > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.errorContainer).padding(14.dp)) {
                                Icon(Icons.Filled.Warning, null, tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(10.dp))
                                Text(stringResource(R.string.vendor_low_stock, d!!.lowStock), color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.padding(horizontal = 16.dp)) {
                Column {
                    VendorMenu(Icons.Filled.Add, stringResource(R.string.vendor_add_product), onClick = onAddProduct)
                    VendorMenu(Icons.AutoMirrored.Filled.List, stringResource(R.string.vendor_my_products)) { profile?.id?.let(onProducts) }
                    VendorMenu(Icons.Filled.ShoppingCart, stringResource(R.string.vendor_orders),
                        badge = (state.dashboard as? LoadState.Ready)?.data?.toShip ?: 0, onClick = onOrders)
                    VendorMenu(Icons.Filled.CheckCircle, stringResource(R.string.earnings_title), onClick = onEarnings)
                    VendorMenu(Icons.Filled.Warning, stringResource(R.string.vendor_refunds), onClick = onRefunds)
                    VendorMenu(AppIcons.Chat, stringResource(R.string.chat_title), onClick = onMessages)
                    VendorMenu(AppIcons.Storefront, stringResource(R.string.vendor_view_store)) { profile?.let { onViewStore(it.id, storeName) } }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Stat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp, modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun VendorMenu(icon: ImageVector, label: String, badge: Int = 0, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (badge > 0) Text(badge.toString(), color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(end = 6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error).padding(horizontal = 8.dp, vertical = 2.dp))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// =====================================================================
// Mes produits
// =====================================================================
@Composable
fun VendorProductsRoute(
    vendorId: String,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Product) -> Unit,
    controller: VendorProductsController = viewModel(key = "vp-$vendorId", factory = VendorProductsController.factory(vendorId)),
) {
    val feed by controller.feed.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var toDelete by remember { mutableStateOf<Product?>(null) }
    LaunchedEffect(controller) { controller.messages.collect { snackbar.showSnackbar(it) } }
    // Retour de l'éditeur : la liste reflète la modification.
    var firstResume by remember { mutableStateOf(true) }
    LifecycleResumeEffect(controller) { if (firstResume) firstResume = false else controller.refresh(); onPauseOrDispose { } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SimpleTopBar(stringResource(R.string.vendor_my_products), onBack) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onAdd, icon = { Icon(Icons.Filled.Add, null) }, text = { Text(stringResource(R.string.vendor_add_product)) })
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val items = feed.items) {
                LoadState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                is LoadState.Error -> InlineError(items.message, controller::refresh, Modifier.padding(16.dp))
                LoadState.Empty -> BigEmptyState(AppIcons.Storefront, stringResource(R.string.vendor_no_products_title), stringResource(R.string.vendor_no_products_message), Modifier.align(Alignment.Center)) {
                    Button(onClick = onAdd) { Text(stringResource(R.string.vendor_add_product)) }
                }
                is LoadState.Ready -> LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(items.data, key = { it.id }) { p ->
                        Surface(onClick = { onEdit(p) }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.animateItem()) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                                RemoteImage(p.mainImageUrl, null, Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF4F5F9)), ContentScale.Fit)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(Formatters.price(p.price), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    val low = p.quantity <= 3
                                    Text(stringResource(R.string.vendor_stock, p.quantity), style = MaterialTheme.typography.labelMedium,
                                        color = if (low) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onEdit(p) }) { Icon(Icons.Filled.Edit, stringResource(R.string.vendor_edit)) }
                                IconButton(onClick = { toDelete = p }) { Icon(Icons.Filled.Delete, stringResource(R.string.vendor_delete), tint = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            icon = { Icon(Icons.Filled.Delete, null) },
            title = { Text(stringResource(R.string.vendor_delete_title)) },
            text = { Text(stringResource(R.string.vendor_delete_message, p.name)) },
            confirmButton = { TextButton(onClick = { controller.onDelete(p.id); toDelete = null }) { Text(stringResource(R.string.vendor_delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.dialog_cancel)) } },
        )
    }
}

// =====================================================================
// Créer / modifier un produit
// =====================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductEditorRoute(
    productId: String?,
    onBack: () -> Unit,
    controller: ProductEditorController = viewModel(key = "editor-${productId ?: "new"}", factory = ProductEditorController.factory(productId)),
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val currentOnBack by rememberUpdatedState(onBack)
    LaunchedEffect(controller) { controller.saved.collect { currentOnBack() } }

    // Sélecteur de photos Android : aucune permission à demander.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(ProductEditorController.MAX_IMAGES)) { uris: List<Uri> ->
        if (uris.isNotEmpty()) controller.onImagesPicked(uris, context.contentResolver)
    }
    val err = state.errors

    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0), containerColor = MaterialTheme.colorScheme.background,
        topBar = { SimpleTopBar(stringResource(if (productId == null) R.string.vendor_add_product else R.string.vendor_edit_product), onBack) }) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // ----- Photos -----
                Text(stringResource(R.string.vendor_photos, state.images.size, ProductEditorController.MAX_IMAGES), style = MaterialTheme.typography.titleSmall,
                    color = if ("images" in err) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.images, key = { it }) { ref ->
                        Box(Modifier.size(96.dp)) {
                            RemoteImage(toDisplayUrl(ref), null, Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).background(Color(0xFFF4F5F9)), ContentScale.Fit)
                            Surface(onClick = { controller.onRemoveImage(ref) }, shape = CircleShape, color = Color.Black.copy(alpha = 0.6f),
                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp)) {
                                Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Close, stringResource(R.string.vendor_delete), tint = Color.White, modifier = Modifier.size(14.dp)) }
                            }
                        }
                    }
                    repeat(state.uploading) { i -> item(key = "up-$i") {
                        Box(Modifier.size(96.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp)) }
                    } }
                    if (state.images.size + state.uploading < ProductEditorController.MAX_IMAGES) item(key = "add") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(96.dp).clip(RoundedCornerShape(14.dp))
                                .border(BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)), RoundedCornerShape(14.dp))
                                .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(AppIcons.PhotoCamera, null, tint = MaterialTheme.colorScheme.primary)
                                Text(stringResource(R.string.vendor_add_photo), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                // ----- Champs -----
                OutlinedTextField(state.name, controller::onName, label = { Text(stringResource(R.string.vendor_field_name)) }, isError = "name" in err, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(state.price, controller::onPrice, label = { Text(stringResource(R.string.vendor_field_price)) }, isError = "price" in err, singleLine = true,
                        suffix = { Text("$") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(state.quantity, controller::onQuantity, label = { Text(stringResource(R.string.vendor_field_quantity)) }, isError = "quantity" in err, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(state.description, controller::onDescription, label = { Text(stringResource(R.string.vendor_field_description)) }, isError = "description" in err,
                    minLines = 4, supportingText = { Text(stringResource(R.string.vendor_field_description_hint)) }, modifier = Modifier.fillMaxWidth())

                Text(stringResource(R.string.vendor_field_category), style = MaterialTheme.typography.titleSmall,
                    color = if ("category" in err) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.categories.forEach { c -> FilterChip(selected = state.category?.id == c.id, onClick = { controller.onCategory(c) }, label = { Text(c.name) }) }
                }
                if (state.category != null) {
                    Text(stringResource(R.string.vendor_field_subcategory), style = MaterialTheme.typography.titleSmall,
                        color = if ("subCategory" in err) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.subCategories.forEach { s -> FilterChip(selected = state.subCategory == s.name, onClick = { controller.onSubCategory(s.name) }, label = { Text(s.name) }) }
                    }
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            Surface(shadowElevation = 10.dp, color = MaterialTheme.colorScheme.surface) {
                Button(onClick = controller::onSave, enabled = state.canSave, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(16.dp).height(54.dp)) {
                    if (state.isSaving) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else Text(stringResource(if (productId == null) R.string.vendor_publish else R.string.profile_save))
                }
            }
        }
    }
}

/** Les références serveur (/uploads/x.webp) deviennent des URL complètes pour l'affichage. */
private fun toDisplayUrl(ref: String) =
    if (ref.startsWith("/")) com.example.store_app.BuildConfig.BASE_URL.trimEnd('/') + ref else ref

// =====================================================================
// Commandes reçues
// =====================================================================
@Composable
fun VendorOrdersRoute(
    onBack: () -> Unit,
    onOpenChat: (com.example.store_app.models.Conversation) -> Unit,
    controller: VendorOrdersController = viewModel(factory = VendorOrdersController.Factory),
) {
    val orders by controller.orders.collectAsStateWithLifecycle()
    val updating by controller.updating.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var filter by rememberSaveable { mutableStateOf<Fulfillment?>(null) }
    LaunchedEffect(controller) { controller.messages.collect { snackbar.showSnackbar(it) } }
    val currentOpen by rememberUpdatedState(onOpenChat)
    LaunchedEffect(controller) { controller.openChat.collect { currentOpen(it) } }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, contentWindowInsets = WindowInsets(0, 0, 0, 0), containerColor = MaterialTheme.colorScheme.background,
        topBar = { SimpleTopBar(stringResource(R.string.vendor_orders), onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text(stringResource(R.string.filter_all)) }) }
                items(Fulfillment.entries) { f -> FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(stringResource(f.label())) }) }
            }
            Box(Modifier.weight(1f)) {
                when (val s = orders) {
                    LoadState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    is LoadState.Error -> InlineError(s.message, controller::load, Modifier.padding(16.dp))
                    LoadState.Empty -> BigEmptyState(Icons.Filled.ShoppingCart, stringResource(R.string.vendor_no_orders_title), stringResource(R.string.vendor_no_orders_message), Modifier.align(Alignment.Center))
                    is LoadState.Ready -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(s.data.filter { filter == null || it.fulfillment == filter }, key = { it.id }) { o ->
                            VendorOrderCard(o, o.id in updating, { controller.onAdvance(o) }, { controller.onContactBuyer(o) }, Modifier.animateItem())
                        }
                    }
                }
            }
        }
    }
}

private fun Fulfillment.label() = when (this) {
    Fulfillment.PROCESSING -> R.string.fulfillment_processing
    Fulfillment.SHIPPED -> R.string.fulfillment_shipped
    Fulfillment.DELIVERED -> R.string.fulfillment_delivered
}

private fun Fulfillment.color() = when (this) {
    Fulfillment.PROCESSING -> Color(0xFFF39C12)
    Fulfillment.SHIPPED -> Color(0xFF0984E3)
    Fulfillment.DELIVERED -> Color(0xFF00A884)
}

@Composable
private fun VendorOrderCard(o: VendorOrder, busy: Boolean, onAdvance: () -> Unit, onContact: () -> Unit, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp, modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("#${o.receiptNumber}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(Formatters.dateTime(o.createdAt), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val c = o.fulfillment.color()
                Text(stringResource(o.fulfillment.label()), color = c, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(CircleShape).background(c.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 4.dp))
            }
            // Progression : 3 étapes.
            val progress by animateFloatAsState((o.fulfillment.ordinal + 1) / 3f, label = "progress")
            Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                Box(Modifier.fillMaxWidth(progress).height(6.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFF6A5AF9), o.fulfillment.color()))))
            }
            o.items.forEach { i ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    RemoteImage(i.imageUrl, null, Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFF4F5F9)), ContentScale.Fit)
                    Spacer(Modifier.width(10.dp))
                    Text("${i.quantity} × ${i.name}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(Formatters.price(i.lineTotal), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Icon(Icons.Filled.LocationOn, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Text(" ${o.shippingAddress.fullName} · ${o.shippingAddress.city}", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(Formatters.price(o.subtotal), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onContact, modifier = Modifier.weight(1f)) {
                    Icon(AppIcons.Chat, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.vendor_contact_buyer), maxLines = 1)
                }
                o.fulfillment.next?.let { next ->
                    Button(onClick = onAdvance, enabled = !busy, modifier = Modifier.weight(1f)) {
                        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        else Text(stringResource(if (next == Fulfillment.SHIPPED) R.string.vendor_mark_shipped else R.string.vendor_mark_delivered), maxLines = 1)
                    }
                }
            }
        }
    }
}

