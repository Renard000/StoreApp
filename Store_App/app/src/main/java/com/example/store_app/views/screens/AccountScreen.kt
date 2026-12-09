package com.example.store_app.views.screens

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.store_app.R
import com.example.store_app.controllers.AccountController
import com.example.store_app.controllers.LoadState
import com.example.store_app.controllers.LocalFavorites
import com.example.store_app.models.Repositories
import com.example.store_app.models.ThemeMode
import com.example.store_app.models.UserProfile
import com.example.store_app.views.components.AppIcons
import com.example.store_app.views.components.FavoriteRed
import com.example.store_app.views.components.Formatters
import com.example.store_app.views.components.InitialsAvatar
import com.example.store_app.views.components.InlineError
import kotlinx.coroutines.flow.map

@Composable
fun AccountRoute(
    onOrders: () -> Unit,
    onEditProfile: () -> Unit,
    onFavorites: () -> Unit,
    onCart: () -> Unit,
    onSignOut: () -> Unit,
    onMessages: () -> Unit = {},
    onVendorSpace: () -> Unit = {},
    onOpenStore: () -> Unit = {},
    onNotifications: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    controller: AccountController = viewModel(factory = AccountController.Factory),
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val theme by controller.themeMode.collectAsStateWithLifecycle()
    val favorites = LocalFavorites.current
    val favCount by favorites.ids.collectAsStateWithLifecycle()
    val cartCount by remember { Repositories.cart.items.map { it.sumOf { i -> i.quantity } } }.collectAsStateWithLifecycle(0)
    val unreadController: com.example.store_app.controllers.marketplace.UnreadController =
        viewModel(factory = com.example.store_app.controllers.marketplace.UnreadController.Factory)
    val unread by unreadController.count.collectAsStateWithLifecycle()
    LifecycleResumeEffect(unreadController) { unreadController.start(); onPauseOrDispose { unreadController.stop() } }
    val badgeController: com.example.store_app.controllers.marketplace.NotificationBadgeController =
        viewModel(factory = com.example.store_app.controllers.marketplace.NotificationBadgeController.Factory)
    val notifCount by badgeController.count.collectAsStateWithLifecycle()
    LifecycleResumeEffect(badgeController) { badgeController.start(); onPauseOrDispose { badgeController.stop() } }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }

    // Retour de « Modifier le profil » ou d'un achat : chiffres rafraîchis.
    LifecycleResumeEffect(Unit) {
        controller.load()
        onPauseOrDispose { }
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            ProfileHeader(state.profile, onRetry = controller::onRetry)

            // Statistiques animées (le chiffre « monte » quand il change).
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 16.dp).offset(y = (-28).dp),
            ) {
                StatCard(Icons.AutoMirrored.Filled.List, stringResource(R.string.account_stat_orders), state.orderCount ?: 0,
                    MaterialTheme.colorScheme.primary, onOrders, Modifier.weight(1f))
                StatCard(Icons.Filled.Favorite, stringResource(R.string.nav_favorites), favCount.size,
                    FavoriteRed, onFavorites, Modifier.weight(1f))
                StatCard(Icons.Filled.ShoppingCart, stringResource(R.string.nav_cart), cartCount,
                    Color(0xFF00A884), onCart, Modifier.weight(1f))
            }

            state.totalSpent?.takeIf { it > 0 }?.let { spent ->
                Text(
                    stringResource(R.string.account_total_spent, Formatters.price(spent)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp).offset(y = (-16).dp),
                )
            }

            // ----- Marketplace : vendre et discuter -----
            val isVendor = (state.profile as? LoadState.Ready)?.data?.isVendor == true
            MenuGroup {
                if (isVendor) {
                    MenuItem(AppIcons.Storefront, stringResource(R.string.vendor_space), onVendorSpace, tint = Color(0xFF00A884))
                } else {
                    MenuItem(AppIcons.Storefront, stringResource(R.string.vendor_become), onOpenStore, tint = Color(0xFF00A884))
                }
                MenuItem(AppIcons.Chat, stringResource(R.string.chat_title), onMessages, badge = unread)
                MenuItem(Icons.Filled.Notifications, stringResource(R.string.notifications_title), onNotifications, badge = notifCount)
            }

            MenuGroup {
                MenuItem(Icons.AutoMirrored.Filled.List, stringResource(R.string.account_my_orders), onOrders)
                MenuItem(Icons.Filled.Edit, stringResource(R.string.account_edit_profile), onEditProfile)
                MenuItem(Icons.Filled.Favorite, stringResource(R.string.account_my_favorites), onFavorites)
            }

            MenuGroup {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                    MenuIcon(Icons.Filled.Settings)
                    Spacer(Modifier.width(14.dp))
                    Text(stringResource(R.string.account_appearance), style = MaterialTheme.typography.bodyLarge)
                }
                ThemeSelector(theme, controller::onThemeChange, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                MenuItem(Icons.Filled.Info, stringResource(R.string.account_about), { showAbout = true })
            }

            MenuGroup {
                MenuItem(
                    Icons.AutoMirrored.Filled.ExitToApp,
                    stringResource(R.string.action_sign_out),
                    { confirmSignOut = true },
                    tint = MaterialTheme.colorScheme.error,
                    showArrow = false,
                )
                MenuItem(Icons.Filled.Delete, stringResource(R.string.delete_title), onDeleteAccount, tint = MaterialTheme.colorScheme.error, showArrow = false)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            icon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, null) },
            title = { Text(stringResource(R.string.sign_out_title)) },
            text = { Text(stringResource(R.string.sign_out_message)) },
            confirmButton = {
                TextButton(onClick = { confirmSignOut = false; onSignOut() }) {
                    Text(stringResource(R.string.action_sign_out), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text(stringResource(R.string.dialog_cancel)) } },
        )
    }
    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            icon = { Icon(Icons.Filled.Info, null) },
            title = { Text(stringResource(R.string.app_name)) },
            text = { Text(stringResource(R.string.about_message)) },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text(stringResource(R.string.dialog_ok)) } },
        )
    }
}

