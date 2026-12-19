package com.example.data.remote

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

/**
 * Logs sanitized Firestore diagnostics without emitting PII (emails, phone numbers,
 * display names, or full user IDs) into system logs.
 */
fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val redactedUid = currentUser?.uid?.let { uid ->
        if (uid.length > 6) "***${uid.takeLast(4)}" else "***"
    }
    val redactedPath = path?.replace(Regex("users/[^/]+"), "users/***")

    val errorCode = (rootError as? FirebaseFirestoreException)?.code?.name ?: "UNKNOWN"

    val errorInfoJson = JSONObject().apply {
        put("errorCode", errorCode)
        put("operationType", operationType.value)
        put("path", redactedPath)
        put("authenticated", currentUser != null)
        put("userRef", redactedUid)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}
