package com.example.store_app.views.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.store_app.R
import com.example.store_app.views.components.AppIcons

/**
 * Les 5 onglets de la barre du bas : liste fixe et connue = Enum class.
 * Ajouter un onglet = ajouter une ligne ici ; la barre se met à jour toute seule (Ouvert/Fermé).
 */
enum class TopLevelDestination(
    /** Route de l'onglet (un graphe pour l'Accueil, qui contient plusieurs écrans). */
    val route: AppRoute,
    /** Premier écran de l'onglet : on y revient en touchant l'onglet déjà ouvert. */
    val rootRoute: AppRoute,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(AppRoute.HomeGraph, AppRoute.Home, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    FAVORITES(AppRoute.FavoritesGraph, AppRoute.Favorites, R.string.nav_favorites, Icons.Filled.Favorite, Icons.Filled.FavoriteBorder),
    STORES(AppRoute.StoresGraph, AppRoute.Stores, R.string.nav_stores, AppIcons.Storefront, AppIcons.Storefront),
    CART(AppRoute.CartGraph, AppRoute.Cart, R.string.nav_cart, Icons.Filled.ShoppingCart, Icons.Outlined.ShoppingCart),
    ACCOUNT(AppRoute.AccountGraph, AppRoute.Account, R.string.nav_account, Icons.Filled.Person, Icons.Outlined.Person),
}
