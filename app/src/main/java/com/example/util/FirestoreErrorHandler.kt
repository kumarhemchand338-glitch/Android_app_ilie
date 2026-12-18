package com.example.util

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

/**
 * Log only operational diagnostics. Never write email addresses, auth UIDs,
 * provider metadata, or full document payloads to Logcat.
 */
fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val rootError = generateSequence(exception) { it.cause }
        .firstOrNull { it is FirebaseFirestoreException }
        ?: generateSequence(exception) { it.cause }
            .firstOrNull { it !is CancellationException }
        ?: exception

    val firestoreError = rootError as? FirebaseFirestoreException
    val safePath = path
        ?.split("/")
        ?.mapIndexed { index, segment ->
            if (index % 2 == 1) "{id}" else segment
        }
        ?.joinToString("/")
        ?: "unknown"

    val diagnostic = buildString {
        append("operation=").append(operationType.value)
        append(", path=").append(safePath)
        append(", errorType=").append(rootError.javaClass.simpleName)
        firestoreError?.let {
            append(", firestoreCode=").append(it.code.name)
        }
    }
    Log.e("FirestoreError", diagnostic)
    return diagnostic
}

fun unwrapFirestoreError(error: Throwable): Throwable {
    val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    return firestoreError ?: error
}
