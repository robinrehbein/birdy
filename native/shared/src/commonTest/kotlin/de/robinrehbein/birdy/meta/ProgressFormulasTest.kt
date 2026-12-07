package de.robinrehbein.birdy.meta

import de.robinrehbein.birdy.Golden
import de.robinrehbein.birdy.platform.FakeClock
import de.robinrehbein.birdy.platform.LocalDay
import de.robinrehbein.birdy.platform.MemoryKeyValueStore
import de.robinrehbein.birdy.platform.StorageKeys
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class ProgressFormulasTest {
    private val golden = Golden.json("meta-progress-formulas.json").jsonObject

    @Test
    fun giftAmountsByStreak() {
        val table = golden["gift"]!!.jsonObject["amountsByStreak"]!!.jsonObject
        val repo = LocalProgressRepository(MemoryKeyValueStore(), FakeClock())
        for ((streak, expected) in table) {
            assertEquals(expected.jsonPrimitive.int, repo.giftAmount(streak.toInt()), "streak $streak")
        }
    }

    @Test
    fun achievementsTableMatchesDeclarationOrder() {
        val table = golden["achievements"]!!.jsonObject["table"]!!.jsonArray
        assertEquals(21, Achievements.ALL.size)
        assertEquals(table.size, Achievements.ALL.size)
        table.forEachIndexed { i, el ->
            val o = el.jsonObject
            val a = Achievements.ALL[i]
            assertEquals(o["id"]!!.jsonPrimitive.content, a.id)
            assertEquals(o["stat"]!!.jsonPrimitive.content, a.stat)
            assertEquals(o["goal"]!!.jsonPrimitive.int, a.goal)
            assertEquals(o["reward"]!!.jsonPrimitive.int, a.reward)
        }
    }

    @Test
    fun rareSkinLinksMatch() {
        val links = golden["achievements"]!!.jsonObject["rareSkinLinks"]!!.jsonObject
        for ((achId, skinId) in links) {
            val a = Achievements.ALL.first { it.id == achId }
            assertEquals(skinId.jsonPrimitive.content, a.skin, achId)
        }
        assertEquals(7, Achievements.ALL.count { it.skin != null })
    }

    @Test
    fun upgradesTableAndPriceFormula() {
        val table = golden["upgrades"]!!.jsonObject["table"]!!.jsonArray
        assertEquals(table.size + 1, Catalog.upgrades.size)
        table.forEachIndexed { i, el ->
            assertEquals(el.jsonObject["id"]!!.jsonPrimitive.content, Catalog.upgrades[i].id)
        }
        assertEquals("coins", Catalog.upgrades.last().id)
        val repo = LocalProgressRepository(MemoryKeyValueStore(), FakeClock())
        assertEquals(300, repo.upgradePrice("star"))
        assertEquals(0, repo.level("star"))

        val richRepo = LocalProgressRepository(MemoryKeyValueStore(mapOf(StorageKeys.PROGRESS to """{"coins":50000}""")), FakeClock())
        repeat(Catalog.UPGRADE_MAX) { step ->
            assertEquals(true, richRepo.buyUpgrade("coins"), "buy coins level ${step + 1}")
        }
        assertEquals(Catalog.UPGRADE_MAX, richRepo.level("coins"))
        assertEquals(null, richRepo.upgradePrice("coins"))
        assertEquals(false, richRepo.buyUpgrade("coins"))
        assertEquals(2.0, Catalog.coinMultiplier(richRepo.level("coins")))

        val beforeCoins = richRepo.data.value.coins
        val res = richRepo.finishRun(RunStats(score = 10, coins = 15))
        val bonusFromRewards = res.completed.sumOf { it.reward } + res.achievements.sumOf { it.reward }
        assertEquals(beforeCoins + 30 + bonusFromRewards, richRepo.data.value.coins)
    }

    @Test
    fun rewardedAdsAndStylePassConstants() {
        val store = MemoryKeyValueStore()
        val clock = FakeClock(day = LocalDay(2026, 1, 1))
        val repo = LocalProgressRepository(store, clock)
        assertEquals(3, repo.rewardedAdsLeft)
        assertEquals(30, repo.grantRewardedCoins())
        assertEquals(2, repo.rewardedAdsLeft)
        assertEquals(30, repo.grantRewardedCoins())
        assertEquals(30, repo.grantRewardedCoins())
        assertEquals(0, repo.rewardedAdsLeft)
        assertEquals(0, repo.grantRewardedCoins())

        // grantStylePass shares the same 3/day pool and is now exhausted.
        assertEquals(false, repo.grantStylePass())
    }

    @Test
    fun stylePassMinutesLeftCeilsUp() {
        val store = MemoryKeyValueStore()
        val clock = FakeClock(day = LocalDay(2026, 1, 1))
        val repo = LocalProgressRepository(store, clock)
        assertEquals(true, repo.grantStylePass())
        assertEquals(60, repo.stylePassMinutesLeft)
        clock.millis += 59 * 60_000L + 1 // 59 min 1 ms elapsed -> 1 ms left in the last minute
        assertEquals(1, repo.stylePassMinutesLeft)
        clock.millis += 60_000L
        assertEquals(0, repo.stylePassMinutesLeft)
    }
}
