package com.example.store_app.controllers

import androidx.compose.runtime.Immutable
import com.example.store_app.models.ValidationError

/**
 * État unique et immuable de l'écran (source de vérité).
 * Les erreurs ne s'affichent qu'après qu'un champ a été quitté ou qu'un envoi a été tenté.
 */
@Immutable
data class AuthUiState(
    val mode: AuthMode = AuthMode.LOGIN,
    val fullName: String = "",
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val serverError: String? = null,
    val accountCreated: Boolean = false,
    val touched: Set<AuthField> = emptySet(),
    val submitAttempted: Boolean = false,
    val nameError: ValidationError? = null,
    val emailError: ValidationError? = null,
    val passwordError: ValidationError? = null
){
    val isSignUp: Boolean get() = mode == AuthMode.SIGN_UP

    val isFormValid: Boolean get() = emailError == null && passwordError == null && (!isSignUp || nameError == null)

    fun visibleError(field: AuthField): ValidationError? {
        if (!submitAttempted && field !in touched) return null
        return when (field) {
            AuthField.FULL_NAME -> nameError
            AuthField.EMAIL -> emailError
            AuthField.PASSWORD -> passwordError
        }
    }
}
