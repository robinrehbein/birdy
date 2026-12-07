package de.robinrehbein.birdy.platform.ads

import de.robinrehbein.birdy.platform.FakeClock
import de.robinrehbein.birdy.platform.LocalDay
import de.robinrehbein.birdy.platform.MemoryKeyValueStore
import de.robinrehbein.birdy.platform.StorageKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InterstitialPacingTest {
    @Test
    fun waitsFor90SecondsOfCompletedFlightTimeOrThreeRuns() {
        val pacing = InterstitialPacing(MemoryKeyValueStore(), FakeClock(millis = 1_000_000L))
        pacing.onRunFinished(89.0)
        assertFalse(pacing.canShow(adReady = true, adFree = false))
        pacing.onRunFinished(1.0)
        assertTrue(pacing.canShow(adReady = true, adFree = false))
        pacing.markShown()
        assertFalse(pacing.canShow(adReady = true, adFree = false))
    }

    @Test
    fun threeShortRunsAlsoTriggerInterstitialWhenCooldownSatisfied() {
        val clock = FakeClock(millis = 1_000_000L)
        val pacing = InterstitialPacing(MemoryKeyValueStore(), clock)
        pacing.onRunFinished(10.0)
        assertFalse(pacing.canShow(adReady = true, adFree = false))
        pacing.onRunFinished(10.0)
        assertFalse(pacing.canShow(adReady = true, adFree = false))
        pacing.onRunFinished(10.0)
        assertTrue(pacing.canShow(adReady = true, adFree = false))
    }

    @Test
    fun enforces90SecondCooldownBetweenShownInterstitials() {
        val clock = FakeClock(millis = 1_000_000L)
        val pacing = InterstitialPacing(MemoryKeyValueStore(), clock)
        pacing.onRunFinished(95.0)
        assertTrue(pacing.canShow(adReady = true, adFree = false))
        pacing.markShown()

        // Even with 3 runs or 95s flight time, cooldown blocks until 90_000ms wall-clock passes.
        pacing.onRunFinished(95.0)
        assertFalse(pacing.canShow(adReady = true, adFree = false))
        clock.millis += 89_999L
        assertFalse(pacing.canShow(adReady = true, adFree = false))
        clock.millis += 1L
        assertTrue(pacing.canShow(adReady = true, adFree = false))
    }

    @Test
    fun skipsRightAfterARewardedAd() {
        val clock = FakeClock(millis = 1_000_000L)
        val pacing = InterstitialPacing(MemoryKeyValueStore(), clock)
        pacing.onRunFinished(120.0)
        assertTrue(pacing.canShow(adReady = true, adFree = false))

        pacing.markRewardedShown()
        assertFalse(pacing.canShow(adReady = true, adFree = false))

        // Even after a quick run immediately following the rewarded ad, cooldown blocks.
        pacing.onRunFinished(120.0)
        assertFalse(pacing.canShow(adReady = true, adFree = false))

        // Once 90s cooldown + new run requirement are met, interstitials resume.
        clock.millis += 90_000L
        assertTrue(pacing.canShow(adReady = true, adFree = false))
    }

    @Test
    fun requiresAnAvailableAdAndRespectsPermanentAdFreePurchase() {
        val pacing = InterstitialPacing(MemoryKeyValueStore(), FakeClock(millis = 1_000_000L))
        pacing.onRunFinished(120.0)
        assertFalse(pacing.canShow(adReady = false, adFree = false))
        assertFalse(pacing.canShow(adReady = true, adFree = true))
        assertTrue(pacing.canShow(adReady = true, adFree = false))
    }

    @Test
    fun capsAtEightPerLocalDayAndResetsTheCountTomorrow() {
        val clock = FakeClock(millis = 1_000_000L, day = LocalDay(2026, 9, 29))
        val store = MemoryKeyValueStore()
        val pacing = InterstitialPacing(store, clock)
        repeat(8) {
            pacing.onRunFinished(120.0)
            assertTrue(pacing.canShow(adReady = true, adFree = false))
            pacing.markShown()
            clock.millis += InterstitialPacing.COOLDOWN_MS
        }
        assertEquals(8, pacing.shownToday)
        pacing.onRunFinished(120.0)
        assertFalse(pacing.canShow(adReady = true, adFree = false))

        clock.day = LocalDay(2026, 9, 30)
        assertTrue(pacing.canShow(adReady = true, adFree = false))
        assertEquals(8, InterstitialPacing(store, FakeClock(day = LocalDay(2026, 9, 29))).shownToday)
    }

    @Test
    fun supportsConfigurableThresholdsAndLegacyThreeFieldPersistence() {
        val store = MemoryKeyValueStore(mapOf(StorageKeys.INTERSTITIAL_PACING to "2026-9-29|2|90000"))
        val clock = FakeClock(millis = 500_000L, day = LocalDay(2026, 9, 29))
        val restored = InterstitialPacing(store, clock, intervalMs = 45_000L, minRuns = 2, cooldownMs = 30_000L, dailyLimit = 5)
        assertEquals(2, restored.shownToday)
        assertTrue(restored.canShow(adReady = true, adFree = false))
        restored.markShown()
        assertEquals(3, restored.shownToday)
    }

    @Test
    fun persistsProgressAcrossRestartsWithoutCountingUnshownAds() {
        val store = MemoryKeyValueStore()
        val clock = FakeClock(millis = 1_000_000L, day = LocalDay(2026, 9, 29))
        InterstitialPacing(store, clock).onRunFinished(100.0)
        val restored = InterstitialPacing(store, clock)
        assertTrue(restored.canShow(adReady = true, adFree = false))
        assertEquals(0, restored.shownToday)
        restored.markShown()
        assertEquals(1, InterstitialPacing(store, clock).shownToday)
    }
}
