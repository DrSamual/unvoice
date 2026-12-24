package com.example.unvoice.core.config

object AppConfig {
    const val APP_VERSION = "1.0.0"
    const val POLICY_VERSION = "1.0"
    const val DEFAULT_BACKEND_URL = "https://unvoice-backend.onrender.com"
    const val TELEGRAM_CHANNEL_URL = "https://t.me/unvoicechat"
    const val CONTACT_SUPPORT_EMAIL = "support@unvoice.example"

    val SUPPORTED_LANGUAGES = listOf(
        "Any Language",
        "English",
        "Bengali",
        "Hindi",
        "Arabic",
        "Spanish",
        "French",
        "German",
        "Japanese"
    )

    val SUPPORTED_INTERESTS = listOf(
        "Friendship",
        "Technology",
        "Travel",
        "Music",
        "Movies",
        "Education",
        "Daily Life",
        "Culture",
        "General Conversation"
    )

    enum class MatchingMode(val apiValue: String, val label: String, val subtitle: String) {
        WORLDWIDE_RANDOM("worldwide", "Worldwide Random", "Fastest global match with anyone online"),
        PREFERRED_LANGUAGE("language", "Preferred Language First", "Prioritize speakers of your selected language"),
        SHARED_INTERESTS("interests", "Shared Interests First", "Match around similar conversation topics")
    }

    enum class AudioOutputMode(val label: String) {
        EARPIECE("Earpiece"),
        SPEAKER("Speaker"),
        BLUETOOTH("Bluetooth")
    }

    val REPORT_CATEGORIES = listOf(
        "harassment" to "Harassment or bullying",
        "hate_speech" to "Hate speech",
        "inappropriate_content" to "Inappropriate or unsafe content",
        "threats" to "Threats or intimidation",
        "spam" to "Spam or scam",
        "impersonation" to "Impersonation",
        "child_safety" to "Urgent child-safety concern",
        "other" to "Other safety concern"
    )
}
