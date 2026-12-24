package com.example.unvoice.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import com.example.unvoice.core.config.AppConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.unvoiceDataStore: DataStore<Preferences> by preferencesDataStore(name = "unvoice_prefs")

/**
 * Stores anonymous session tokens encrypted with an Android Keystore AES-256-GCM key,
 * and stores non-sensitive UI/matching preferences in Jetpack DataStore.
 * No permanent device fingerprint or database secret is ever stored.
 */
class SecureTokenStore(private val context: Context) {

    private val keyAlias = "unvoice_session_aes_key"
    private val keyPrefs = context.getSharedPreferences("unvoice_secure_vault", Context.MODE_PRIVATE)

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_ENC_TOKEN = "enc_session_token"
        private const val KEY_ENC_IV = "enc_session_iv"
        private const val KEY_SESSION_REF = "session_ref"
        private const val KEY_DISPLAY_ALIAS = "display_alias"
        private const val KEY_EXPIRES_AT = "expires_at"

        val PREF_SAFETY_ACCEPTED = booleanPreferencesKey("safety_accepted")
        val PREF_THEME_MODE = stringPreferencesKey("theme_mode")
        val PREF_BACKEND_URL = stringPreferencesKey("backend_url")
        val PREF_LANGUAGE = stringPreferencesKey("preferred_language")
        val PREF_INTERESTS = stringSetPreferencesKey("preferred_interests")
        val PREF_MATCHING_MODE = stringPreferencesKey("matching_mode")
        val PREF_AUDIO_OUTPUT = stringPreferencesKey("audio_output")
        val PREF_RELAY_ONLY = booleanPreferencesKey("relay_only_ice")
        val PREF_APP_LOCALE = stringPreferencesKey("app_locale")
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun saveSession(token: String, sessionRef: String, alias: String, expiresAt: String) {
        runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
            val iv = cipher.iv
            keyPrefs.edit()
                .putString(KEY_ENC_TOKEN, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(KEY_ENC_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .putString(KEY_SESSION_REF, sessionRef)
                .putString(KEY_DISPLAY_ALIAS, alias)
                .putString(KEY_EXPIRES_AT, expiresAt)
                .apply()
        }
    }

    fun readSessionToken(): String? {
        return runCatching {
            val encStr = keyPrefs.getString(KEY_ENC_TOKEN, null) ?: return null
            val ivStr = keyPrefs.getString(KEY_ENC_IV, null) ?: return null
            val encBytes = Base64.decode(encStr, Base64.NO_WRAP)
            val ivBytes = Base64.decode(ivStr, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, ivBytes))
            String(cipher.doFinal(encBytes), Charsets.UTF_8)
        }.getOrNull()
    }

    fun readSessionRef(): String? = keyPrefs.getString(KEY_SESSION_REF, null)
    fun readDisplayAlias(): String? = keyPrefs.getString(KEY_DISPLAY_ALIAS, null)
    fun readExpiresAt(): String? = keyPrefs.getString(KEY_EXPIRES_AT, null)

    fun clearSession() {
        keyPrefs.edit().clear().apply()
    }

    val safetyAcceptedFlow: Flow<Boolean> = context.unvoiceDataStore.data.map {
        it[PREF_SAFETY_ACCEPTED] ?: false
    }

    val themeModeFlow: Flow<ThemeMode> = context.unvoiceDataStore.data.map { prefs ->
        when (prefs[PREF_THEME_MODE]) {
            ThemeMode.DARK.name -> ThemeMode.DARK
            ThemeMode.SYSTEM.name -> ThemeMode.SYSTEM
            else -> ThemeMode.LIGHT
        }
    }

    val languageFlow: Flow<String> = context.unvoiceDataStore.data.map {
        it[PREF_LANGUAGE] ?: AppConfig.SUPPORTED_LANGUAGES.first()
    }

    val interestsFlow: Flow<Set<String>> = context.unvoiceDataStore.data.map {
        it[PREF_INTERESTS] ?: emptySet()
    }

    val matchingModeFlow: Flow<AppConfig.MatchingMode> = context.unvoiceDataStore.data.map { prefs ->
        AppConfig.MatchingMode.entries.firstOrNull { it.apiValue == prefs[PREF_MATCHING_MODE] }
            ?: AppConfig.MatchingMode.WORLDWIDE_RANDOM
    }

    val audioOutputFlow: Flow<AppConfig.AudioOutputMode> = context.unvoiceDataStore.data.map { prefs ->
        AppConfig.AudioOutputMode.entries.firstOrNull { it.name == prefs[PREF_AUDIO_OUTPUT] }
            ?: AppConfig.AudioOutputMode.SPEAKER
    }

    suspend fun setSafetyAccepted(accepted: Boolean) {
        context.unvoiceDataStore.edit { it[PREF_SAFETY_ACCEPTED] = accepted }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.unvoiceDataStore.edit { it[PREF_THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: String) {
        context.unvoiceDataStore.edit { it[PREF_LANGUAGE] = language }
    }

    suspend fun setInterests(interests: Set<String>) {
        context.unvoiceDataStore.edit { it[PREF_INTERESTS] = interests }
    }

    suspend fun setMatchingMode(mode: AppConfig.MatchingMode) {
        context.unvoiceDataStore.edit { it[PREF_MATCHING_MODE] = mode.apiValue }
    }

    val appLocaleFlow: Flow<String> = context.unvoiceDataStore.data.map { prefs ->
        if (prefs[PREF_APP_LOCALE] == "bn") "bn" else "en"
    }

    suspend fun setAudioOutput(mode: AppConfig.AudioOutputMode) {
        context.unvoiceDataStore.edit { it[PREF_AUDIO_OUTPUT] = mode.name }
    }

    suspend fun setAppLocale(locale: String) {
        context.unvoiceDataStore.edit { it[PREF_APP_LOCALE] = if (locale == "bn") "bn" else "en" }
    }

    suspend fun clearAllLocalData() {
        clearSession()
        context.unvoiceDataStore.edit { it.clear() }
    }
}
