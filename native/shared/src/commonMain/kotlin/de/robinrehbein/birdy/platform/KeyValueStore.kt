package de.robinrehbein.birdy.platform

/**
 * Persistent string key-value storage (the native replacement for WebView `localStorage`).
 * Keys keep the JS names (`birdy-progress`, `birdy-muted`, `birdy-lang`, `birdy-quality`,
 * `birdy-fps`) so migrated data lands 1:1. Implementations: SharedPreferences (Android),
 * NSUserDefaults (iOS, later), [MemoryKeyValueStore] (tests, desktop screenshots).
 *
 * Writes must be durable-on-return or queued in order ([putString] returns false only when the
 * platform reports a failure, mirroring `progress.save()`'s boolean).
 */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String): Boolean
    fun remove(key: String)
}

/** Storage keys shared with the legacy JS app (docs/native/spec/platform.md §4.7). */
object StorageKeys {
    const val PROGRESS = "birdy-progress"
    const val LEGACY_BEST = "birdy-best"
    const val MUTED = "birdy-muted"
    const val LANG = "birdy-lang"
    const val QUALITY = "birdy-quality"
    const val FPS = "birdy-fps"
    /** Native-only: "1"/"0" = reduced motion on/off (absent = follow the system). */
    const val REDUCED_MOTION = "birdy-reduced-motion"
    const val INTERSTITIAL_PACING = "birdy-interstitial-pacing"
    /** Native-only: "0" = reminder notifications switched off (absent = on). */
    const val REMINDERS = "birdy-reminders"
    /** Native-only: local hour (0-23) of the last finished run, the player's typical play hour. */
    const val REMINDER_HOUR = "birdy-reminder-hour"
    /** Native-only: "1" once the notification permission prompt was shown. */
    const val REMINDER_ASKED = "birdy-reminder-asked"
    /** Native-only: set once the WebView localStorage import has completed ("1"). */
    const val MIGRATED = "birdy-native-migrated"
    /** Native-only: in-app review gating (`newBestCount|lastRequestedMillis`). */
    const val REVIEW_STATE = "birdy-review-state"
    /** Native-only: weekly league state JSON. */
    const val LEAGUE_STATE = "birdy-league-state"
    /** Native-only: day key of the last claimed rewarded daily bonus box. */
    const val DAILY_BOX_DAY = "birdy-daily-box-day"

    /** Native-only: "1" while a start boost earned with an ad waits for its run. */
    const val START_BOOST = "birdy-start-boost"

    val LEGACY_KEYS = listOf(PROGRESS, LEGACY_BEST, MUTED, LANG, QUALITY, FPS)
}

/** In-memory [KeyValueStore] for tests and headless tools. */
class MemoryKeyValueStore(initial: Map<String, String> = emptyMap()) : KeyValueStore {
    val map = LinkedHashMap(initial)
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String): Boolean { map[key] = value; return true }
    override fun remove(key: String) { map.remove(key) }
}
