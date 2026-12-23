package de.robinrehbein.birdy.meta

import de.robinrehbein.birdy.platform.Clock
import de.robinrehbein.birdy.platform.KeyValueStore
import de.robinrehbein.birdy.platform.LocalDay
import de.robinrehbein.birdy.platform.StorageKeys
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Competitive weekly league tiers from entry to top division. */
enum class LeagueTier(
    val id: String,
    val title: LocalizedText,
    val colorHex: Int,
    val promotionSlots: Int,
    val demotionSlots: Int,
    val baseRivalScore: Int,
    val rivalSpread: Int,
    val rewardTop1: Int,
    val rewardTop3: Int,
    val rewardStay: Int,
) {
    Bronze("bronze", LocalizedText("Bronze", "Bronze"), 0xcd7f32, promotionSlots = 3, demotionSlots = 0, baseRivalScore = 10, rivalSpread = 12, rewardTop1 = 100, rewardTop3 = 60, rewardStay = 25),
    Silver("silver", LocalizedText("Silber", "Silver"), 0xc0c0c0, promotionSlots = 3, demotionSlots = 2, baseRivalScore = 28, rivalSpread = 20, rewardTop1 = 200, rewardTop3 = 120, rewardStay = 50),
    Gold("gold", LocalizedText("Gold", "Gold"), 0xffd400, promotionSlots = 3, demotionSlots = 2, baseRivalScore = 52, rivalSpread = 28, rewardTop1 = 350, rewardTop3 = 200, rewardStay = 80),
    Diamond("diamond", LocalizedText("Diamant", "Diamond"), 0x4ab8ff, promotionSlots = 2, demotionSlots = 2, baseRivalScore = 88, rivalSpread = 38, rewardTop1 = 600, rewardTop3 = 350, rewardStay = 130),
    Master("master", LocalizedText("Meister", "Master"), 0x8f63d6, promotionSlots = 0, demotionSlots = 2, baseRivalScore = 135, rivalSpread = 55, rewardTop1 = 1000, rewardTop3 = 600, rewardStay = 200);

    fun promoted(): LeagueTier = entries.getOrElse(ordinal + 1) { this }
    fun demoted(): LeagueTier = entries.getOrElse(ordinal - 1) { this }
}

@Serializable
data class PendingLeagueReward(
    val weekKey: String,
    val finalRank: Int,
    val previousTier: LeagueTier,
    val nextTier: LeagueTier,
    val coins: Int,
)

@Serializable
data class LeagueState(
    val weekKey: String = "",
    val tier: LeagueTier = LeagueTier.Bronze,
    val weeklyBest: Int = 0,
    val pendingReward: PendingLeagueReward? = null,
)

data class LeagueEntry(
    val id: String,
    val name: String,
    val score: Int,
    val isPlayer: Boolean,
)

data class LeagueStanding(
    val weekKey: String,
    val tier: LeagueTier,
    val entries: List<LeagueEntry>,
    val playerRank: Int,
    val playerScore: Int,
    val daysLeft: Int,
    val pendingReward: PendingLeagueReward?,
) {
    val groupSize: Int get() = entries.size
    val inPromotionZone: Boolean get() = tier.promotionSlots > 0 && playerRank <= tier.promotionSlots
    val inDemotionZone: Boolean get() = tier.demotionSlots > 0 && playerRank > groupSize - tier.demotionSlots
}

/**
 * Pure-Kotlin ISO-8601 week helpers (Monday-start weeks) using Howard Hinnant's civil calendar
 * algorithm so weekly resets are deterministic across Android, Desktop, and iOS.
 */
object LeagueWeek {
    fun weekKey(day: LocalDay): String {
        val days = daysFromCivil(day.year, day.month, day.day)
        val isoDow = isoDayOfWeek(days) // 1 = Mon .. 7 = Sun
        val thursdayDays = days + (4 - isoDow)
        val (isoYear, _, _) = civilFromDays(thursdayDays)
        // Monday of ISO week 1 is the Monday on or before Jan 4.
        val week1Monday = daysFromCivil(isoYear, 1, 4) - (isoDayOfWeek(daysFromCivil(isoYear, 1, 4)) - 1)
        val mondayDays = days - (isoDow - 1)
        val week = ((mondayDays - week1Monday) / 7) + 1
        val ww = week.toString().padStart(2, '0')
        return "$isoYear-W$ww"
    }

