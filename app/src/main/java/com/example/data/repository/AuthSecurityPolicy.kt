package com.example.data.repository

object AuthSecurityPolicy {
    const val OTP_TIMEOUT_SECONDS: Long = 30L
    const val MAX_OTP_ATTEMPTS: Int = 3
    const val OTP_RESEND_LOCKOUT_SECONDS: Int = 60
    const val MIN_AGE: Int = 11
    const val MAX_AGE: Int = 120

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val E164_REGEX = Regex("^\\+[1-9]\\d{6,14}$")

    data class AgeValidationResult(
        val age: Int? = null,
        val errorMessage: String? = null
    )

    fun validateAge(rawAge: String): AgeValidationResult {
        val cleaned = rawAge.trim()
        if (cleaned.isEmpty()) {
            return AgeValidationResult(errorMessage = "Please enter your age before continuing.")
        }
        val parsed = cleaned.toIntOrNull()
            ?: return AgeValidationResult(errorMessage = "Please enter a valid numeric age.")
        if (parsed < MIN_AGE) {
            return AgeValidationResult(
                errorMessage = "Age must be more than 10 to sign in to Deen Sathi."
            )
        }
        if (parsed > MAX_AGE) {
            return AgeValidationResult(errorMessage = "Please enter a valid age between $MIN_AGE and $MAX_AGE.")
        }
        return AgeValidationResult(age = parsed)
    }

    fun isValidEmail(email: String): Boolean =
        EMAIL_REGEX.matches(email.trim())

    fun validateEmailPassword(
        email: String,
        password: String,
        isSignUp: Boolean,
        confirmPassword: String = ""
    ): String? {
        val trimmedEmail = email.trim()
        if (!isValidEmail(trimmedEmail)) {
            return "Please enter a valid email address."
        }
        if (password.isEmpty()) {
            return "Please enter your password."
        }
        if (isSignUp) {
            if (password.length < 8) {
                return "Password must be at least 8 characters long."
            }
            val hasLetter = password.any { it.isLetter() }
            val hasDigit = password.any { it.isDigit() }
            if (!hasLetter || !hasDigit) {
                return "Password must include at least one letter and one number."
            }
            if (password != confirmPassword) {
                return "Passwords do not match."
            }
        }
        return null
    }

    fun normalizePhoneNumber(countryCode: String, nationalNumber: String): String? {
        val ccDigits = countryCode.filter { it.isDigit() }
        val localDigits = nationalNumber.filter { it.isDigit() }.trimStart('0')
        if (ccDigits.isEmpty() || localDigits.length < 6) return null
        val candidate = "+$ccDigits$localDigits"
        return candidate.takeIf { E164_REGEX.matches(it) }
    }

    fun maskPhoneNumber(e164: String): String {
        if (e164.length <= 6) return e164
        val prefix = e164.take(4)
        val suffix = e164.takeLast(3)
        return "$prefix••••$suffix"
    }

    fun isOtpExpired(issuedAtElapsedMs: Long, nowElapsedMs: Long): Boolean {
        if (issuedAtElapsedMs <= 0L) return true
        return (nowElapsedMs - issuedAtElapsedMs) >= OTP_TIMEOUT_SECONDS * 1000L
    }

    fun remainingOtpSeconds(issuedAtElapsedMs: Long, nowElapsedMs: Long): Int {
        if (issuedAtElapsedMs <= 0L) return 0
        val elapsedSeconds = ((nowElapsedMs - issuedAtElapsedMs).coerceAtLeast(0L)) / 1000L
        return (OTP_TIMEOUT_SECONDS - elapsedSeconds).coerceIn(0L, OTP_TIMEOUT_SECONDS).toInt()
    }

    fun providerDisplayName(providerId: String): String = when (providerId) {
        "google.com" -> "Google"
        "apple.com" -> "Apple"
        "microsoft.com" -> "Microsoft"
        "password" -> "Email & Password"
        "phone" -> "Phone OTP"
        else -> providerId
    }
}
