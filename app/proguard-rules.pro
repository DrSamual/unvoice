# WebRTC native JNI bindings
-keep class org.webrtc.** { *; }
-dontwarn org.webrtc.**

# Socket.IO / Engine.IO
-keep class io.socket.** { *; }
-dontwarn io.socket.**
-dontwarn org.json.**

# Retrofit / OkHttp / Moshi
-keepattributes Signature, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations, AnnotationDefault
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class com.example.unvoice.data.models.** { *; }
-keep interface com.example.unvoice.data.remote.UnvoiceApi { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-dontwarn kotlin.reflect.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**

# Keep foreground service class name referenced by Manifest
-keep class com.example.unvoice.service.VoiceCallService { *; }
