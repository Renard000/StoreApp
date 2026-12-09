package com.example.store_app.controllers

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.AccountRepository
import com.example.store_app.models.ApiResult
import com.example.store_app.models.ProfileUpdate
import com.example.store_app.models.Repositories
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class EditProfileUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val email: String = "",
    val fullName: String = "",
    val state: String = "",
    val city: String = "",
    val locality: String = "",
    val nameError: Boolean = false,
    val error: String? = null,
) {
    val canSave: Boolean get() = !isLoading && !isSaving
}

sealed interface EditProfileEvent {
    data object Saved : EditProfileEvent
}

class EditProfileController(private val repository: AccountRepository) : ViewModel() {

    private val _state = MutableStateFlow(EditProfileUiState())
    val state: StateFlow<EditProfileUiState> = _state.asStateFlow()

    /** Événement unique (navigation retour) : un Channel, consommé une seule fois. */
    private val _events = Channel<EditProfileEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            when (val r = repository.getProfile()) {
                is ApiResult.Success -> _state.update {
                    it.copy(isLoading = false, email = r.data.email, fullName = r.data.fullName,
                        state = r.data.state, city = r.data.city, locality = r.data.locality)
                }
                is ApiResult.Failure -> _state.update { it.copy(isLoading = false, error = r.message) }
            }
        }
    }

    fun onFullName(v: String) = _state.update { it.copy(fullName = v.take(80), nameError = false) }
    fun onState(v: String) = _state.update { it.copy(state = v.take(60)) }
    fun onCity(v: String) = _state.update { it.copy(city = v.take(60)) }
    fun onLocality(v: String) = _state.update { it.copy(locality = v.take(80)) }

    fun onSave() {
        val s = _state.value
        if (!s.canSave) return
        if (s.fullName.trim().length < 2) {
            _state.update { it.copy(nameError = true) }
            return
        }
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            when (val r = repository.updateProfile(ProfileUpdate(s.fullName, s.state, s.city, s.locality))) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSaving = false) }
                    _events.send(EditProfileEvent.Saved)
                }
                is ApiResult.Failure -> _state.update { it.copy(isSaving = false, error = r.message) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { EditProfileController(Repositories.account) } }
    }
}
