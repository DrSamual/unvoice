package com.example.unvoice.data.remote

import com.example.unvoice.data.models.AppUpdateInfo
import com.example.unvoice.data.models.BlockRequest
import com.example.unvoice.data.models.CallFeedbackRequest
import com.example.unvoice.data.models.CreateSessionRequest
import com.example.unvoice.data.models.EndCallRequest
import com.example.unvoice.data.models.HealthResponse
import com.example.unvoice.data.models.NoticeResponse
import com.example.unvoice.data.models.PreferencesPayload
import com.example.unvoice.data.models.PresenceResponse
import com.example.unvoice.data.models.RefreshSessionResponse
import com.example.unvoice.data.models.ReportRequest
import com.example.unvoice.data.models.SessionResponse
import com.example.unvoice.data.models.SimpleOkResponse
import com.example.unvoice.data.models.TurnCredentialsResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import java.util.concurrent.TimeUnit

interface UnvoiceApi {
    @GET("health")
    suspend fun getHealth(): HealthResponse

    @GET("api/v1/presence")
    suspend fun getPresence(): PresenceResponse

    @GET("api/v1/notice")
    suspend fun getNotice(): NoticeResponse

    @GET("api/v1/app/update")
    suspend fun getAppUpdate(): AppUpdateInfo

    @POST("api/v1/call/feedback")
    suspend fun sendCallFeedback(@Body request: CallFeedbackRequest): SimpleOkResponse

    @POST("api/v1/session/create")
    suspend fun createSession(@Body request: CreateSessionRequest): SessionResponse

    @POST("api/v1/session/refresh")
    suspend fun refreshSession(): RefreshSessionResponse

    @DELETE("api/v1/session")
    suspend fun revokeSession(): SimpleOkResponse

    @GET("api/v1/preferences")
    suspend fun getPreferences(): PreferencesPayload

    @PUT("api/v1/preferences")
    suspend fun updatePreferences(@Body payload: PreferencesPayload): SimpleOkResponse

    @GET("api/v1/turn/credentials")
    suspend fun getTurnCredentials(): TurnCredentialsResponse

    @POST("api/v1/call/end")
    suspend fun endCall(@Body request: EndCallRequest): SimpleOkResponse

    @POST("api/v1/reports")
    suspend fun submitReport(@Body request: ReportRequest): SimpleOkResponse

    @POST("api/v1/blocks")
    suspend fun submitBlock(@Body request: BlockRequest): SimpleOkResponse
}

object UnvoiceApiClient {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun isValidHttpsUrl(url: String): Boolean {
        val cleaned = url.trim().trimEnd('/')
        return cleaned.startsWith("https://") && cleaned.length > 10
    }

    fun build(baseUrl: String, tokenProvider: () -> String?): UnvoiceApi? {
        val normalized = baseUrl.trim().trimEnd('/')
        if (!isValidHttpsUrl(normalized)) return null

        val authInterceptor = Interceptor { chain ->
            val token = tokenProvider()
            val req = chain.request().newBuilder()
            if (!token.isNullOrBlank()) {
                req.header("Authorization", "Bearer $token")
            }
            req.header("X-Unvoice-Client", "android")
            chain.proceed(req.build())
        }

        // Minimal non-sensitive logging (never logs tokens, headers, or bodies)
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

        val okHttp = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS) // accounts for Render cold starts
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .build()

        return Retrofit.Builder()
            .baseUrl("$normalized/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(UnvoiceApi::class.java)
    }
}
