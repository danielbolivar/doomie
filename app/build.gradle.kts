import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

abstract class DownloadSherpaOnnxAarTask : DefaultTask() {
    @get:Input
    abstract val downloadUrl: Property<String>

    @get:OutputFile
    abstract val outputFile: RegularFileProperty

    @TaskAction
    fun download() {
        val target = outputFile.get().asFile
        if (target.exists() && target.length() >= 10_000_000L) return
        target.parentFile.mkdirs()
        val tmpFile = File(target.parentFile, "${target.name}.tmp")
        URI(downloadUrl.get()).toURL().openStream().use { input ->
            tmpFile.outputStream().use { output -> input.copyTo(output) }
        }
        if (!tmpFile.renameTo(target)) {
            tmpFile.copyTo(target, overwrite = true)
            tmpFile.delete()
        }
    }
}

// Auto-fetch official sherpa-onnx static Android AAR (for on-device NVIDIA Parakeet TDT v3 STT)
// Executed lazily as a Gradle task (Configuration Cache safe) and skipped when restored from CI cache.
val sherpaOnnxVersion = "2.0.4"
val sherpaOnnxAarFile = layout.projectDirectory.file("libs/sherpa-onnx-$sherpaOnnxVersion.aar")
val downloadSherpaOnnxAar = tasks.register<DownloadSherpaOnnxAarTask>("downloadSherpaOnnxAar") {
    downloadUrl.set("https://github.com/k2-fsa/sherpa-onnx/releases/download/v$sherpaOnnxVersion/sherpa-onnx-static-link-onnxruntime-$sherpaOnnxVersion.aar")
    outputFile.set(sherpaOnnxAarFile)
    onlyIf {
        val f = outputFile.get().asFile
        !f.exists() || f.length() < 10_000_000L
    }
}

android {
    namespace = "dev.hermes.android"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    val envVersionCode = providers.environmentVariable("HERMES_VERSION_CODE").orNull?.toIntOrNull()
    val envVersionName = providers.environmentVariable("HERMES_VERSION_NAME").orNull?.takeIf { it.isNotBlank() }

    defaultConfig {
        applicationId = "dev.doomie.app"
        minSdk = 26
        targetSdk = 37
        versionCode = envVersionCode ?: 63
        versionName = envVersionName ?: "0.6.11"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    flavorDimensions += "channel"
    productFlavors {
        create("stable") {
            dimension = "channel"
            buildConfigField("boolean", "IS_PREVIEW_BUILD", "false")
            buildConfigField("String", "RELEASE_CHANNEL", "\"stable\"")
        }
        create("preview") {
            dimension = "channel"
            applicationIdSuffix = ".preview"
            buildConfigField("boolean", "IS_PREVIEW_BUILD", "true")
            buildConfigField("String", "RELEASE_CHANNEL", "\"preview\"")
        }
    }

    val keystorePath = providers.environmentVariable("HERMES_KEYSTORE_PATH").orNull
    val keystorePassword = providers.environmentVariable("HERMES_KEYSTORE_PASSWORD").orNull
    val keyAliasName = providers.environmentVariable("HERMES_KEY_ALIAS").orNull
    val keyAliasPassword = providers.environmentVariable("HERMES_KEY_PASSWORD").orNull
    val hasReleaseSigning = !keystorePath.isNullOrBlank() &&
        !keystorePassword.isNullOrBlank() &&
        !keyAliasName.isNullOrBlank() &&
        !keyAliasPassword.isNullOrBlank()

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = keystorePassword
                keyAlias = keyAliasName
                keyPassword = keyAliasPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            ndk {
                abiFilters += listOf("arm64-v8a")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        checkDependencies = false
        checkReleaseBuilds = false
        ignoreTestSources = true
        abortOnError = true
    }

    val isCi = providers.environmentVariable("CI").orNull.equals("true", ignoreCase = true)

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxParallelForks = if (isCi) {
                    (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(2)
                } else {
                    1
                }
                it.jvmArgs("-Xmx1536m")
            }
        }
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose_stability.conf"))
}

androidComponents {
    beforeVariants { variantBuilder ->
        variantBuilder.androidTest.enable = false
        if (variantBuilder.buildType == "release") {
            variantBuilder.hostTests[com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE]?.enable = false
        }
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:protocol"))
    implementation(project(":core:database"))
    implementation(project(":core:updater"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.sharetarget)

    // Glance Home-Screen Widgets
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    // Hardware-Backed Encryption, Images & UnifiedPush
    implementation(libs.tink.android)
    implementation(libs.coil.compose)
    implementation(libs.unifiedpush.connector) {
        exclude(group = "com.google.crypto.tink", module = "tink")
    }

    // FOSS QR Scanner (CameraX + ZXing, Apache-2.0 — zero Play Services)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.zxing.core)

    // On-device NVIDIA Parakeet TDT v3 INT8 Speech-to-Text (sherpa-onnx static runtime)
    implementation(files(downloadSherpaOnnxAar.flatMap { it.outputFile }))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
}
