package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun formatRelativeTime(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return "Just now"
    val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMs)
    val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m"
        hours < 24 -> "${hours}h"
        days < 7 -> "${days}d"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
    }
}

fun formatClockTime(timestamp: Timestamp?): String {
    val date: Date = timestamp?.toDate() ?: Date()
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
}

fun formatCount(count: Long): String {
    return when {
        count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
        count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000.0)
        else -> count.toString()
    }
}

object InputValidator {
    fun sanitizeText(input: String, maxLen: Int): String =
        input.trim().take(maxLen)

    fun extractHashtags(text: String): List<String> =
        Regex("#[A-Za-z0-9_]+")
            .findAll(text)
            .map { it.value.lowercase() }
            .distinct()
            .take(20)
            .toList()

    fun parseCommaList(raw: String, maxItems: Int = 15): List<String> =
        raw.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(maxItems)
}
