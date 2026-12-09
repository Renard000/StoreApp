package com.example.store_app.models

data class User(
    val id: String,
    val fullName: String = "",
    val email: String = "",
    val password: String =  ""
)