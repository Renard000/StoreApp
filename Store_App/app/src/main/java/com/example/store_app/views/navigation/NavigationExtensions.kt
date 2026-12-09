package com.example.store_app.views.navigation

import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination

/**
 * Navigation entre onglets, comportement standard des applications Android :
 * - popUpTo(accueil) : la pile ne grossit pas quand on passe d'un onglet à l'autre ;
 * - saveState / restoreState : chaque onglet retrouve son état (défilement, données) ;
 * - launchSingleTop : toucher l'onglet déjà ouvert ne crée pas une deuxième copie de l'écran.
 */
fun NavController.navigateToTab(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * Clic sur un onglet :
 * - onglet différent → on y va (avec son état sauvegardé) ;
 * - onglet déjà sélectionné → retour à son premier écran (ex. Produit → Boutiques).
 */
fun NavController.onTabSelected(destination: TopLevelDestination, selected: TopLevelDestination) {
    if (destination == selected) {
        popBackStack(destination.rootRoute, inclusive = false)
    } else {
        navigateToTab(destination)
    }
}

/** L'onglet auquel appartient cet écran, ou null pour un écran partagé (produit, boutique…). */
fun NavDestination?.tab(): TopLevelDestination? =
    TopLevelDestination.entries.firstOrNull { d -> this?.hierarchy?.any { it.hasRoute(d.route::class) } == true }
