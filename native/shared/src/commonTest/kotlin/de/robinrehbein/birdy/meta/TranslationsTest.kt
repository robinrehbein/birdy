package de.robinrehbein.birdy.meta

import de.robinrehbein.birdy.platform.MemoryKeyValueStore
import de.robinrehbein.birdy.platform.StorageKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TranslationsTest {
    private val placeholderRegex = Regex("\\{(\\w+)\\}")
    private val iconRegex = Regex("\\[(\\w+)\\]")

    private val requiredPhase5Keys = listOf(
        "pause", "settings", "language", "zoneProgress", "comboX", "fever",
        "reviveFreeDaily", "reviveCoins", "reviveAd",
        "shareScore", "shareChallenge",
        "leagueTitle", "leagueBronze", "leagueSilver", "leagueGold", "leagueDiamond", "leagueMaster",
        "leaguePromote", "leagueReward", "leagueClaim",
        "starterPackTitle", "starterPackDesc", "startBoostAd", "dailyBoxAd",
        "shopCatBird", "shopCatStyle", "shopCatPower", "shopCatDeals",
        "privacy", "adPrivacy", "adAgeSettings",
        "adAgeTitle", "adAgeBody", "adAgeUnder16", "adAge16Plus", "adAgeLater", "adAgeLaterInfo",
        "privacySummary", "adFrequencyNote",
    )

    @Test
    fun allTenLanguagesExistWithUniqueCodes() {
        assertEquals(10, Lang.entries.size)
        val codes = Lang.entries.map { it.code }.toSet()
        assertEquals(setOf("de", "en", "es", "pt", "fr", "it", "tr", "id", "ja", "ko"), codes)
    }

    @Test
    fun tableCoversAllStringsAndNativeKeysWithExactDeEnParity() {
        val expectedKeys = TableStrings.STRINGS.keys + TableStrings.NATIVE_STRINGS.keys
        assertEquals(expectedKeys, Translations.TABLE.keys, "Translations.TABLE must cover every STRINGS and NATIVE_STRINGS key")
        for (key in requiredPhase5Keys) {
            assertTrue(key in Translations.TABLE, "Missing required Phase 5 key: $key")
        }
        for ((key, entry) in Translations.TABLE) {
            val base = TableStrings.STRINGS[key] ?: TableStrings.NATIVE_STRINGS[key]!!
            assertEquals(base.de, entry.de, "DE mismatch for $key")
            assertEquals(base.en, entry.en, "EN mismatch for $key")
        }
    }

    @Test
    fun allTenLanguagesResolveNonBlankWithConsistentPlaceholdersAndIcons() {
        val storage = MemoryKeyValueStore()
        val strings = TableStrings(storage, "en-US")

        for ((key, entry) in Translations.TABLE) {
            val expectedPlaceholders = placeholderRegex.findAll(entry.en).map { it.groupValues[1] }.toSet()
            for (lang in Lang.entries) {
                strings.setLang(lang)
                val raw = entry.get(lang)
                assertTrue(raw.isNotBlank(), "Blank translation for $lang.$key")

                val actualPlaceholders = placeholderRegex.findAll(raw).map { it.groupValues[1] }.toSet()
                assertEquals(
                    expectedPlaceholders,
                    actualPlaceholders,
                    "Placeholder mismatch for $lang.$key (expected $expectedPlaceholders, got $actualPlaceholders)",
                )

                val icons = iconRegex.findAll(raw).map { it.groupValues[1] }.toList()
                for (icon in icons) {
                    assertTrue(icon in Icons.NAMES, "Unknown icon [$icon] in $lang.$key")
                }

                // Verify TableStrings.t resolves without leaving unresolved placeholders when params provided.
                val params = expectedPlaceholders.associateWith { p ->
                    when (p) {
                        "price" -> "3,99 €"
                        "url" -> "https://play.google.com/store/apps/details?id=de.robinrehbein.birdy"
                        "name" -> "Gold"
                        "kind" -> "Skin"
                        "text" -> "Score 50"
                        else -> 42
                    }
                }
                val resolved = strings.t(key, params)
                assertTrue(resolved.isNotBlank(), "Resolved blank for $lang.$key")
                assertFalse(placeholderRegex.containsMatchIn(resolved), "Unresolved placeholder in $lang.$key: $resolved")
            }
        }
    }

    @Test
    fun shareChallengeSubstitutesScoreAndUrlInAllLanguages() {
        val storage = MemoryKeyValueStore()
        val strings = TableStrings(storage, "en-US")
        val url = "https://play.google.com/store/apps/details?id=de.robinrehbein.birdy"
        for (lang in Lang.entries) {
            strings.setLang(lang)
            val msg = strings.t("shareChallenge", mapOf("score" to 123, "url" to url))
            assertTrue("123" in msg, "Missing score in shareChallenge for $lang: $msg")
            assertTrue(url in msg, "Missing store URL in shareChallenge for $lang: $msg")
        }
    }

    @Test
    fun detectAndSetLangSupportAllTenLocalesIncludingAndroidLegacyIndonesian() {
        val cases = listOf(
            "de-DE" to Lang.DE,
            "en-GB" to Lang.EN,
            "es-MX" to Lang.ES,
            "pt-BR" to Lang.PT,
            "fr-CA" to Lang.FR,
            "it-IT" to Lang.IT,
            "tr-TR" to Lang.TR,
            "id-ID" to Lang.ID,
            "in-ID" to Lang.ID,
            "ja-JP" to Lang.JA,
            "ko-KR" to Lang.KO,
            "sv-SE" to Lang.EN,
        )
        for ((locale, expected) in cases) {
            assertEquals(expected, TableStrings.detect(MemoryKeyValueStore(), locale), "detect($locale)")
        }

        val storage = MemoryKeyValueStore()
        val strings = TableStrings(storage, "en-US")
        for (lang in Lang.entries) {
            strings.setLang(lang)
            assertEquals(lang.code, storage.getString(StorageKeys.LANG))
            assertEquals(lang, TableStrings.detect(storage, "en-US"))
        }
    }
}
