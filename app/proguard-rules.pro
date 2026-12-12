# Keep Kotlinx Serialization & Hermes OpenRPC models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keep,includedescriptorclasses class dev.hermes.android.core.model.**$$serializer { *; }
-keep,includedescriptorclasses class dev.hermes.android.core.protocol.**$$serializer { *; }
-keep,includedescriptorclasses class dev.hermes.android.core.updater.**$$serializer { *; }
-keepclassmembers class dev.hermes.android.** {
    *** Companion;
}
