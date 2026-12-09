package com.example.store_app.models

interface AuthRepository {
    suspend fun login(email: String, password: String): AuthResult
    suspend fun signUp(fullName: String, email: String, password: String): AuthResult
}