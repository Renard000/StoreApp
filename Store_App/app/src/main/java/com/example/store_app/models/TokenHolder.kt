package com.example.store_app.models

/**
 * Jeton JWT gardé en mémoire pour l'intercepteur HTTP.
 * L'intercepteur s'exécute pour chaque requête : il doit lire le jeton instantanément,
 * sans accès disque (DataStore reste la copie durable).
 */
object TokenHolder {
    @Volatile
    var token: String? = null
}
