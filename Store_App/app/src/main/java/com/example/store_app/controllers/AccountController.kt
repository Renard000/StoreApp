package com.example.store_app.controllers

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.AccountRepository
import com.example.store_app.models.ApiResult
import com.example.store_app.models.Repositories
import com.example.store_app.models.SettingsRepository
import com.example.store_app.models.ThemeMode
import com.example.store_app.models.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class AccountUiState(
    val profile: LoadState<UserProfile> = LoadState.Loading,
    val orderCount: Int? = null,
    val totalSpent: Double? = null,
)

/** Écran Compte : profil + statistiques. Le thème est lu/écrit directement dans les réglages. */
class AccountController(
    private val repository: AccountRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AccountUiState())
    val state: StateFlow<AccountUiState> = _state.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = settings.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.SYSTEM)

    // Pas de load() dans init : l’écran le déclenche à chaque retour au premier plan (LifecycleResumeEffect).

    /** Appelé aussi au retour de « Modifier le profil » : le nom affiché est toujours à jour. */
    fun load() {
        viewModelScope.launch {
            val next = when (val r = repository.getProfile()) {
                is ApiResult.Success -> LoadState.Ready(r.data)
                is ApiResult.Failure -> LoadState.Error(r.message)
            }
            _state.update { it.copy(profile = it.profile.replacedBy(next)) }
        }
        viewModelScope.launch {
            val r = repository.getOrders()
            if (r is ApiResult.Success) {
                val paid = r.data.filter { it.status == com.example.store_app.models.OrderStatus.PAID }
                _state.update { it.copy(orderCount = r.data.size, totalSpent = paid.sumOf { o -> o.total }) }
            }
        }
    }

    fun onRetry() {
        _state.update { it.copy(profile = LoadState.Loading) }
        load()
    }

    fun onThemeChange(mode: ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { AccountController(Repositories.account, Repositories.settings) }
        }
    }
}
