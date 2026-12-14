package dev.hermes.android.ui.theme

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Calibrated 120 Hz haptic choreography for Doomie Tinta.
 *
 * Follows strict Android haptic UX best practices:
 * - Respects BOTH Android's system haptic preference (never passes FLAG_IGNORE_GLOBAL_SETTING)
 *   AND Doomie's global [isEnabled] preference toggle in Settings -> Appearance.
 * - Reserves vibration strictly for high-value moments:
 *   1. Key confirmations (Clarify/Approval 1-tap, voice send, onboarding connect)
 *   2. Physical-feel controls (switches, visor/theme/time segmented controls, Kanban stage snap)
 *   3. Critical / destructive states (errors, delete/cancel/stop, high-risk approval hold)
 *   4. Concrete micro-interactions (swipe-to-quote, message long-press, voice-lock slide, Buddy Tap-to-Boop)
 * - NEVER vibrates on generic taps, normal list scrolling, or continuous heavy buzzes.
 */
object MintHaptics {
    @Volatile
    var isEnabled: Boolean = true

    private fun perform(view: View, constant: Int) {
        if (!isEnabled) return
        view.performHapticFeedback(constant)
    }

    /**
     * Generic navigation/button taps intentionally stay silent per Android haptic UX best practices.
     * Kept as a no-op so call sites remain clean without buzzing on routine taps.
     */
    @Suppress("UNUSED_PARAMETER")
    fun tap(view: View) {
        // Intentionally silent: reserve haptics for high-value moments & physical-feel controls.
    }

    /** Concrete micro-interaction: message long-press, card long-press, inline drag start. */
    fun longPress(view: View) {
        perform(view, HapticFeedbackConstants.LONG_PRESS)
    }

    /** Light crisp detent: Kanban column snap, visor/theme swatch selection, drag slot snap. */
    fun tick(view: View) {
        perform(view, HapticFeedbackConstants.CLOCK_TICK)
    }

    /** Playful, feather-light tactile pop when booping a Buddy (never a cheap buzz). */
    fun boop(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        perform(view, code)
    }

    /** Crisp mechanical detent for switches (Android 14+ TOGGLE_ON / TOGGLE_OFF). */
    fun toggle(view: View, checked: Boolean) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (checked) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        perform(view, code)
    }

    /** Subtle detent when stepping across dock tabs, segmented controls, or Kanban stages. */
    fun segmentTick(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        perform(view, code)
    }

    /** Crisp magnetic snap when crossing a swipe threshold (Swipe-to-Quote / Voice-Lock slide). */
    fun thresholdPop(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_START
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        perform(view, code)
    }

    /** Soft physical thud when starting a voice note recording. */
    fun voiceStart(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_START
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        perform(view, code)
    }

    /** Deliberate tactile pulse when holding a high-risk approval action. */
    fun heavyHold(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        perform(view, code)
    }

    /** Subtle alert cue when a blocking approval arrives in the active chat. */
    fun approvalArrived(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_START
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        perform(view, code)
    }

    /** Key confirmation: Clarify/Approval 1-tap, onboarding connect, save/apply. */
    fun confirm(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        perform(view, code)
    }

    /** Critical / destructive state: errors, cancel, stop, delete. */
    fun reject(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        perform(view, code)
    }

    /** Tactile acknowledgment when steering / barging into an active turn. */
    fun bargeIn(view: View) {
        perform(view, HapticFeedbackConstants.CONTEXT_CLICK)
    }

    /** Clean release cue when sending a voice note. */
    fun voiceSend(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_END
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        perform(view, code)
    }
}
