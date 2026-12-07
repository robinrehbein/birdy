package de.robinrehbein.birdy.platform.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BirdyAnalyticsTest {
    @Test
    fun fallsBackCleanlyToStructuredLoggerWhenFirebaseIsAbsent() {
        val logs = ArrayList<Triple<String, String, String>>()
        val analytics = BirdyAnalytics(context = null) { level, tag, msg, _ ->
            logs += Triple(level, tag, msg)
        }
        assertFalse(analytics.isFirebaseActive)

        analytics.logTutorialStart()
        analytics.logTutorialComplete()
        analytics.logRunStart()
        analytics.logRunEnd(score = 18, durationSec = 42, zone = 2, deathCause = "pipe-top")
        analytics.logReviveOffered("ad")
        analytics.logReviveAccepted("ad")
        analytics.logReviveDeclined("user")
        analytics.logAdImpression("rewarded", "revive")
        analytics.logIapPurchase("birdy_starter_pack")
        analytics.logShopOpen()
        analytics.logSkinUnlocked("gold", "starter_pack")
        analytics.logShareScore(18, newBest = true)
        analytics.logReviewRequested(2)
        analytics.recordNonFatal("test non-fatal", RuntimeException("boom"))

        assertEquals(14, logs.size)
        assertTrue(logs.any { it.third.startsWith("run_end") && "score=18" in it.third && "death_cause=pipe-top" in it.third })
        assertTrue(logs.any { it.third.startsWith("iap_purchase") && "product_id=birdy_starter_pack" in it.third })
        assertTrue(logs.any { it.first == "W" && "non_fatal: test non-fatal" in it.third })
    }
}
