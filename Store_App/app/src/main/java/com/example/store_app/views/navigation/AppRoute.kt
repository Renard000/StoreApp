package com.example.store_app.views.navigation

import kotlinx.serialization.Serializable

/**
 * Routes de l'app, vérifiées par le compilateur (« type-safe »).
 * - Les graphes (…Graph) regroupent les écrans d'un onglet.
 * - Les écrans « partagés » (produit, boutique, catégorie, recherche) sont à la racine :
 *   on peut les ouvrir depuis n'importe quel onglet, et l'onglet d'origine reste sélectionné.
 */
@Serializable
sealed interface AppRoute {
    // ----- Onglet Accueil -----
    @Serializable data object HomeGraph : AppRoute
    @Serializable data object Home : AppRoute
    @Serializable data object Categories : AppRoute

    // ----- Onglet Favoris -----
    @Serializable data object FavoritesGraph : AppRoute
    @Serializable data object Favorites : AppRoute

    // ----- Onglet Boutiques -----
    @Serializable data object StoresGraph : AppRoute
    @Serializable data object Stores : AppRoute

    // ----- Onglet Panier : panier → paiement → reçu -----
    @Serializable data object CartGraph : AppRoute
    @Serializable data object Cart : AppRoute
    @Serializable data object Checkout : AppRoute
    @Serializable data class Receipt(val orderId: String) : AppRoute

    // ----- Onglet Compte -----
    @Serializable data object AccountGraph : AppRoute
    @Serializable data object Account : AppRoute
    @Serializable data object Orders : AppRoute
    @Serializable data class OrderDetail(val orderId: String) : AppRoute
    @Serializable data object EditProfile : AppRoute

    // ----- Vendeur (dans l'onglet Compte) -----
    @Serializable data object OpenStore : AppRoute
    @Serializable data object VendorDashboard : AppRoute
    @Serializable data class VendorProducts(val vendorId: String) : AppRoute
    /** productId null = nouveau produit. */
    @Serializable data class ProductEditor(val productId: String? = null) : AppRoute
    @Serializable data object VendorOrders : AppRoute
    @Serializable data object Earnings : AppRoute
    @Serializable data object VendorRefunds : AppRoute
    @Serializable data object VendorApplication : AppRoute
    @Serializable data object Notifications : AppRoute
    @Serializable data object DeleteAccount : AppRoute
    @Serializable data class OrderRefund(val orderId: String) : AppRoute

    // ----- Écrans partagés (racine) -----
    @Serializable data object Search : AppRoute
    @Serializable data class Category(val id: String, val name: String) : AppRoute
    @Serializable data class Product(val id: String, val name: String) : AppRoute
    @Serializable data class Store(val id: String, val name: String) : AppRoute
    @Serializable data object Conversations : AppRoute
    @Serializable data class Chat(val conversationId: String, val title: String, val otherId: String, val subtitle: String = "") : AppRoute
}
