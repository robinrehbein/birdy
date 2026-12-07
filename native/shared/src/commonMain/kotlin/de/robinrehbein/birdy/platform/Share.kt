package de.robinrehbein.birdy.platform

import de.robinrehbein.birdy.meta.Lang
import de.robinrehbein.birdy.meta.Strings
import de.robinrehbein.birdy.meta.TableStrings
import de.robinrehbein.birdy.meta.Translations

/**
 * Platform share sheet (Android `Intent.ACTION_SEND`, no-op on desktop/tests).
 */
interface Share {
    fun shareText(title: String, text: String)

    fun shareScore(score: Int, best: Int, isNewBest: Boolean, lang: Lang, strings: Strings? = null) {
        val title = ShareScoreFormatter.title(lang, strings)
        val text = ShareScoreFormatter.format(score, best, isNewBest, lang, strings)
        shareText(title, text)
    }
}

object NoOpShare : Share {
    override fun shareText(title: String, text: String) = Unit
}

object ShareScoreFormatter {
    const val STORE_URL = "https://play.google.com/store/apps/details?id=de.robinrehbein.birdy"
    private val ICON_TAG = Regex("\\[\\w+\\]\\s*")

    fun title(lang: Lang, strings: Strings? = null): String {
        val raw = strings?.t("shareScore")
            ?: Translations.TABLE["shareScore"]?.get(lang)
            ?: "Share Birdy Score"
        return raw.replace(ICON_TAG, "").trim()
    }

    fun format(score: Int, best: Int, isNewBest: Boolean, lang: Lang, strings: Strings? = null): String {
        val challenge = if (strings != null) {
            strings.t("shareChallenge", mapOf("score" to score, "url" to STORE_URL))
        } else {
            val tmpl = Translations.TABLE["shareChallenge"]?.get(lang)
                ?: "I scored {score} in Birdy! Can you beat me? {url}"
            TableStrings.substitute(tmpl, mapOf("score" to score, "url" to STORE_URL))
        }
        if (isNewBest || best <= 0) return challenge
        val bestLabel = strings?.t("best") ?: Translations.TABLE["best"]?.get(lang) ?: "Best"
        return if (STORE_URL in challenge) {
            challenge.replace(STORE_URL, "($bestLabel: $best) $STORE_URL")
        } else {
            "$challenge ($bestLabel: $best)"
        }
    }
}