@Composable
private fun ProfileHeader(profile: LoadState<UserProfile>, onRetry: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val brush = remember(primary) { Brush.linearGradient(listOf(primary, Color(0xFF8E7CFF))) }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(brush)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 48.dp),
    ) {
        when (profile) {
            is LoadState.Ready -> Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(CircleShape).background(Color.White).padding(3.dp)) {
                    InitialsAvatar(profile.data.initials, profile.data.id, size = 68.dp)
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(profile.data.fullName, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(profile.data.email, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)
                    val place = listOf(profile.data.city, profile.data.state).filter(String::isNotBlank).joinToString(", ")
                    if (place.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Filled.LocationOn, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(14.dp))
                        Text(place, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                    }
                    if (profile.data.isVendor) {
                        Text(
                            stringResource(R.string.account_vendor_badge),
                            color = primary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp).clip(CircleShape).background(Color.White).padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            is LoadState.Error -> InlineError(profile.message, onRetry)
            else -> Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(74.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)))
                Spacer(Modifier.width(16.dp))
                Column {
                    Box(Modifier.width(140.dp).height(18.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)))
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.width(180.dp).height(12.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)))
                }
            }
        }
    }
}

@Composable
private fun StatCard(icon: ImageVector, label: String, value: Int, tint: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val animated by animateIntAsState(value, tween(600), label = "stat")
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = modifier,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 14.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
            Text(animated.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun MenuGroup(content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) { Column { content() } }
}

@Composable
private fun MenuIcon(icon: ImageVector, tint: Color = MaterialTheme.colorScheme.primary) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.12f)),
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp)) }
}

@Composable
private fun MenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.primary,
    showArrow: Boolean = true,
    badge: Int = 0,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        MenuIcon(icon, tint)
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = if (showArrow) Color.Unspecified else tint, modifier = Modifier.weight(1f))
        if (badge > 0) Text(
            if (badge > 99) "99+" else badge.toString(),
            color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(end = 6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error).padding(horizontal = 8.dp, vertical = 2.dp),
        )
        if (showArrow) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ThemeSelector(current: ThemeMode, onChange: (ThemeMode) -> Unit, modifier: Modifier = Modifier) {
    val labels = mapOf(
        ThemeMode.SYSTEM to R.string.theme_system,
        ThemeMode.LIGHT to R.string.theme_light,
        ThemeMode.DARK to R.string.theme_dark,
    )
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        ThemeMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = current == mode,
                onClick = { onChange(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
            ) { Text(stringResource(labels.getValue(mode))) }
        }
    }
}
