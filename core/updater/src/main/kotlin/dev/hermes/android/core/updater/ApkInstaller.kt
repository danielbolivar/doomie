package dev.hermes.android.core.updater

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

sealed interface ApkInstallStatus {
    data object Idle : ApkInstallStatus
    data object Installing : ApkInstallStatus
    data object AwaitingUserConfirmation : ApkInstallStatus
    data object Success : ApkInstallStatus
    data object Cancelled : ApkInstallStatus
    data class Failed(val reason: String) : ApkInstallStatus
}

object ApkInstaller {
    const val ACTION_INSTALL_COMPLETE = "dev.hermes.android.core.updater.INSTALL_COMPLETE"

    private val _installStatus = MutableStateFlow<ApkInstallStatus>(ApkInstallStatus.Idle)
    val installStatus: StateFlow<ApkInstallStatus> = _installStatus.asStateFlow()

    fun onInstallStatus(status: ApkInstallStatus) {
        _installStatus.value = status
    }

    fun resetInstallStatus() {
        _installStatus.value = ApkInstallStatus.Idle
    }

    fun canRequestPackageInstalls(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun createUnknownSourcesIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:${context.packageName}".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * Installs a SHA-256-verified APK using Android's PackageInstaller Session API with
     * [ApkInstallReceiver] handling [PackageInstaller.STATUS_PENDING_USER_ACTION],
     * falling back to FileProvider + ACTION_VIEW if session creation fails.
     */
    fun installApk(
        context: Context,
        apkFile: File,
        targetPackageName: String? = null,
    ): Result<Unit> {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            val err = IllegalStateException("Update package file is missing.")
            _installStatus.value = ApkInstallStatus.Failed(err.message ?: "Update package missing")
            return Result.failure(err)
        }

        _installStatus.value = ApkInstallStatus.Installing

        return runCatching {
            val archivePkg = targetPackageName?.takeIf { it.isNotBlank() }
                ?: runCatching {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)?.packageName
                }.getOrNull()
            val isSelfUpdate = archivePkg == null || archivePkg == context.packageName
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            if (!archivePkg.isNullOrBlank()) {
                params.setAppPackageName(archivePkg)
            }
            if (isSelfUpdate && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }

            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                apkFile.inputStream().use { input ->
                    session.openWrite("doomie_update", 0, apkFile.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }

                val callbackIntent = Intent(context, ApkInstallReceiver::class.java).apply {
                    action = ACTION_INSTALL_COMPLETE
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
                session.commit(pendingIntent.intentSender)
            }
        }.recoverCatching {
            installWithFileProviderFallback(context, apkFile)
            _installStatus.value = ApkInstallStatus.AwaitingUserConfirmation
        }.onFailure { err ->
            _installStatus.value = ApkInstallStatus.Failed(err.message ?: "Unable to launch package installer")
        }
    }

    fun installWithFileProviderFallback(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.updater.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
