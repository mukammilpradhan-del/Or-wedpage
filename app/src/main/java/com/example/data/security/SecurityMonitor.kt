package com.example.data.security

import android.util.Log
import java.util.ArrayDeque

enum class SecurityEventType {
    AUTH_FAILED,
    AUTH_RATE_LIMITED,
    AUTH_SESSION_INVALID,
    OTP_RATE_LIMITED,
    AI_RATE_LIMITED,
    PROMPT_INJECTION_FLAGGED,
    UNSAFE_URL_BLOCKED,
    UNSAFE_UPLOAD_BLOCKED,
    ACCOUNT_ACTION_SENSITIVE
}

data class SecurityEventRecord(
    val timestampMs: Long,
    val type: SecurityEventType,
    val summary: String
)

/**
 * Thread-safe client-side security monitor, rate limiter, and PII-free alert logger.
 * Never stores or logs passwords, tokens, OTP codes, full emails, or phone numbers.
 */
object SecurityMonitor {
    private const val TAG = "DeenSathiSecurity"

    private const val MAX_LOGIN_ATTEMPTS_WINDOW = 5
    private const val LOGIN_WINDOW_MS = 10 * 60_000L
    private const val LOGIN_LOCKOUT_MS = 60_000L

    private const val MAX_OTP_REQUESTS_WINDOW = 5
    private const val OTP_WINDOW_MS = 10 * 60_000L
    private const val OTP_MIN_INTERVAL_MS = 30_000L

    private const val MAX_AI_REQUESTS_PER_MINUTE = 12
    private const val AI_WINDOW_MS = 60_000L

    private const val MAX_EVENT_LOG_SIZE = 100

    private val lock = Any()
    private val failedAuthTimestamps = ArrayDeque<Long>()
    private var authLockoutUntilMs: Long = 0L

    private val otpDispatchTimestamps = ArrayDeque<Long>()
    private val aiRequestTimestamps = ArrayDeque<Long>()
    private val eventLog = ArrayDeque<SecurityEventRecord>()

    /**
     * Checks whether a login/password-reset attempt is allowed.
     * Returns null if allowed, or a user-facing error message with remaining cooldown seconds.
     */
    fun checkAuthAllowed(nowMs: Long = System.currentTimeMillis()): String? {
        synchronized(lock) {
            if (authLockoutUntilMs > nowMs) {
                val waitSec = ((authLockoutUntilMs - nowMs + 999L) / 1000L).toInt().coerceAtLeast(1)
                recordEventLocked(
                    nowMs = nowMs,
                    type = SecurityEventType.AUTH_RATE_LIMITED,
                    summary = "Auth attempt blocked during cooldown (${waitSec}s remaining)"
                )
                return "Too many failed sign-in attempts. Please wait ${waitSec}s and try again."
            }
            if (authLockoutUntilMs in 1L..nowMs) {
                authLockoutUntilMs = 0L
                failedAuthTimestamps.clear()
            }
            return null
        }
    }

    fun recordAuthFailure(providerLabel: String, nowMs: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            pruneOldLocked(failedAuthTimestamps, nowMs - LOGIN_WINDOW_MS)
            failedAuthTimestamps.addLast(nowMs)
            val count = failedAuthTimestamps.size
            recordEventLocked(
                nowMs = nowMs,
                type = SecurityEventType.AUTH_FAILED,
                summary = "Failed sign-in on provider=$providerLabel (windowCount=$count)"
            )
            if (count >= MAX_LOGIN_ATTEMPTS_WINDOW) {
                authLockoutUntilMs = nowMs + LOGIN_LOCKOUT_MS
                recordEventLocked(
                    nowMs = nowMs,
                    type = SecurityEventType.AUTH_RATE_LIMITED,
                    summary = "Brute-force threshold reached on provider=$providerLabel; 60s lockout applied"
                )
            }
        }
    }

    fun recordAuthSuccess(nowMs: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            failedAuthTimestamps.clear()
            authLockoutUntilMs = 0L
            recordEventLocked(
                nowMs = nowMs,
                type = SecurityEventType.ACCOUNT_ACTION_SENSITIVE,
                summary = "Authenticated session verified"
            )
        }
    }

    /**
     * Enforces minimum spacing (30s) and sliding-window cap (5 per 10m) on SMS OTP dispatches.
     */
    fun checkAndRecordOtpRequest(nowMs: Long = System.currentTimeMillis()): String? {
        synchronized(lock) {
            pruneOldLocked(otpDispatchTimestamps, nowMs - OTP_WINDOW_MS)
            val last = otpDispatchTimestamps.lastOrNull()
            if (last != null && (nowMs - last) < OTP_MIN_INTERVAL_MS) {
                val waitSec = ((OTP_MIN_INTERVAL_MS - (nowMs - last) + 999L) / 1000L).toInt().coerceAtLeast(1)
                recordEventLocked(
                    nowMs = nowMs,
                    type = SecurityEventType.OTP_RATE_LIMITED,
                    summary = "OTP request throttled (min 30s spacing)"
                )
                return "Please wait ${waitSec}s before requesting another OTP."
            }
            if (otpDispatchTimestamps.size >= MAX_OTP_REQUESTS_WINDOW) {
                recordEventLocked(
                    nowMs = nowMs,
                    type = SecurityEventType.OTP_RATE_LIMITED,
                    summary = "OTP 10-minute window cap reached"
                )
                return "Too many OTP requests. Please wait a few minutes before trying again."
            }
            otpDispatchTimestamps.addLast(nowMs)
            return null
        }
    }

    /**
     * Enforces per-minute rate limit on AI generation calls to prevent automated API abuse.
     */
    fun checkAndRecordAiRequest(nowMs: Long = System.currentTimeMillis()): String? {
        synchronized(lock) {
            pruneOldLocked(aiRequestTimestamps, nowMs - AI_WINDOW_MS)
            if (aiRequestTimestamps.size >= MAX_AI_REQUESTS_PER_MINUTE) {
                recordEventLocked(
                    nowMs = nowMs,
                    type = SecurityEventType.AI_RATE_LIMITED,
                    summary = "AI request rate limit triggered (>${MAX_AI_REQUESTS_PER_MINUTE}/min)"
                )
                return "You are sending questions too quickly. Please wait a moment and try again."
            }
            aiRequestTimestamps.addLast(nowMs)
            return null
        }
    }

    fun recordSecurityEvent(
        type: SecurityEventType,
        summary: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        synchronized(lock) {
            recordEventLocked(nowMs, type, summary)
        }
    }

    fun recentEvents(): List<SecurityEventRecord> = synchronized(lock) {
        eventLog.toList()
    }

    fun resetForSignOutOrTests() {
        synchronized(lock) {
            failedAuthTimestamps.clear()
            authLockoutUntilMs = 0L
            otpDispatchTimestamps.clear()
            aiRequestTimestamps.clear()
            eventLog.clear()
        }
    }

    private fun pruneOldLocked(queue: ArrayDeque<Long>, cutoffMs: Long) {
        while (queue.isNotEmpty() && queue.first() < cutoffMs) {
            queue.removeFirst()
        }
    }

    private fun recordEventLocked(nowMs: Long, type: SecurityEventType, summary: String) {
        val safeSummary = summary.replace(Regex("[\\r\\n]+"), " ").take(200)
        if (eventLog.size >= MAX_EVENT_LOG_SIZE) {
            eventLog.removeFirst()
        }
        eventLog.addLast(SecurityEventRecord(nowMs, type, safeSummary))
        runCatching {
            Log.w(TAG, "[${type.name}] $safeSummary")
        }
    }
}
