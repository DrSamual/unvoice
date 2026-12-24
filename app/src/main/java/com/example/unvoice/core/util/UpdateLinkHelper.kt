package com.example.unvoice.core.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.unvoice.core.config.AppConfig

enum class UpdateLinkType {
    TELEGRAM,
    DRIVE,
    DIRECT
}

object UpdateLinkHelper {

    fun isSafeHttpsUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
    }

    fun detectLinkType(rawUrl: String): UpdateLinkType {
        val host = runCatching { Uri.parse(rawUrl.trim()).host?.lowercase().orEmpty() }.getOrDefault("")
        return when {
            host == "t.me" || host.endsWith(".t.me") || host == "telegram.me" || host == "telegram.dog" ->
                UpdateLinkType.TELEGRAM
            host == "drive.google.com" || host == "docs.google.com" ->
                UpdateLinkType.DRIVE
            else -> UpdateLinkType.DIRECT
        }
    }

    /**
     * Normalizes common Google Drive share links into clean viewable URLs while preserving
     * direct download links (`uc?export=download`) and Telegram links unchanged.
     */
    fun normalizeUrl(rawUrl: String): String {
        val clean = rawUrl.trim()
        if (!isSafeHttpsUrl(clean)) return AppConfig.TELEGRAM_CHANNEL_URL
        if (detectLinkType(clean) == UpdateLinkType.DRIVE) {
            val fileMatch = Regex("/file/d/([a-zA-Z0-9_-]+)").find(clean)
            if (fileMatch != null && !clean.contains("export=download")) {
                return "https://drive.google.com/file/d/${fileMatch.groupValues[1]}/view"
            }
        }
        return clean
    }

    /**
     * Opens Telegram, Google Drive, or direct HTTPS update links safely using ACTION_VIEW.
     * Prefers the native Telegram or Drive app when installed, then gracefully falls back to browser.
     */
    fun openExternalLink(context: Context, rawUrl: String): Boolean {
        val normalized = normalizeUrl(rawUrl)
        if (!isSafeHttpsUrl(normalized)) return false
        val uri = Uri.parse(normalized)
        val type = detectLinkType(normalized)

        val preferredPackage = when (type) {
            UpdateLinkType.TELEGRAM -> "org.telegram.messenger"
            UpdateLinkType.DRIVE -> "com.google.android.apps.docs"
            UpdateLinkType.DIRECT -> null
        }

        if (preferredPackage != null) {
            val appIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(preferredPackage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val openedInApp = runCatching {
                context.startActivity(appIntent)
                true
            }.getOrDefault(false)
            if (openedInApp) return true
        }

        val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(browserIntent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }
}
