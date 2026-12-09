package com.example.store_app.push

/** L'app est-elle à l'écran ? Si oui, pas de notification système : la bannière dans l'app suffit (pas de doublon). */
object AppVisibility {
    @Volatile var foreground: Boolean = false
}
