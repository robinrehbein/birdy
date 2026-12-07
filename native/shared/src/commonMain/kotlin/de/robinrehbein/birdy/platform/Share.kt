package de.robinrehbein.birdy.platform

import de.robinrehbein.birdy.meta.Lang

/**
 * Platform share sheet (Android `Intent.ACTION_SEND`, no-op on desktop/tests).
 */
interface Share {
    fun shareText(title: String, text: String)

    fun shareScore(score: Int, best: Int, isNewBest: Boolean, lang: Lang) {
        val title = ShareScoreFormatter.title(lang)
        val text = ShareScoreFormatter.format(score, best, isNewBest, lang)
        shareText(title, text)
    }
}

object NoOpShare : Share {
    override fun shareText(title: String, text: String) = Unit
}

object ShareScoreFormatter {
    const val STORE_URL = "https://play.google.com/store/apps/details?id=de.robinrehbein.birdy"

    fun title(lang: Lang): String = if (lang == Lang.DE) "Birdy Rekord teilen" else "Share Birdy Score"

    fun format(score: Int, best: Int, isNewBest: Boolean, lang: Lang): String = if (lang == Lang.DE) {
        if (isNewBest) {
            "Neuer Rekord bei Birdy: $score Punkte! Kannst du das schlagen? $STORE_URL"
        } else {
            "Ich habe $score Punkte bei Birdy geschafft (Rekord: $best)! Kannst du mich schlagen? $STORE_URL"
        }
    } else {
        if (isNewBest) {
            "New Birdy high score: $score points! Can you beat it? $STORE_URL"
        } else {
            "I scored $score points in Birdy (best: $best)! Can you beat me? $STORE_URL"
        }
    }
}
