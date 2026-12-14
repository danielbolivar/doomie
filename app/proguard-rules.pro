# ==========================================
# Kotlinx Serialization & Hermes DTOs
# ==========================================
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt
-keep,includedescriptorclasses class dev.hermes.android.core.model.**$$serializer { *; }
-keep,includedescriptorclasses class dev.hermes.android.core.protocol.**$$serializer { *; }
-keep,includedescriptorclasses class dev.hermes.android.core.database.**$$serializer { *; }
-keep,includedescriptorclasses class dev.hermes.android.core.updater.**$$serializer { *; }
-keep class dev.hermes.android.security.**$$serializer { *; }
-keepclassmembers class dev.hermes.android.** {
    *** Companion;
}
-keepclasseswithmembers class dev.hermes.android.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ==========================================
# Room Offline Database
# ==========================================
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *

# ==========================================
# Ktor, OkHttp & Coroutines
# ==========================================
-dontwarn io.ktor.**
-dontwarn org.slf4j.**
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class io.ktor.client.engine.okhttp.** { *; }

# ==========================================
# CameraX & ZXing (consumer rules bundled in CameraX; ZXing direct calls only)
# ==========================================
-dontwarn com.google.zxing.**

# ==========================================
# Google Tink & Android Keystore (protobuf consumer rules bundled in Tink)
# ==========================================
-dontwarn com.google.crypto.tink.**
-dontwarn java.lang.ClassValue

# ==========================================
# Jetpack Glance, WorkManager, UnifiedPush & Coil
# ==========================================
-keep class * extends androidx.glance.appwidget.GlanceAppWidget
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver
-keep class * extends androidx.work.CoroutineWorker { *; }
-keep class * extends androidx.work.Worker { *; }
-dontwarn org.unifiedpush.android.**
-keep class * implements coil3.util.DecoderServiceLoaderTarget { *; }
-keep class * implements coil3.util.FetcherServiceLoaderTarget { *; }
-dontwarn coil3.**

# ==========================================
# Sherpa-ONNX (On-device Parakeet TDT STT — JNI native bridge)
# ==========================================
-keep class com.k2fsa.sherpa.onnx.** { *; }
-dontwarn com.k2fsa.sherpa.onnx.**
