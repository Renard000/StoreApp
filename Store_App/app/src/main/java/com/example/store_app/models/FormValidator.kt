
package com.example.store_app.models

object FormValidator {

    const val MIN_PASSWORD_LENGTH = 8
    private const val MIN_NAME_LENGTH = 3

    private val EMAIL_REGEX = Regex(
        "^[a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$"
    )

    private val PASSWORD_REGEX = Regex(
        "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^\\w\\s]).{8,}$"
    )

    fun email(value: String): ValidationError? = when {
        value.isBlank() -> ValidationError.EMAIL_EMPTY
        !EMAIL_REGEX.matches(value.trim()) -> ValidationError.EMAIL_INVALID
        else -> null
    }

    fun fullName(value: String): ValidationError? = when {
        value.isBlank() -> ValidationError.NAME_EMPTY
        value.trim().length < MIN_NAME_LENGTH -> ValidationError.NAME_TOO_SHORT
        else -> null
    }

    fun password(value: String): ValidationError? = when {
        value.isEmpty() -> ValidationError.PASSWORD_EMPTY
        value.length < MIN_PASSWORD_LENGTH -> ValidationError.PASSWORD_TOO_SHORT
        !PASSWORD_REGEX.matches(value) -> ValidationError.PASSWORD_WEAK
        else -> null
    }
}
