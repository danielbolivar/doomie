# ==========================================
# Kotlinx Serialization & Hermes DTOs
# ==========================================
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt
-keep,includedescriptorclasses class dev.hermes.android.core.model.**$$serializer { *; }
-keep,includedescriptorclasses class dev.hermes.android.core.protocol.**$$serializer { *; }
-keep,includedescriptorclasses class dev.hermes.android.core.database.**$$serializer { *; }
-keep,includedescriptorclasses class dev.hermes.android.core.updater.**$$serializer { *; }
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
-keep class dev.hermes.android.core.database.** { *; }

# ==========================================
# Ktor, OkHttp & Coroutines
# ==========================================
-dontwarn io.ktor.**
-dontwarn org.slf4j.**
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class io.ktor.client.engine.okhttp.** { *; }

# ==========================================
# CameraX & ZXing (FOSS QR Scanner)
# ==========================================
-keep class androidx.camera.** { *; }
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
