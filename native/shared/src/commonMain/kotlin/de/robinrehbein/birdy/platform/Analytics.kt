package de.robinrehbein.birdy.platform

/**
 * Event names and parameter keys used across the shared game and Android analytics bridge
 * (see `docs/GOAL.md` Phase 1).
 */
object AnalyticsEvents {
    const val TUTORIAL_START = "tutorial_start"
    const val TUTORIAL_COMPLETE = "tutorial_complete"
    const val RUN_START = "run_start"
    const val RUN_END = "run_end"
    const val REVIVE_OFFERED = "revive_offered"
    const val REVIVE_ACCEPTED = "revive_accepted"
    const val REVIVE_DECLINED = "revive_declined"
    const val AD_IMPRESSION = "ad_impression"
    const val IAP_PURCHASE = "iap_purchase"
    const val SHOP_OPEN = "shop_open"
    const val SKIN_UNLOCKED = "skin_unlocked"
    const val SHARE_SCORE = "share_score"
    const val REVIEW_REQUESTED = "review_requested"
}

/**
 * Platform telemetry & non-fatal crash reporting interface. Implemented by [BirdyAnalytics] on
 * Android (Firebase Analytics/Crashlytics when configured, structured Logcat fallback otherwise)
 * and [NoOpAnalytics] on desktop/tests.
 */
interface Analytics {
    fun logEvent(name: String, params: Map<String, Any?> = emptyMap())
    fun setUserProperty(name: String, value: String?) = Unit
    fun recordNonFatal(message: String, throwable: Throwable? = null) = Unit

    fun logTutorialStart() = logEvent(AnalyticsEvents.TUTORIAL_START)
    fun logTutorialComplete() = logEvent(AnalyticsEvents.TUTORIAL_COMPLETE)
    fun logRunStart() = logEvent(AnalyticsEvents.RUN_START)

    fun logRunEnd(score: Int, durationSec: Int, zone: Int, deathCause: String?) = logEvent(
        AnalyticsEvents.RUN_END,
        buildMap {
            put("score", score)
            put("duration_sec", durationSec)
            put("zone", zone)
            if (deathCause != null) put("death_cause", deathCause)
        },
    )

    fun logReviveOffered(payType: String) = logEvent(
        AnalyticsEvents.REVIVE_OFFERED,
        mapOf("pay_type" to payType),
    )

    fun logReviveAccepted(payType: String) = logEvent(
        AnalyticsEvents.REVIVE_ACCEPTED,
        mapOf("pay_type" to payType),
    )

    fun logReviveDeclined(reason: String) = logEvent(
        AnalyticsEvents.REVIVE_DECLINED,
        mapOf("reason" to reason),
    )

    fun logAdImpression(adType: String, placement: String) = logEvent(
        AnalyticsEvents.AD_IMPRESSION,
        mapOf("ad_type" to adType, "placement" to placement),
    )

    fun logIapPurchase(productId: String) = logEvent(
        AnalyticsEvents.IAP_PURCHASE,
        mapOf("product_id" to productId),
    )

    fun logShopOpen() = logEvent(AnalyticsEvents.SHOP_OPEN)

    fun logSkinUnlocked(skinId: String, source: String) = logEvent(
        AnalyticsEvents.SKIN_UNLOCKED,
        mapOf("skin_id" to skinId, "source" to source),
    )

    fun logShareScore(score: Int, newBest: Boolean) = logEvent(
        AnalyticsEvents.SHARE_SCORE,
        mapOf("score" to score, "new_best" to newBest),
    )

    fun logReviewRequested(newBestCount: Int) = logEvent(
        AnalyticsEvents.REVIEW_REQUESTED,
        mapOf("new_best_count" to newBestCount),
    )
}

object NoOpAnalytics : Analytics {
    override fun logEvent(name: String, params: Map<String, Any?>) = Unit
}
