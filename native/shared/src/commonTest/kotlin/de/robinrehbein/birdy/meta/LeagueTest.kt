package de.robinrehbein.birdy.meta

import de.robinrehbein.birdy.platform.FakeClock
import de.robinrehbein.birdy.platform.LocalDay
import de.robinrehbein.birdy.platform.MemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LeagueTest {
    @Test
    fun isoWeekKeysAndDaysLeftAreDeterministicAcrossWeekBoundaries() {
        // 2026-09-28 is a Monday, 2026-10-04 is Sunday of the same ISO week.
        val mon = LocalDay(2026, 9, 28)
        val sun = LocalDay(2026, 10, 4)
        val nextMon = LocalDay(2026, 10, 5)
        assertEquals(LeagueWeek.weekKey(mon), LeagueWeek.weekKey(sun))
        assertNotEquals(LeagueWeek.weekKey(sun), LeagueWeek.weekKey(nextMon))
        assertEquals(7, LeagueWeek.daysLeft(mon))
        assertEquals(1, LeagueWeek.daysLeft(sun))

        // ISO year boundary: 2026-01-01 is Thursday -> 2026-W01; 2024-12-30 is Monday -> 2025-W01.
        assertEquals("2026-W01", LeagueWeek.weekKey(LocalDay(2026, 1, 1)))
        assertEquals("2025-W01", LeagueWeek.weekKey(LocalDay(2024, 12, 30)))
    }

    @Test
    fun rivalGenerationIsDeterministicPerWeekAndTierAndScalesWithTier() {
        val bronze1 = WeeklyLeague.generateRivals("2026-W40", LeagueTier.Bronze)
        val bronze2 = WeeklyLeague.generateRivals("2026-W40", LeagueTier.Bronze)
        assertEquals(bronze1, bronze2)
        assertEquals(WeeklyLeague.RIVAL_COUNT, bronze1.size)

        val master = WeeklyLeague.generateRivals("2026-W40", LeagueTier.Master)
        assertTrue(master.maxOf { it.score } > bronze1.maxOf { it.score })
    }

    @Test
    fun promotesOnTopPlacementsAndGrantsClaimableWeeklyReward() {
        val store = MemoryKeyValueStore()
        val clock = FakeClock(day = LocalDay(2026, 9, 28)) // week 1
        val league = WeeklyLeague(store, clock)

        val s0 = league.standing()
        assertEquals(LeagueTier.Bronze, s0.tier)
        assertEquals(10, s0.groupSize)
        assertNull(s0.pendingReward)

        // Score higher than all Bronze rivals -> rank 1 (promotion zone).
        val s1 = league.recordScore(999)
        assertEquals(1, s1.playerRank)
        assertTrue(s1.inPromotionZone)
        assertFalse(s1.inDemotionZone)

        // Advance to next week -> Bronze -> Silver, pending reward top 1 = 100 coins.
        clock.day = LocalDay(2026, 10, 5)
        val reloaded = WeeklyLeague(store, clock)
        val s2 = reloaded.standing()
        assertEquals(LeagueTier.Silver, s2.tier)
        assertEquals(0, s2.playerScore)
        val pending = s2.pendingReward!!
        assertEquals(1, pending.finalRank)
        assertEquals(LeagueTier.Bronze, pending.previousTier)
        assertEquals(LeagueTier.Silver, pending.nextTier)
        assertEquals(LeagueTier.Bronze.rewardTop1, pending.coins)

        // Claim reward once; second claim returns null.
        assertEquals(pending, reloaded.claimWeeklyReward())
        assertNull(reloaded.claimWeeklyReward())
        assertNull(WeeklyLeague(store, clock).standing().pendingReward)
    }

    @Test
    fun demotesInBottomSlotsAboveBronzeAndCapsAtMaster() {
        val store = MemoryKeyValueStore()
        val clock = FakeClock(day = LocalDay(2026, 9, 28))
        val league = WeeklyLeague(store, clock)

        // Promote Bronze -> Silver -> Gold -> Diamond -> Master across weeks.
        var dayOffset = 0
        for (expectedTier in listOf(LeagueTier.Silver, LeagueTier.Gold, LeagueTier.Diamond, LeagueTier.Master)) {
            league.recordScore(10_000)
            dayOffset += 7
            clock.day = LocalDay(2026, 10, 5 + dayOffset - 7)
            // Use explicit non-overflowing Monday jumps via LocalDay arithmetic:
            val month = 10 + (dayOffset / 28)
            val day = 1 + ((dayOffset - 1) % 28)
            clock.day = LocalDay(2026, month, day)
            assertEquals(expectedTier, league.standing().tier)
            league.claimWeeklyReward()
        }

        // At Master, scoring 10_000 stays at Master (no tier above Master).
        league.recordScore(10_000)
        clock.day = LocalDay(2026, 12, 7)
        assertEquals(LeagueTier.Master, league.standing().tier)
        league.claimWeeklyReward()

        // Zero / low score at Master demotes back to Diamond.
        league.recordScore(1)
        assertTrue(league.standing().inDemotionZone)
        clock.day = LocalDay(2026, 12, 14)
        val afterDemote = league.standing()
        assertEquals(LeagueTier.Diamond, afterDemote.tier)
        assertEquals(LeagueTier.Master, afterDemote.pendingReward?.previousTier)
        assertEquals(LeagueTier.Diamond, afterDemote.pendingReward?.nextTier)
    }

    @Test
    fun unclaimedRewardIsNotLostWhenTheNextWeekEnds() {
        val store = MemoryKeyValueStore()
        val clock = FakeClock(day = LocalDay(2026, 9, 28))
        val league = WeeklyLeague(store, clock)
        league.recordScore(999)
        clock.day = LocalDay(2026, 10, 5)
        league.recordScore(999) // Silver now; the Bronze reward stays unclaimed
        clock.day = LocalDay(2026, 10, 12)
        val pending = league.standing().pendingReward!!
        assertEquals(LeagueTier.Silver, pending.previousTier)
        assertEquals(LeagueTier.Bronze.rewardTop1 + LeagueTier.Silver.rewardTop1, pending.coins)
    }

    @Test
    fun travellingWestAcrossMondayMidnightDoesNotEndTheWeek() {
        val store = MemoryKeyValueStore()
        val clock = FakeClock(day = LocalDay(2026, 9, 28))
        val league = WeeklyLeague(store, clock)
        league.recordScore(999)
        clock.day = LocalDay(2026, 10, 5) // Monday: Silver
        league.claimWeeklyReward()
        league.recordScore(3)
        clock.day = LocalDay(2026, 10, 4) // back to Sunday
        val sunday = league.standing()
        assertEquals(LeagueTier.Silver, sunday.tier)
        assertEquals(3, sunday.playerScore)
        assertNull(sunday.pendingReward)
        clock.day = LocalDay(2026, 10, 5) // Monday again
        val monday = league.standing()
        assertEquals(LeagueTier.Silver, monday.tier)
        assertEquals(3, monday.playerScore)
        assertNull(monday.pendingReward)
    }

    @Test
    fun aClockThatWasFarAheadDoesNotFreezeOrPayTheLeague() {
        val store = MemoryKeyValueStore()
        val clock = FakeClock(day = LocalDay(2031, 1, 6))
        val league = WeeklyLeague(store, clock)
        league.recordScore(999)
        clock.day = LocalDay(2026, 10, 5)
        val fixed = league.standing()
        assertEquals("2026-W41", fixed.weekKey)
        assertEquals(LeagueTier.Bronze, fixed.tier)
        assertEquals(999, fixed.playerScore)
        assertNull(fixed.pendingReward)
        clock.day = LocalDay(2026, 10, 12)
        assertEquals(LeagueTier.Silver, league.standing().tier)
    }
}
