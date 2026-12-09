package com.example.store_app.models

enum class ValidationError {
    EMAIL_EMPTY,
    EMAIL_INVALID,

    NAME_EMPTY,
    NAME_TOO_SHORT,

    PASSWORD_EMPTY,
    PASSWORD_TOO_SHORT,
    PASSWORD_WEAK
}