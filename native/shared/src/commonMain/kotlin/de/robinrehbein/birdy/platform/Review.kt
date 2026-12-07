package de.robinrehbein.birdy.platform

/**
 * Platform in-app review prompt (Google Play In-App Review on Android, no-op elsewhere).
 */
interface Review {
    fun requestReview(onComplete: (requested: Boolean) -> Unit = {})
}

object NoOpReview : Review {
    override fun requestReview(onComplete: (requested: Boolean) -> Unit) = onComplete(false)
}

/**
 * Deterministic gating for Play In-App Review prompts: triggers only after at least
 * [minNewBests] (default 2) new high scores with a real score (> 0), and at most once per
 * [cooldownDays] (default 30) days. Persisted in [KeyValueStore].
 */
class ReviewGate(
    private val storage: KeyValueStore,
    private val clock: Clock,
    private val minNewBests: Int = DEFAULT_MIN_NEW_BESTS,
    private val cooldownDays: Int = DEFAULT_COOLDOWN_DAYS,
) {
    private var newBestCount: Int = 0
    private var lastRequestedMillis: Long = -1L

    init {
        val raw = storage.getString(StorageKeys.REVIEW_STATE)
        val parts = raw?.split('|', limit = 2)
        if (parts != null && parts.size == 2) {
            val count = parts[0].toIntOrNull()
            val last = parts[1].toLongOrNull()
            if (count != null && count >= 0) newBestCount = count
            if (last != null && last >= 0L) lastRequestedMillis = last
        }
    }

    val bestCount: Int get() = newBestCount
    val lastRequestedAtMillis: Long get() = lastRequestedMillis

    /** Records a new high score (ignores zero/negative scores). */
    fun onNewBest(score: Int) {
        if (score <= 0) return
        newBestCount += 1
        save()
    }

    /** True once [minNewBests] new records are reached and [cooldownDays] have passed since last prompt. */
    fun shouldRequestReview(): Boolean {
        if (newBestCount < minNewBests) return false
        if (lastRequestedMillis < 0L) return true
        val elapsed = clock.nowMillis() - lastRequestedMillis
        return elapsed >= cooldownDays.toLong() * DAY_MS
    }

    /** Marks a review prompt attempt so the 30-day cooldown starts. */
    fun markRequested() {
        lastRequestedMillis = clock.nowMillis().coerceAtLeast(0L)
        save()
    }

    private fun save() {
        storage.putString(StorageKeys.REVIEW_STATE, "$newBestCount|$lastRequestedMillis")
    }

    companion object {
        const val DEFAULT_MIN_NEW_BESTS = 2
        const val DEFAULT_COOLDOWN_DAYS = 30
        const val DAY_MS = 86_400_000L
    }
}
