package de.robinrehbein.birdy.platform

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** One-shot vibration via Vibrator/VibratorManager (needs android.permission.VIBRATE). */
class AndroidHaptics(context: Context) : Haptics {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    override fun vibrate(millis: Int) {
        val v = vibrator ?: return
        if (millis <= 0) return
        runCatching {
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= 26) {
                val amp = when {
                    millis <= 20 -> 140
                    millis <= 45 -> 210
                    else -> 255
                }
                v.vibrate(VibrationEffect.createOneShot(millis.toLong(), amp))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(millis.toLong())
            }
        }
    }
}
