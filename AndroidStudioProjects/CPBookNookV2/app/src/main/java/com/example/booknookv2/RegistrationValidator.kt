package com.example.booknookv2

/** Outcome of a registration attempt, shown by RegisterActivity. */
sealed class RegistrationResult {
    object Success : RegistrationResult()
    object UsernameTaken : RegistrationResult()
    object EmailTaken : RegistrationResult()
    data class Invalid(val message: String) : RegistrationResult()
}

/** Input checks for registration. Pure Kotlin so they can be unit tested. */
object RegistrationValidator {
    const val MIN_PASSWORD_LENGTH = 8
    private val EMAIL = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val USERNAME = Regex("^[A-Za-z0-9._-]{3,30}$")

    /** Returns null when the input is fine, otherwise a message for the user. */
    fun validate(username: String, email: String, password: String): String? = when {
        !USERNAME.matches(username.trim()) ->
            "Username must be 3 to 30 letters, numbers, dots, dashes or underscores"
        !EMAIL.matches(email.trim()) -> "Enter a valid email address"
        password.length < MIN_PASSWORD_LENGTH ->
            "Password must be at least $MIN_PASSWORD_LENGTH characters"
        else -> null
    }
}
