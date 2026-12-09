package com.example.store_app.controllers

import androidx.compose.runtime.Immutable
import com.example.store_app.models.Banner

/** Les 4 états possibles de la section bannières. */
sealed interface BannersState {
    data object Loading : BannersState
    data object Empty : BannersState

    @Immutable
    data class Ready(val items: List<Banner>) : BannersState

    data class Error(val message: String) : BannersState
}
