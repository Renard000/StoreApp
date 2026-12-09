package com.example.store_app.views.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Barre de navigation du bas.
 * Vue sans état : elle reçoit l'onglet sélectionné et remonte le clic, sans connaître le NavController.
 * NavigationBar gère toute seule l'espace de la barre système (gestes / boutons Android).
 */
@Composable
fun AppBottomBar(
    selectedTab: TopLevelDestination,
    onNavigate: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
    cartCount: Int = 0,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier) {
        HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))
        NavigationBar(containerColor = colors.surface, tonalElevation = 0.dp) {
            TopLevelDestination.entries.forEach { destination ->
                val selected = destination == selectedTab
                NavigationBarItem(
                    selected = selected,
                    onClick = { onNavigate(destination) },
                    icon = {
                        val badge = if (destination == TopLevelDestination.CART) cartCount else 0
                        BadgedBox(
                            badge = {
                                // Pastille du panier : nombre d'articles, « 99+ » au-delà.
                                if (badge > 0) Badge { Text(if (badge > 99) "99+" else badge.toString()) }
                            },
                        ) {
                            Icon(
                                imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                contentDescription = null, // le libellé en dessous suffit au lecteur d'écran
                            )
                        }
                    },
                    label = {
                        Text(
                            text = stringResource(destination.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.primary,
                        selectedTextColor = colors.primary,
                        indicatorColor = colors.primaryContainer,
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}
