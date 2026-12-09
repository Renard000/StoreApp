package com.example.store_app.views.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.toRoute
import com.example.store_app.models.Category
import com.example.store_app.models.Product
import com.example.store_app.models.Store
import com.example.store_app.views.screens.AccountRoute
import com.example.store_app.views.screens.CartRoute
import com.example.store_app.views.screens.CategoriesRoute
import com.example.store_app.views.screens.CategoryRoute
import com.example.store_app.views.screens.CheckoutRoute
import com.example.store_app.views.screens.EditProfileRoute
import com.example.store_app.views.screens.FavoritesRoute
import com.example.store_app.views.screens.HomeRoute
import com.example.store_app.views.screens.OrdersRoute
import com.example.store_app.views.screens.ProductDetailRoute
import com.example.store_app.views.screens.ReceiptRoute
import com.example.store_app.views.screens.SearchRoute
import com.example.store_app.views.screens.StoreRoute
import com.example.store_app.views.screens.StoresRoute
import com.example.store_app.views.screens.marketplace.ChatRoute
import com.example.store_app.views.screens.marketplace.ConversationsRoute
import com.example.store_app.views.screens.marketplace.EarningsRoute
import com.example.store_app.views.screens.marketplace.NotificationsRoute
import com.example.store_app.views.screens.marketplace.OrderRefundRoute
import com.example.store_app.views.screens.marketplace.VendorApplicationRoute
import com.example.store_app.views.screens.marketplace.VendorRefundsRoute
import com.example.store_app.views.screens.marketplace.OpenStoreRoute
import com.example.store_app.views.screens.marketplace.ProductEditorRoute
import com.example.store_app.views.screens.marketplace.VendorDashboardRoute
import com.example.store_app.views.screens.marketplace.VendorOrdersRoute
import com.example.store_app.views.screens.marketplace.VendorProductsRoute

private const val TAB_FADE_MS = 180
private const val PUSH_MS = 260

/** Écran « poussé » : glisse depuis la droite, repart vers la droite au retour. */
private val pushEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition =
    { slideIntoContainer(SlideDirection.Start, tween(PUSH_MS)) + fadeIn(tween(PUSH_MS)) }
private val pushPopExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition =
    { slideOutOfContainer(SlideDirection.End, tween(PUSH_MS)) + fadeOut(tween(PUSH_MS)) }

/** Raccourci : un écran de détail avec l'animation « push ». */
private inline fun <reified T : Any> NavGraphBuilder.pushed(
    noinline content: @Composable (NavBackStackEntry) -> Unit,
) = composable<T>(enterTransition = pushEnter, popExitTransition = pushPopExit) { content(it) }

/**
 * Le graphe de navigation : quelle route affiche quel écran.
 * Chaque écran garde son propre ViewModel, lié à sa place dans la pile :
 * il survit aux changements d'onglet et est libéré quand l'écran quitte la pile.
 */
