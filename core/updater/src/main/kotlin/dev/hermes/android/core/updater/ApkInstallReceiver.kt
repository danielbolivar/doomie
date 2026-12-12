package dev.hermes.android.core.updater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build

/**
 * Handles Android [PackageInstaller.Session.commit] status broadcasts so the system's
 * install-confirmation prompt actually launches when required ([PackageInstaller.STATUS_PENDING_USER_ACTION])
 * and so the UI never spins indefinitely if installation fails or is cancelled.
 */
class ApkInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ApkInstaller.ACTION_INSTALL_COMPLETE) return

        val status = intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS,
            PackageInstaller.STATUS_FAILURE,
        )
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = extractConfirmationIntent(intent)
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching {
                        context.startActivity(confirmIntent)
                        ApkInstaller.onInstallStatus(ApkInstallStatus.AwaitingUserConfirmation)
                    }.onFailure { err ->
                        ApkInstaller.onInstallStatus(
                            ApkInstallStatus.Failed(err.message ?: "Could not open Android package installer"),
                        )
                    }
                } else {
                    ApkInstaller.onInstallStatus(
                        ApkInstallStatus.Failed("Android installer confirmation intent was missing"),
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                ApkInstaller.onInstallStatus(ApkInstallStatus.Success)
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                ApkInstaller.onInstallStatus(ApkInstallStatus.Cancelled)
            }

            else -> {
                val reason = message?.takeIf { it.isNotBlank() }
                    ?: "Package installation failed (code $status)"
                ApkInstaller.onInstallStatus(ApkInstallStatus.Failed(reason))
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractConfirmationIntent(intent: Intent): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }
}
