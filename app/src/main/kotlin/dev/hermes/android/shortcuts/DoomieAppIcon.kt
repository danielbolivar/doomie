package dev.hermes.android.shortcuts

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import dev.hermes.android.R

/**
 * Curated selectable launcher icons backed by `<activity-alias>` entries in `AndroidManifest.xml`.
 * `MainActivity` itself stays permanently enabled so widgets, deep links, and Direct Share never break.
 */
enum class DoomieAppIcon(
    val aliasClassName: String,
    @param:StringRes val labelRes: Int,
    val bgHex: Long,
    val bodyHex: Long,
    val visorHex: Long,
    val eyeHex: Long,
) {
    PAPER(
        aliasClassName = "dev.hermes.android.LauncherPaper",
        labelRes = R.string.app_icon_paper,
        bgHex = 0xFFF7F7F5,
        bodyHex = 0xFF09090B,
        visorHex = 0xFFF4EFE6,
        eyeHex = 0xFF09090B,
    ),
    OBSIDIAN(
        aliasClassName = "dev.hermes.android.LauncherObsidian",
        labelRes = R.string.app_icon_obsidian,
        bgHex = 0xFF0B0B0E,
        bodyHex = 0xFFF4F4F5,
        visorHex = 0xFFF4EFE6,
        eyeHex = 0xFF09090B,
    ),
    COBALT(
        aliasClassName = "dev.hermes.android.LauncherCobalt",
        labelRes = R.string.app_icon_cobalt,
        bgHex = 0xFF0B1324,
        bodyHex = 0xFF60A5FA,
        visorHex = 0xFFF4EFE6,
        eyeHex = 0xFF09090B,
    ),
    MINT(
        aliasClassName = "dev.hermes.android.LauncherMint",
        labelRes = R.string.app_icon_mint,
        bgHex = 0xFF0A1D17,
        bodyHex = 0xFF34D399,
        visorHex = 0xFFF4EFE6,
        eyeHex = 0xFF09090B,
    ),
    AMBER(
        aliasClassName = "dev.hermes.android.LauncherAmber",
        labelRes = R.string.app_icon_amber,
        bgHex = 0xFF1A140C,
        bodyHex = 0xFFF59E0B,
        visorHex = 0xFFF4EFE6,
        eyeHex = 0xFF09090B,
    ),
    VIOLET(
        aliasClassName = "dev.hermes.android.LauncherViolet",
        labelRes = R.string.app_icon_violet,
        bgHex = 0xFF141024,
        bodyHex = 0xFFA78BFA,
        visorHex = 0xFFF4EFE6,
        eyeHex = 0xFF09090B,
    ),
}

object DoomieAppIconManager {

    fun currentIcon(context: Context): DoomieAppIcon {
        val pm = context.packageManager
        val pkg = context.packageName
        return runCatching {
            DoomieAppIcon.entries.firstOrNull { icon ->
                val state = pm.getComponentEnabledSetting(ComponentName(pkg, icon.aliasClassName))
                state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } ?: DoomieAppIcon.PAPER
        }.getOrDefault(DoomieAppIcon.PAPER)
    }

    fun applyIcon(context: Context, selected: DoomieAppIcon): Boolean {
        val pm = context.packageManager
        val pkg = context.packageName
        return runCatching {
            // Enable the target alias first so Android never sees 0 launcher activities momentarily.
            pm.setComponentEnabledSetting(
                ComponentName(pkg, selected.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            DoomieAppIcon.entries.forEach { other ->
                if (other != selected) {
                    pm.setComponentEnabledSetting(
                        ComponentName(pkg, other.aliasClassName),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
            true
        }.getOrDefault(false)
    }
}
