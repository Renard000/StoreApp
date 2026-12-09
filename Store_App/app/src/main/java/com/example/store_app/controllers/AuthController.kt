package com.example.store_app.controllers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.store_app.models.AuthRepository
import com.example.store_app.models.AuthResult
import com.example.store_app.models.FormValidator
import com.example.store_app.models.RemoteAuthRepository
import com.example.store_app.models.SessionStore
import com.example.store_app.models.remote.ApiClient
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Contrôleur (C de MVC) : reçoit les actions, applique la logique, expose l'état. */
class AuthController(
    private val repository: AuthRepository,
) : ViewModel(), AuthActions {

    private val _state = MutableStateFlow(AuthUiState().validated())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    private val _events = Channel<AuthEvent>(Channel.BUFFERED)
    val events: Flow<AuthEvent> = _events.receiveAsFlow()

    override fun onFullNameChange(value: String) =
        _state.update { it.copy(fullName = value, serverError = null).validated() }

    override fun onEmailChange(value: String) =
        _state.update { it.copy(email = value, serverError = null).validated() }

    override fun onPasswordChange(value: String) =
        _state.update { it.copy(password = value, serverError = null).validated() }

    override fun onFieldBlur(field: AuthField) =
        _state.update { if (field in it.touched) it else it.copy(touched = it.touched + field) }

    override fun onTogglePasswordVisibility() =
        _state.update { it.copy(passwordVisible = !it.passwordVisible) }

    override fun onToggleMode() = _state.update {
        if (it.isLoading) return@update it
        it.copy(
            mode = if (it.isSignUp) AuthMode.LOGIN else AuthMode.SIGN_UP,
            touched = emptySet(),
            submitAttempted = false,
            serverError = null,
            accountCreated = false,
        ).validated()
    }

    override fun onSubmit() {
        val current = _state.value
        if (current.isLoading) return // empêche le double envoi

        if (!current.isFormValid) {
            _state.update { it.copy(submitAttempted = true) }
            _events.trySend(AuthEvent.InvalidForm)
            return
        }

        _state.update { it.copy(isLoading = true, serverError = null, accountCreated = false) }
        viewModelScope.launch {
            val result = when (current.mode) {
                AuthMode.LOGIN -> repository.login(current.email.trim(), current.password)
                AuthMode.SIGN_UP -> repository.signUp(
                    current.fullName.trim(), current.email.trim(), current.password,
                )
            }
            when (result) {
                is AuthResult.Success -> when (current.mode) {
                    AuthMode.LOGIN -> {
                        _state.update { it.copy(isLoading = false, password = "").validated() }
                        _events.send(AuthEvent.Authenticated(result.user))
                    }
                    AuthMode.SIGN_UP -> {
                        // Retour en mode connexion : on garde le courriel, on efface le reste.
                        _state.update {
                            it.copy(
                                mode = AuthMode.LOGIN,
                                isLoading = false,
                                fullName = "",
                                password = "",
                                passwordVisible = false,
                                touched = emptySet(),
                                submitAttempted = false,
                                accountCreated = true,
                            ).validated()
                        }
                        _events.send(AuthEvent.AccountCreated)
                    }
                }
                is AuthResult.Failure -> {
                    _state.update { it.copy(isLoading = false, serverError = result.message) }
                    _events.send(AuthEvent.InvalidForm)
                }
            }
        }
    }

    /** Recalcule toutes les erreurs à partir des valeurs courantes. */
    private fun AuthUiState.validated() = copy(
        nameError = FormValidator.fullName(fullName),
        emailError = FormValidator.email(email),
        passwordError = FormValidator.password(password),
    )

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                AuthController(RemoteAuthRepository(ApiClient.authApi, SessionStore(app)))
            }
        }
    }
}
