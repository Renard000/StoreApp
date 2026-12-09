package com.example.store_app.views.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.store_app.controllers.FavoritesController
import com.example.store_app.controllers.LocalFavorites
import com.example.store_app.models.Repositories
import kotlinx.coroutines.flow.map

/**
 * Structure de l'app une fois connecté : le contenu de l'onglet + la barre du bas.
 * Fournit aussi les favoris à tout l'arbre (LocalFavorites) : un seul contrôleur, partagé.
 */
@Composable
fun MainScaffold(onSignOut: () -> Unit) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val favorites: FavoritesController = viewModel(factory = FavoritesController.Factory)

    // Onglet sélectionné : il suit l'écran affiché, SAUF pour les écrans partagés (produit, boutique…)
    // qui gardent l'onglet d'où on vient. Ouvrir un produit depuis les Favoris laisse « Favoris » allumé.
    var selectedTab by rememberSaveable { mutableStateOf(TopLevelDestination.HOME) }
    LaunchedEffect(backStackEntry?.destination) {
        backStackEntry?.destination.tab()?.let { selectedTab = it }
    }

    // rememberUpdatedState : la lambda reste la même (pas de recomposition de la barre) mais lit l'onglet à jour.
    val currentTab by rememberUpdatedState(selectedTab)
    val onNavigate = remember(navController) {
        { destination: TopLevelDestination -> navController.onTabSelected(destination, currentTab) }
    }

    // Notification push touchée → écran des notifications.
    val openFromPush by com.example.store_app.push.PushRouter.openNotifications.collectAsStateWithLifecycle()
    LaunchedEffect(openFromPush) {
        if (openFromPush) {
            navController.navigate(AppRoute.Notifications) { launchSingleTop = true }
            com.example.store_app.push.PushRouter.consumed()
        }
    }

    // Observateur du panier : la pastille se met à jour dès qu'un article est ajouté, où que ce soit.
    val cartCount by remember { Repositories.cart.items.map { items -> items.sumOf { it.quantity } } }
        .collectAsStateWithLifecycle(initialValue = 0)

    CompositionLocalProvider(LocalFavorites provides favorites) { androidx.compose.foundation.layout.Box {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = { AppBottomBar(selectedTab, onNavigate, cartCount = cartCount) },
        ) { innerPadding ->
            AppNavHost(navController, onSignOut, Modifier.padding(innerPadding))
        }
        // Bannière temps réel (au-dessus de tout) + son.
        com.example.store_app.views.components.InAppNotificationBanner(
            onOpen = { navController.navigate(AppRoute.Notifications) { launchSingleTop = true } },
        )
    } }
}