    /** Days remaining in the current ISO week including today (7 on Monday .. 1 on Sunday). */
    fun daysLeft(day: LocalDay): Int {
        val isoDow = isoDayOfWeek(daysFromCivil(day.year, day.month, day.day))
        return 8 - isoDow
    }

    private fun isoDayOfWeek(daysSinceEpoch: Int): Int {
        // 1970-01-01 (day 0) was Thursday (4).
        val zeroBased = ((daysSinceEpoch + 3) % 7 + 7) % 7
        return zeroBased + 1
    }

    private fun daysFromCivil(year: Int, month: Int, day: Int): Int {
        val y = year - if (month <= 2) 1 else 0
        val era = if (y >= 0) y / 400 else (y - 399) / 400
        val yoe = y - era * 400
        val m = month + if (month > 2) -3 else 9
        val doy = (153 * m + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    private fun civilFromDays(z0: Int): Triple<Int, Int, Int> {
        val z = z0 + 719468
        val era = if (z >= 0) z / 146097 else (z - 146096) / 146097
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = mp + if (mp < 10) 3 else -9
        return Triple(y + if (m <= 2) 1 else 0, m, d)
    }
}

/**
 * Deterministic Weekly League controller backed by [KeyValueStore] (`birdy-league-state`).
 * Generates 9 consistent rivals per `(weekKey, tier)`, tracks the player's weekly best score,
 * evaluates promotion/demotion on week rollover, and stores claimable coin rewards.
 */
class WeeklyLeague(
    private val storage: KeyValueStore,
    private val clock: Clock,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private var state: LeagueState = load()

    private fun load(): LeagueState {
        val raw = storage.getString(StorageKeys.LEAGUE_STATE) ?: return LeagueState(weekKey = currentWeek())
        return runCatching { json.decodeFromString<LeagueState>(raw) }
            .getOrDefault(LeagueState(weekKey = currentWeek()))
            .let { if (it.weekKey.isEmpty()) it.copy(weekKey = currentWeek()) else it }
    }

    private fun save(next: LeagueState) {
        state = next
        storage.putString(StorageKeys.LEAGUE_STATE, json.encodeToString(next))
    }

    private fun currentWeek(): String = LeagueWeek.weekKey(clock.today())

    /** Ensures any completed prior week is evaluated into [LeagueState.pendingReward] and rolled over. */
    fun syncWeek(): LeagueState {
        val nowWeek = currentWeek()
        if (state.weekKey == nowWeek) return state
        if (state.weekKey > nowWeek) {
            // The clock went back, no week ended. One week (time zone change around Monday midnight):
            // keep going until the calendar catches up. More (the clock was wrong): adopt the real week.
            if (state.weekKey != LeagueWeek.weekKey(clock.today().plusDays(7))) save(state.copy(weekKey = nowWeek))
            return state
        }
        val finishedWeek = state.weekKey
        val finishedTier = state.tier
        val finishedScore = state.weeklyBest
        val entries = buildEntries(finishedWeek, finishedTier, finishedScore)
        val rank = entries.indexOfFirst { it.isPlayer } + 1
        val size = entries.size

        val nextTier = when {
            finishedScore <= 0 && finishedTier.demotionSlots > 0 -> finishedTier.demoted()
            finishedTier.promotionSlots > 0 && rank <= finishedTier.promotionSlots -> finishedTier.promoted()
            finishedTier.demotionSlots > 0 && rank > size - finishedTier.demotionSlots -> finishedTier.demoted()
            else -> finishedTier
        }
        val coins = rewardCoins(finishedTier, rank, finishedScore, size)
        val pending = if (finishedScore > 0 || coins > 0 || nextTier != finishedTier) {
            PendingLeagueReward(
                weekKey = finishedWeek,
                finalRank = rank,
                previousTier = finishedTier,
                nextTier = nextTier,
                // An unclaimed older reward is paid out together with this one.
                coins = coins + (state.pendingReward?.coins ?: 0),
            )
        } else null

        val rolled = LeagueState(
            weekKey = nowWeek,
            tier = nextTier,
            weeklyBest = 0,
            pendingReward = pending ?: state.pendingReward,
        )
        save(rolled)
        return rolled
    }

    fun standing(): LeagueStanding {
        val s = syncWeek()
        val entries = buildEntries(s.weekKey, s.tier, s.weeklyBest)
        val rank = entries.indexOfFirst { it.isPlayer } + 1
        return LeagueStanding(
            weekKey = s.weekKey,
            tier = s.tier,
            entries = entries,
            playerRank = rank,
            playerScore = s.weeklyBest,
            daysLeft = LeagueWeek.daysLeft(clock.today()),
            pendingReward = s.pendingReward,
        )
    }

    fun recordScore(score: Int): LeagueStanding {
        val s = syncWeek()
        if (score > s.weeklyBest) {
            save(s.copy(weeklyBest = score))
        }
        return standing()
    }

    /** The running week for a run that is stored unfinished; stored itself, so [recordRecovered] finds it open. */
    fun openWeek(): String {
        val s = syncWeek()
        if (storage.getString(StorageKeys.LEAGUE_STATE) == null) save(s) // nothing recorded yet
        return s.weekKey
    }

    /**
     * Records a run recovered at launch in [week], its [openWeek]. Call before
     * [standing] closes that week; a week that is already closed gets nothing.
     */
    fun recordRecovered(score: Int, week: String) {
        if (state.weekKey == week && score > state.weeklyBest) save(state.copy(weeklyBest = score))
    }

    fun claimWeeklyReward(): PendingLeagueReward? {
        val s = syncWeek()
        val reward = s.pendingReward ?: return null
        save(s.copy(pendingReward = null))
        return reward
    }

    private fun rewardCoins(tier: LeagueTier, rank: Int, score: Int, groupSize: Int): Int {
        if (score <= 0) return 0
        if (rank == 1) return tier.rewardTop1
        if (rank <= 3) return tier.rewardTop3
        if (tier.demotionSlots > 0 && rank > groupSize - tier.demotionSlots) return 10
        return tier.rewardStay
    }

    companion object {
        const val RIVAL_COUNT = 9

        private val RIVAL_NAMES = listOf(
            "SkyHopper", "FlapKing", "PixelWing", "CanyonAce", "WindRunner",
            "Sunny99", "FeatherDash", "AeroPip", "CloudSurfer", "NeonBeak",
            "TurboSwift", "BreezeBot", "StarGlide", "MintFalcon", "CoralJet",
            "PeacockPro", "GoldCrest", "NightOwl", "SnowyDrift", "CactusHop",
            "RainbowZip", "MagnetFly", "TukanAce", "RobinFlash",
        )

        fun buildEntries(weekKey: String, tier: LeagueTier, playerScore: Int): List<LeagueEntry> {
            val rivals = generateRivals(weekKey, tier)
            val player = LeagueEntry(id = "player", name = "Du", score = playerScore.coerceAtLeast(0), isPlayer = true)
            // Sort descending by score; player wins ties on equal score only if > 0, else rivals first.
            return (rivals + player).sortedWith(
                compareByDescending<LeagueEntry> { it.score }
                    .thenBy { if (it.isPlayer && it.score > 0) 0 else 1 }
                    .thenBy { it.name },
            )
        }

        fun generateRivals(weekKey: String, tier: LeagueTier): List<LeagueEntry> {
            var seed = deterministicHash("$weekKey:${tier.id}")
            fun nextInt(bound: Int): Int {
                seed = (seed * 6364136223846793005L + 1442695040888963407L)
                val positive = ((seed ushr 16) and 0x7FFFFFFFL).toInt()
                return positive % bound
            }

            val pool = RIVAL_NAMES.toMutableList()
            val pickedNames = ArrayList<String>(RIVAL_COUNT)
            repeat(RIVAL_COUNT) {
                val idx = nextInt(pool.size)
                pickedNames += pool.removeAt(idx)
            }

            val usedScores = HashSet<Int>()
            return pickedNames.mapIndexed { idx, name ->
                // Distribute rivals evenly from below baseRivalScore up to base + spread.
                val band = ((idx + 0.5) / RIVAL_COUNT)
                val jitter = nextInt(7) - 3
                var score = (tier.baseRivalScore - tier.rivalSpread * 0.4 + band * tier.rivalSpread + jitter)
                    .toInt()
                    .coerceAtLeast(2)
                while (score in usedScores) score += 1
                usedScores += score
                LeagueEntry(id = "rival_$idx", name = name, score = score, isPlayer = false)
            }
        }

        private fun deterministicHash(s: String): Long {
            var h = -3750763034362895579L // FNV-1a 64-bit offset
            for (c in s) {
                h = h xor c.code.toLong()
                h *= 1099511628211L
            }
            return h
        }
    }
}
