package com.unvoice.admin.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@JsonClass(generateAdapter = true)
data class AdminLoginRequest(
    val email: String,
    val password: String,
    val totpCode: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminLoginResponse(
    val token: String,
    val adminEmail: String,
    val role: String,
    val expiresAt: String
)

@JsonClass(generateAdapter = true)
data class AdminDashboardMetrics(
    val totalSessions: Int = 0,
    val activeSessions: Int = 0,
    val activeCalls: Int = 0,
    val waitingQueue: Int = 0,
    val pendingReports: Int = 0,
    val suspendedSessions: Int = 0,
    val turnProvider: String = "unconfigured",
    val turnConfigured: Boolean = false,
    val backendStatus: String = "ok",
    val databaseStatus: String = "unknown",
    val matchingEnabled: Boolean = true,
    val maintenanceMode: Boolean = false
)

@JsonClass(generateAdapter = true)
data class AdminReportItem(
    val id: String,
    val roomId: String? = null,
    val reporterRef: String,
    val reportedRef: String? = null,
    val category: String,
    val details: String,
    val status: String,
    val priority: String = "normal",
    val moderatorNotes: String? = null,
    val createdAt: String
)

@JsonClass(generateAdapter = true)
data class ResolveReportRequest(
    val status: String,
    val moderatorNotes: String
)

@JsonClass(generateAdapter = true)
data class AdminSessionItem(
    val sessionRef: String,
    val displayAlias: String,
    val status: String,
    val reportCount: Int = 0,
    val createdAt: String,
    val lastActiveAt: String? = null
)

@JsonClass(generateAdapter = true)
data class RestrictSessionRequest(
    val action: String, // temp_suspend | perm_suspend | unban | terminate
    val durationHours: Int = 24,
    val reason: String
)

@JsonClass(generateAdapter = true)
data class SystemSettingsDto(
    val matchingEnabled: Boolean = true,
    val maintenanceMode: Boolean = false,
    val skipCooldownSeconds: Int = 5,
    val maxReportsPerHour: Int = 10,
    val turnTtlSeconds: Int = 600,
    val autoBanUniqueReports: Int = 4,
    val autoBanHours: Int = 24,
    val broadcastMessage: String = "",
    val broadcastActive: Boolean = false,
    val updateEnabled: Boolean = true,
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "1.0",
    val minSupportedVersionCode: Int = 1,
    val updateUrl: String = "https://t.me/unvoicechat",
    val updateNotes: String = "",
    val telegramChannelUrl: String = "https://t.me/unvoicechat"
)

@JsonClass(generateAdapter = true)
data class TrendDayDto(
    val label: String,
    val calls: Int = 0,
    val sessions: Int = 0
)

@JsonClass(generateAdapter = true)
data class AdminAnalyticsResponse(
    val days: List<TrendDayDto> = emptyList(),
    val likes: Int = 0,
    val dislikes: Int = 0,
    val urgentPending: Int = 0
)

@JsonClass(generateAdapter = true)
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String
)

@JsonClass(generateAdapter = true)
data class AddModeratorRequest(
    val email: String,
    val password: String,
    val role: String = "moderator"
)

@JsonClass(generateAdapter = true)
data class AuditLogItem(
    val id: String,
    val adminEmail: String,
    val action: String,
    val targetRef: String? = null,
    val summary: String,
    val createdAt: String
)

@JsonClass(generateAdapter = true)
data class AdminOkResponse(
    val ok: Boolean,
    val message: String = ""
)

interface UnvoiceAdminApi {
    @POST("api/v1/admin/auth/login")
    suspend fun login(@Body request: AdminLoginRequest): AdminLoginResponse

    @POST("api/v1/admin/auth/logout")
    suspend fun logout(): AdminOkResponse

    @GET("api/v1/admin/dashboard")
    suspend fun getDashboard(): AdminDashboardMetrics

    @GET("api/v1/admin/reports")
    suspend fun getReports(@Query("status") status: String = "pending"): List<AdminReportItem>

    @POST("api/v1/admin/reports/{id}/resolve")
    suspend fun resolveReport(@Path("id") id: String, @Body req: ResolveReportRequest): AdminOkResponse

    @GET("api/v1/admin/sessions")
    suspend fun searchSessions(@Query("q") query: String): List<AdminSessionItem>

    @POST("api/v1/admin/sessions/{ref}/restrict")
    suspend fun restrictSession(@Path("ref") ref: String, @Body req: RestrictSessionRequest): AdminOkResponse

    @GET("api/v1/admin/settings")
    suspend fun getSettings(): SystemSettingsDto

    @PUT("api/v1/admin/settings")
    suspend fun updateSettings(@Body settings: SystemSettingsDto): AdminOkResponse

    @POST("api/v1/admin/emergency-shutdown")
    suspend fun emergencyShutdown(): AdminOkResponse

    @GET("api/v1/admin/audit-logs")
    suspend fun getAuditLogs(): List<AuditLogItem>

    @GET("api/v1/admin/analytics")
    suspend fun getAnalytics(): AdminAnalyticsResponse

    @POST("api/v1/admin/team/change-password")
    suspend fun changePassword(@Body req: ChangePasswordRequest): AdminOkResponse

    @POST("api/v1/admin/team/moderators")
    suspend fun addModerator(@Body req: AddModeratorRequest): AdminOkResponse

    @POST("api/v1/admin/cleanup")
    suspend fun runCleanup(): AdminOkResponse
}

class AdminTokenVault(context: Context) {
    private val keyAlias = "unvoice_admin_aes_key"
    private val prefs = context.getSharedPreferences("unvoice_admin_vault", Context.MODE_PRIVATE)

    private fun getKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(keyAlias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    companion object {
        const val DEFAULT_BACKEND_URL = "https://unvoice-backend.onrender.com"
    }

    fun saveBackendUrl(url: String) {
        prefs.edit().putString("backend_url", url.trim().trimEnd('/')).apply()
    }

    fun readBackendUrl(): String {
        val saved = prefs.getString("backend_url", null)?.trim()
        return if (saved.isNullOrBlank()) DEFAULT_BACKEND_URL else saved
    }

    fun saveAdminSession(token: String, email: String, role: String) {
        runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getKey())
            val enc = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
            prefs.edit()
                .putString("enc_token", Base64.encodeToString(enc, Base64.NO_WRAP))
                .putString("enc_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .putString("email", email)
                .putString("role", role)
                .apply()
        }
    }

    fun readToken(): String? = runCatching {
        val enc = Base64.decode(prefs.getString("enc_token", null) ?: return null, Base64.NO_WRAP)
        val iv = Base64.decode(prefs.getString("enc_iv", null) ?: return null, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(enc), Charsets.UTF_8)
    }.getOrNull()

    fun readEmail(): String? = prefs.getString("email", null)
    fun readRole(): String? = prefs.getString("role", null)

    fun clearSession() {
        prefs.edit().remove("enc_token").remove("enc_iv").remove("email").remove("role").apply()
    }
}

object AdminApiFactory {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    fun build(baseUrl: String, tokenProvider: () -> String?): UnvoiceAdminApi? {
        val clean = baseUrl.trim().trimEnd('/')
        if (!clean.startsWith("https://")) return null
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(Interceptor { chain ->
                val req = chain.request().newBuilder()
                tokenProvider()?.takeIf { it.isNotBlank() }?.let {
                    req.header("Authorization", "Bearer $it")
                }
                chain.proceed(req.build())
            })
            .build()
        return Retrofit.Builder()
            .baseUrl("$clean/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(UnvoiceAdminApi::class.java)
    }
}