@Composable
fun AppNavHost(
    navController: NavHostController,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Actions de navigation partagées par plusieurs onglets (créées une seule fois).
    val nav = remember(navController) { Navigator(navController) }

    NavHost(
        navController = navController,
        startDestination = AppRoute.HomeGraph,
        modifier = modifier,
        enterTransition = { fadeIn(tween(TAB_FADE_MS)) },
        exitTransition = { fadeOut(tween(TAB_FADE_MS)) },
        popEnterTransition = { fadeIn(tween(TAB_FADE_MS)) },
        popExitTransition = { fadeOut(tween(TAB_FADE_MS)) },
    ) {
        // ---------- Accueil ----------
        navigation<AppRoute.HomeGraph>(startDestination = AppRoute.Home) {
            composable<AppRoute.Home> {
                HomeRoute(
                    onCategoryClick = nav::openCategory,
                    onSeeAllCategories = { navController.navigate(AppRoute.Categories) { launchSingleTop = true } },
                    onProductClick = nav::openProduct,
                    onSearchClick = { navController.navigate(AppRoute.Search) { launchSingleTop = true } },
                    onMessagesClick = nav::openConversations,
                    onNotificationsClick = { navController.navigate(AppRoute.Notifications) { launchSingleTop = true } },
                )
            }
            pushed<AppRoute.Categories> {
                CategoriesRoute(onCategoryClick = nav::openCategory, onBack = nav::back)
            }
        }

        // ---------- Favoris ----------
        navigation<AppRoute.FavoritesGraph>(startDestination = AppRoute.Favorites) {
            composable<AppRoute.Favorites> {
                FavoritesRoute(onProductClick = nav::openProduct, onBrowse = { nav.tab(TopLevelDestination.HOME) })
            }
        }

        // ---------- Boutiques ----------
        navigation<AppRoute.StoresGraph>(startDestination = AppRoute.Stores) {
            composable<AppRoute.Stores> { StoresRoute(onStoreClick = nav::openStore) }
        }

        // ---------- Panier : panier → paiement → reçu ----------
        navigation<AppRoute.CartGraph>(startDestination = AppRoute.Cart) {
            composable<AppRoute.Cart> {
                CartRoute(
                    onCheckout = { navController.navigate(AppRoute.Checkout) { launchSingleTop = true } },
                    onBrowse = { nav.tab(TopLevelDestination.HOME) },
                )
            }
            pushed<AppRoute.Checkout> {
                CheckoutRoute(
                    onBack = nav::back,
                    onPaid = { orderId ->
                        // Le reçu REMPLACE l'écran de paiement : le bouton retour ne ramène pas à la caisse.
                        navController.navigate(AppRoute.Receipt(orderId)) { popUpTo<AppRoute.Cart> { inclusive = false } }
                    },
                )
            }
            composable<AppRoute.Receipt> { entry ->
                ReceiptRoute(
                    orderId = entry.toRoute<AppRoute.Receipt>().orderId,
                    onDone = {
                        navController.popBackStack<AppRoute.Cart>(inclusive = false)
                        nav.tab(TopLevelDestination.HOME)
                    },
                )
            }
        }

        // ---------- Compte ----------
        navigation<AppRoute.AccountGraph>(startDestination = AppRoute.Account) {
            composable<AppRoute.Account> {
                AccountRoute(
                    onOrders = { navController.navigate(AppRoute.Orders) { launchSingleTop = true } },
                    onEditProfile = { navController.navigate(AppRoute.EditProfile) { launchSingleTop = true } },
                    onFavorites = { nav.tab(TopLevelDestination.FAVORITES) },
                    onCart = { nav.tab(TopLevelDestination.CART) },
                    onSignOut = onSignOut,
                    onMessages = nav::openConversations,
                    onVendorSpace = { navController.navigate(AppRoute.VendorDashboard) { launchSingleTop = true } },
                    onOpenStore = { navController.navigate(AppRoute.VendorApplication) { launchSingleTop = true } },
                    onNotifications = { navController.navigate(AppRoute.Notifications) { launchSingleTop = true } },
                    onDeleteAccount = { navController.navigate(AppRoute.DeleteAccount) { launchSingleTop = true } },
                )
            }
            pushed<AppRoute.Orders> {
                OrdersRoute(
                    onBack = nav::back,
                    onOrderClick = { order -> navController.navigate(AppRoute.OrderDetail(order.id)) { launchSingleTop = true } },
                    onBrowse = { nav.tab(TopLevelDestination.HOME) },
                    onRefund = { order -> navController.navigate(AppRoute.OrderRefund(order.id)) { launchSingleTop = true } },
                )
            }
            pushed<AppRoute.OrderRefund> { entry -> OrderRefundRoute(orderId = entry.toRoute<AppRoute.OrderRefund>().orderId, onBack = nav::back) }
            pushed<AppRoute.VendorApplication> {
                VendorApplicationRoute(
                    onBack = nav::back,
                    onOpenVendorSpace = { navController.navigate(AppRoute.VendorDashboard) { popUpTo<AppRoute.VendorApplication> { inclusive = true } } },
                )
            }
            pushed<AppRoute.DeleteAccount> { com.example.store_app.views.screens.DeleteAccountRoute(onBack = nav::back) }
            pushed<AppRoute.Notifications> {
                NotificationsRoute(onBack = nav::back, onOpen = { n ->
                    when {
                        n.type == "welcome" -> navController.navigate(AppRoute.VendorDashboard) { launchSingleTop = true }
                        n.applicationId != null -> navController.navigate(AppRoute.VendorApplication) { launchSingleTop = true }
                        n.refundId != null && n.orderId != null -> navController.navigate(AppRoute.OrderRefund(n.orderId)) { launchSingleTop = true }
                        n.refundId != null -> navController.navigate(AppRoute.VendorRefunds) { launchSingleTop = true }
                        n.productIds.isNotEmpty() -> navController.navigate(AppRoute.Product(n.productIds.first(), "")) { launchSingleTop = true }
                        n.orderId != null -> navController.navigate(AppRoute.OrderDetail(n.orderId)) { launchSingleTop = true }
                    }
                })
            }
            // Le détail d'une commande réutilise l'écran du reçu (même données, même mise en page).
            pushed<AppRoute.OrderDetail> { entry ->
                ReceiptRoute(orderId = entry.toRoute<AppRoute.OrderDetail>().orderId, onDone = nav::back)
            }
            pushed<AppRoute.EditProfile> { EditProfileRoute(onBack = nav::back) }

            // ----- Espace vendeur -----
            pushed<AppRoute.OpenStore> {
                OpenStoreRoute(
                    onBack = nav::back,
                    // La boutique est ouverte : on remplace le formulaire par le tableau de bord.
                    onOpened = {
                        navController.navigate(AppRoute.VendorDashboard) { popUpTo<AppRoute.OpenStore> { inclusive = true } }
                    },
                )
            }
            pushed<AppRoute.VendorDashboard> {
                VendorDashboardRoute(
                    onBack = nav::back,
                    onProducts = { id -> navController.navigate(AppRoute.VendorProducts(id)) { launchSingleTop = true } },
                    onAddProduct = { navController.navigate(AppRoute.ProductEditor()) { launchSingleTop = true } },
                    onOrders = { navController.navigate(AppRoute.VendorOrders) { launchSingleTop = true } },
                    onMessages = nav::openConversations,
                    onViewStore = { id, name -> navController.navigate(AppRoute.Store(id, name)) { launchSingleTop = true } },
                    onEarnings = { navController.navigate(AppRoute.Earnings) { launchSingleTop = true } },
                    onRefunds = { navController.navigate(AppRoute.VendorRefunds) { launchSingleTop = true } },
                )
            }
            pushed<AppRoute.VendorProducts> { entry ->
                VendorProductsRoute(
                    vendorId = entry.toRoute<AppRoute.VendorProducts>().vendorId,
                    onBack = nav::back,
                    onAdd = { navController.navigate(AppRoute.ProductEditor()) { launchSingleTop = true } },
                    onEdit = { p -> navController.navigate(AppRoute.ProductEditor(p.id)) { launchSingleTop = true } },
                )
            }
            pushed<AppRoute.ProductEditor> { entry ->
                ProductEditorRoute(productId = entry.toRoute<AppRoute.ProductEditor>().productId, onBack = nav::back)
            }
            pushed<AppRoute.Earnings> { EarningsRoute(onBack = nav::back) }
            pushed<AppRoute.VendorRefunds> { VendorRefundsRoute(onBack = nav::back) }
            pushed<AppRoute.VendorOrders> {
                VendorOrdersRoute(onBack = nav::back, onOpenChat = nav::openChat)
            }
        }

        // ---------- Écrans partagés : ouverts depuis n'importe quel onglet ----------
        pushed<AppRoute.Search> {
            SearchRoute(onBack = nav::back, onProductClick = nav::openProduct, onCategoryClick = nav::openCategory)
        }
        pushed<AppRoute.Category> { entry ->
            val route = entry.toRoute<AppRoute.Category>()
            CategoryRoute(categoryId = route.id, categoryName = route.name, onBack = nav::back, onProductClick = nav::openProduct)
        }
        pushed<AppRoute.Product> { entry ->
            val route = entry.toRoute<AppRoute.Product>()
            ProductDetailRoute(
                productId = route.id,
                productName = route.name,
                onBack = nav::back,
                onOpenCart = { nav.tab(TopLevelDestination.CART) },
                onOpenStore = { id, name -> navController.navigate(AppRoute.Store(id, name)) { launchSingleTop = true } },
                onOpenChat = nav::openChat,
            )
        }
        pushed<AppRoute.Store> { entry ->
            val route = entry.toRoute<AppRoute.Store>()
            StoreRoute(storeId = route.id, storeName = route.name, onBack = nav::back, onProductClick = nav::openProduct, onOpenChat = nav::openChat)
        }
        pushed<AppRoute.Conversations> {
            ConversationsRoute(onBack = nav::back, onOpen = nav::openChat)
        }
        pushed<AppRoute.Chat> { entry ->
            val route = entry.toRoute<AppRoute.Chat>()
            ChatRoute(conversationId = route.conversationId, title = route.title, otherId = route.otherId, subtitle = route.subtitle, onBack = nav::back)
        }
    }
}

/**
 * Façade de navigation (patron Façade) : les écrans reçoivent des fonctions simples,
 * sans connaître le NavController ni les routes. launchSingleTop : un double toucher n'ouvre qu'un écran.
 */
private class Navigator(private val navController: NavHostController) {
    fun back() { navController.navigateUp() }
    fun tab(destination: TopLevelDestination) = navController.navigateToTab(destination)
    fun openProduct(product: Product) =
        navController.navigate(AppRoute.Product(product.id, product.name)) { launchSingleTop = true }
    fun openCategory(category: Category) =
        navController.navigate(AppRoute.Category(category.id, category.name)) { launchSingleTop = true }
    fun openConversations() { navController.navigate(AppRoute.Conversations) { launchSingleTop = true } }
    fun openChat(c: com.example.store_app.models.Conversation) {
        navController.navigate(AppRoute.Chat(c.id, c.otherName, c.otherId, c.productName)) { launchSingleTop = true }
    }
    fun openStore(store: Store) =
        navController.navigate(AppRoute.Store(store.id, store.name)) { launchSingleTop = true }
}
