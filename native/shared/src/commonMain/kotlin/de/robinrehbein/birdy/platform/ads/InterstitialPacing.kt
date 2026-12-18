package de.robinrehbein.birdy.platform.ads

import de.robinrehbein.birdy.platform.Clock
import de.robinrehbein.birdy.platform.KeyValueStore
import de.robinrehbein.birdy.platform.StorageKeys

/**
 * Counts completed flight time and runs between automatic interstitial ads, enforces a wall-clock
 * cooldown, skips right after rewarded ads, and limits shown ads per local day.
 */
class InterstitialPacing(
    private val storage: KeyValueStore,
    private val clock: Clock,
    private val intervalMs: Long = INTERVAL_MS,
    private val minRuns: Int = MIN_RUNS,
    private val cooldownMs: Long = COOLDOWN_MS,
    private val dailyLimit: Int = DAILY_LIMIT,
) {
    private data class State(
        val day: String = "",
        val count: Int = 0,
        val flightMillis: Long = 0,
        val runsSinceAd: Int = 0,
        val lastShownMillis: Long = -1L,
        val lastRewardedMillis: Long = -1L,
    )

    private var state = parse(storage.getString(StorageKeys.INTERSTITIAL_PACING))

    private fun parse(raw: String?): State {
        val fields = raw?.split('|') ?: return State()
        if (fields.size != 3 && fields.size != 6) return State()
        val count = fields[1].toIntOrNull()?.takeIf { it >= 0 } ?: return State()
        val millis = fields[2].toLongOrNull()?.takeIf { it >= 0 } ?: return State()
        val runs = if (fields.size == 6) fields[3].toIntOrNull()?.takeIf { it >= 0 } ?: 0 else 0
        val lastShown = if (fields.size == 6) fields[4].toLongOrNull() ?: -1L else -1L
        val lastRewarded = if (fields.size == 6) fields[5].toLongOrNull() ?: -1L else -1L
        return State(
            day = fields[0],
            count = count.coerceAtMost(dailyLimit),
            flightMillis = millis.coerceAtMost(intervalMs),
            runsSinceAd = runs.coerceAtMost(minRuns),
            lastShownMillis = lastShown,
            lastRewardedMillis = lastRewarded,
        )
    }

    val shownToday: Int get() = if (state.day == clock.today().key()) state.count else 0

    fun onRunFinished(flightSeconds: Double) {
        val addedMillis = if (flightSeconds.isFinite() && flightSeconds > 0.0) {
            (flightSeconds.coerceAtMost(intervalMs / 1000.0) * 1000).toLong()
        } else 0L
        state = state.copy(
            flightMillis = (state.flightMillis + addedMillis).coerceAtMost(intervalMs),
            runsSinceAd = (state.runsSinceAd + 1).coerceAtMost(minRuns),
        )
        save()
    }

    fun canShow(adReady: Boolean, adFree: Boolean): Boolean {
        if (!adReady || adFree || shownToday >= dailyLimit) return false
        val thresholdMet = state.flightMillis >= intervalMs || state.runsSinceAd >= minRuns
        if (!thresholdMet) return false
        val now = clock.nowMillis()
        if (state.lastShownMillis >= 0L && (now - state.lastShownMillis) in 0L until cooldownMs) return false
        if (state.lastRewardedMillis >= 0L && (now - state.lastRewardedMillis) in 0L until cooldownMs) return false
        return true
    }

    /** Call only after the SDK confirms that an interstitial appeared on screen. */
    fun markShown() {
        if (shownToday >= dailyLimit) return
        state = state.copy(
            day = clock.today().key(),
            count = shownToday + 1,
            flightMillis = 0L,
            runsSinceAd = 0,
            lastShownMillis = clock.nowMillis().coerceAtLeast(0L),
        )
        save()
    }

    /**
     * Call whenever a rewarded ad was shown/earned so no interstitial fires immediately after it.
     * Resets accumulated pacing counters and starts a full [cooldownMs] window.
     */
    fun markRewardedShown() {
        state = state.copy(
            flightMillis = 0L,
            runsSinceAd = 0,
            lastRewardedMillis = clock.nowMillis().coerceAtLeast(0L),
        )
        save()
    }

    private fun save() {
        storage.putString(
            StorageKeys.INTERSTITIAL_PACING,
            "${state.day}|${state.count}|${state.flightMillis}|${state.runsSinceAd}|${state.lastShownMillis}|${state.lastRewardedMillis}",
        )
    }

    companion object {
        const val INTERVAL_MS = 90_000L
        const val MIN_RUNS = 3
        const val COOLDOWN_MS = 90_000L
        const val DAILY_LIMIT = 8
    }
}
