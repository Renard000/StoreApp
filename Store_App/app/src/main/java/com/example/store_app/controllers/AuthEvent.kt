package com.example.store_app.controllers

import com.example.store_app.models.User

sealed interface AuthEvent {
    data class Authenticated(val user: User) : AuthEvent
    data object AccountCreated : AuthEvent
    data object InvalidForm : AuthEvent
}