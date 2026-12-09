package com.example.store_app.controllers

import androidx.compose.runtime.Stable

/** Actions que la vue peut déclencher : la vue ne connaît que ce contrat. */
@Stable
interface AuthActions {
    fun onFullNameChange(value: String)
    fun onEmailChange(value: String)
    fun onPasswordChange(value: String)
    fun onFieldBlur(field: AuthField)
    fun onTogglePasswordVisibility()
    fun onToggleMode()
    fun onSubmit()
}