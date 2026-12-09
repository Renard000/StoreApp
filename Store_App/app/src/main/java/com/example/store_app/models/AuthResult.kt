package com.example.store_app.models

import com.example.store_app.models.User

sealed interface AuthResult {
    data class Success(val user: User) : AuthResult
    data class Failure(val message: String) : AuthResult
}