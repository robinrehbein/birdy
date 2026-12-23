package de.robinrehbein.birdy.meta

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ContentTextsTest {
    private val others = Lang.entries - Lang.DE - Lang.EN

    private val expectedKeys: Set<String> = buildSet {
        for (kind in Kind.entries) for (item in Catalog.items(kind)) add("${kind.id}:${item.id}")
        for (u in Catalog.upgrades) { add("upgrade:${u.id}"); add("upgradeDesc:${u.id}") }
        for (z in Catalog.zoneBiomes) add("zone:${z.scenery}")
        for (a in Achievements.ALL) { add("ach:${a.id}"); add("achDesc:${a.id}") }
        for (m in Missions.POOL) add("mission:${m.id}")
    }

    @Test
    fun tableHasExactlyOneEntryPerContentKey() {
        assertEquals(emptySet(), expectedKeys - ContentTexts.TABLE.keys, "missing")
        assertEquals(emptySet(), ContentTexts.TABLE.keys - expectedKeys, "orphans")
    }

    @Test
    fun everyEntryIsFilledWithMatchingPlaceholders() {
        val placeholder = Regex("\\{\\w*\\}")
        for ((key, entry) in ContentTexts.TABLE) {
            val expected = if (key.startsWith("mission:")) listOf("{n}") else emptyList()
            for (lang in others) {
                val text = assertNotNull(entry.get(lang), "$lang $key")
                assertTrue(text.isNotBlank(), "Blank $lang $key")
                assertEquals(expected, placeholder.findAll(text).map { it.value }.toList(), "$lang $key: $text")
            }
        }
    }

    @Test
    fun germanAndEnglishComeUnchangedFromTheData() {
        for (lang in listOf(Lang.DE, Lang.EN)) {
            for (kind in Kind.entries) for (item in Catalog.items(kind)) {
                assertEquals(item.name.get(lang), ContentTexts.itemName(item, lang))
            }
            for (u in Catalog.upgrades) {
                assertEquals(u.name.get(lang), ContentTexts.upgradeName(u, lang))
                assertEquals(u.text.get(lang), ContentTexts.upgradeText(u, lang))
            }
            for (z in Catalog.zoneBiomes) assertEquals(z.name.get(lang), ContentTexts.zoneName(z, lang))
            for (a in Achievements.ALL) {
                assertEquals(a.name.get(lang), ContentTexts.achievementName(a, lang))
                assertEquals(a.text.get(lang), ContentTexts.achievementText(a, lang))
            }
            for (m in Missions.POOL) for (goal in m.goals) {
                assertEquals(m.text(goal).get(lang), ContentTexts.missionText(m.id, goal, lang))
            }
        }
    }

    @Test
    fun missionGoalsAreFilledInEveryLanguage() {
        for (lang in others) for (m in Missions.POOL) for (goal in m.goals) {
            val text = ContentTexts.missionText(m.id, goal, lang)
            assertTrue(goal.toString() in text && '{' !in text, "$lang ${m.id}: $text")
        }
    }
}
