package com.example.store_app.models.remote

import com.example.store_app.BuildConfig

/**
 * Le serveur stocke les images téléversées sous forme de CHEMIN relatif (/uploads/<id>.webp),
 * et les images Internet sous forme d'URL complète (https://…).
 * On ajoute l'adresse du serveur aux chemins relatifs : 10.0.2.2 sur l'émulateur,
 * l'IP de ton PC sur un vrai téléphone (BuildConfig.BASE_URL).
 */
internal fun resolveMediaUrl(ref: String): String {
    val value = ref.trim()
    return if (value.startsWith("/")) BuildConfig.BASE_URL.trimEnd('/') + value else value
}
