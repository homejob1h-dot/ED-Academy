package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URI
import java.util.Locale

object UrlUtils {
    private const val MAX_URL_LENGTH = 1000

    /**
     * Validates an external HTTP/HTTPS URL without modifying it.
     * Returns a user-facing error message if invalid, or null if valid.
     */
    fun validateExternalUrl(raw: String, required: Boolean = true): String? {
        if (raw.isEmpty()) {
            return if (required) "Please enter a content URL." else null
        }
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return if (required) "Please enter a content URL." else null
        }
        if (trimmed.length > MAX_URL_LENGTH) {
            return "URL is too long (maximum $MAX_URL_LENGTH characters)."
        }
        if (trimmed.any { it.isWhitespace() }) {
            return "URL cannot contain spaces. Please check the link."
        }
        val lower = trimmed.lowercase(Locale.US)
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
            return "Please enter a full URL starting with https:// or http://"
        }
        val parsed = runCatching { URI(trimmed) }.getOrNull()
            ?: return "Invalid URL format. Please check the link and try again."
        val scheme = parsed.scheme?.lowercase(Locale.US)
        if (scheme != "http" && scheme != "https") {
            return "Only http:// and https:// URLs are supported."
        }
        val host = parsed.host
        if (host.isNullOrBlank()) {
            return "URL is missing a valid website address (domain)."
        }
        if (!host.contains('.') && !host.equals("localhost", ignoreCase = true)) {
            return "URL domain appears incomplete. Example: https://example.com"
        }
        return null
    }

    /**
     * Returns a friendly platform name for displaying alongside the original URL.
     */
    fun detectPlatformLabel(raw: String): String {
        val host = runCatching { URI(raw.trim()).host?.lowercase(Locale.US) }.getOrNull()
            ?.removePrefix("www.")
            ?.removePrefix("m.")
            .orEmpty()
        return when {
            host.isBlank() -> "External Link"
            host == "youtu.be" || host.endsWith("youtube.com") -> "YouTube"
            host == "fb.watch" || host.endsWith("facebook.com") -> "Facebook"
            host == "t.me" || host.endsWith("telegram.me") || host.endsWith("telegram.org") -> "Telegram"
            host.endsWith("drive.google.com") || host.endsWith("docs.google.com") -> "Google Drive"
            host.endsWith("dropbox.com") || host.endsWith("dropboxusercontent.com") -> "Dropbox"
            host.endsWith("vimeo.com") -> "Vimeo"
            else -> host
        }
    }

    /**
     * Opens the exact original HTTP/HTTPS URL in an external browser or platform app.
     */
    fun openExternalUrl(context: Context, rawUrl: String): Result<Unit> {
        val validationError = validateExternalUrl(rawUrl, required = true)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val cleanUrl = rawUrl.trim()
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (_: ActivityNotFoundException) {
            Result.failure(
                IllegalStateException(
                    "No browser or app is available to open this link. Copy the URL and open it in a browser."
                )
            )
        } catch (_: Exception) {
            Result.failure(
                IllegalStateException(
                    "Unable to open this link right now. The URL may be unavailable or restricted by its hosting platform."
                )
            )
        }
    }

    fun isHttpUrl(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return false
        return trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    }

    /**
     * Validates an external HTTP/HTTPS image URL for course covers and logos.
     * Returns an understandable error message if invalid, or null if valid.
     */
    fun validateImageUrl(raw: String, required: Boolean = false): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return if (required) "Please enter an image URL." else null
        }
        val baseError = validateExternalUrl(trimmed, required = required)
        if (baseError != null) {
            return when {
                baseError.contains("spaces") -> "Image URL cannot contain spaces. Please check the link."
                baseError.contains("starting with") -> "Image URL must start with https:// or http://"
                baseError.contains("too long") -> baseError
                else -> "Please enter a valid HTTP or HTTPS image URL."
            }
        }
        return null
    }

    /**
     * Validates a mobile sender phone number entered for manual payment verification.
     */
    fun validateSenderPhone(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return "Please enter the sender's phone number."
        }
        if (!trimmed.matches(Regex("^[0-9+\\-\\s]+$"))) {
            return "Phone number can only contain digits, +, -, or spaces."
        }
        val digits = trimmed.count { it.isDigit() }
        if (digits < 7 || digits > 15) {
            return "Please enter a valid mobile number (e.g., 01XXXXXXXXX)."
        }
        return null
    }

    fun formatBdt(amount: Double): String {
        return if (amount % 1.0 == 0.0) {
            amount.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", amount)
        }
    }

    fun formatDateTime(timestamp: com.google.firebase.Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Just now"
        return java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(date)
    }
}
