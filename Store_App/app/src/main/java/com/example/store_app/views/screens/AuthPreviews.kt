package com.example.store_app.views.screens

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview

/**
 * Annotation « multi-aperçu » : une seule annotation affiche l'écran
 * sur téléphone clair, téléphone sombre et tablette.
 */
@Preview(name = "Téléphone clair", showBackground = true, device = "id:pixel_8")
@Preview(
    name = "Téléphone sombre", showBackground = true, device = "id:pixel_8",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Preview(name = "Tablette", showBackground = true, device = "id:pixel_tablet")
annotation class AuthPreviews
