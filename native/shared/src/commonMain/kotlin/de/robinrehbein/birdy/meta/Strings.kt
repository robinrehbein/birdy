package de.robinrehbein.birdy.meta

import de.robinrehbein.birdy.platform.KeyValueStore
import de.robinrehbein.birdy.platform.StorageKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class Lang(val code: String, val nativeName: String) {
    DE("de", "Deutsch"),
    EN("en", "English"),
    ES("es", "Español"),
    PT("pt", "Português"),
    FR("fr", "Français"),
    IT("it", "Italiano"),
    TR("tr", "Türkçe"),
    ID("id", "Bahasa Indonesia"),
    JA("ja", "日本語"),
    KO("ko", "한국어"),
    ;

    companion object {
        /** Resolves a language tag or code (including Android's legacy `in` for Indonesian and `pt-BR`). */
        fun fromCode(raw: String?): Lang? {
            if (raw.isNullOrBlank()) return null
            val norm = raw.trim().lowercase()
            val primary = norm.substringBefore('-').substringBefore('_')
            if (primary == "in") return ID
            return entries.firstOrNull { it.code == norm || it.code == primary }
        }
    }
}

/**
 * Multi-language string table. Semantics preserved from i18n.js (meta.md §3.2): lookup falls back
 * current language -> German -> the raw key; `{name}` placeholders are replaced from [params],
 * missing params become "". Text may contain `[icon]` tags rendered by the UI's rich-text helper.
 */
interface Strings {
    val lang: StateFlow<Lang>
    fun t(key: String, params: Map<String, Any?> = emptyMap()): String
    /** Persists to `birdy-lang`. */
    fun setLang(lang: Lang)
}

/** Scaffold placeholder that echoes keys; kept for tests that don't need the real table. */
class KeyEchoStrings(initial: Lang = Lang.DE) : Strings {
    private val state = MutableStateFlow(initial)
    override val lang: StateFlow<Lang> = state
    override fun t(key: String, params: Map<String, Any?>): String = key
    override fun setLang(lang: Lang) { state.value = lang }
}

/**
 * Full 10-language table (`Lang.DE..Lang.KO`) preserving i18n.js's 95-key [STRINGS] contract
 * verbatim for DE/EN (`docs/native/golden/meta-i18n.json`) plus [NATIVE_STRINGS] for native UI/UX.
 *
 * Lookup order:
 * - For DE/EN: [STRINGS] / [NATIVE_STRINGS] -> [Translations.TABLE] -> German -> raw key.
 * - For ES/PT/FR/IT/TR/ID/JA/KO: [Translations.TABLE] -> German -> raw key.
 *
 * `{name}` placeholders are substituted with `""` when missing from [params] (never throws,
 * never leaves the literal `{name}`). Some values embed `[iconName]` tags; splitting those into
 * text/icon runs is the UI's job ([RichText]).
 */
class TableStrings(private val storage: KeyValueStore, deviceLanguage: String) : Strings {
    private val state = MutableStateFlow(detect(storage, deviceLanguage))
    override val lang: StateFlow<Lang> = state

    override fun t(key: String, params: Map<String, Any?>): String {
        val current = state.value
        val s = when (current) {
            Lang.DE, Lang.EN -> (STRINGS[key] ?: NATIVE_STRINGS[key])?.get(current)
                ?: Translations.TABLE[key]?.get(current)
            else -> Translations.TABLE[key]?.get(current)
                ?: (STRINGS[key] ?: NATIVE_STRINGS[key])?.de
        } ?: key
        return substitute(s, params)
    }

    override fun setLang(lang: Lang) {
        state.value = lang
        storage.putString(StorageKeys.LANG, lang.code)
    }

    companion object {
        /** `{name}` -> params["name"]?.toString() ?: "" (i18n.js `t()`, meta.md §3.2). */
        fun substitute(s: String, params: Map<String, Any?>): String {
            if ('{' !in s) return s
            val out = StringBuilder()
            var i = 0
            while (i < s.length) {
                val c = s[i]
                if (c == '{') {
                    val end = s.indexOf('}', i + 1)
                    if (end > i) {
                        val name = s.substring(i + 1, end)
                        if (name.isNotEmpty() && name.all { it.isLetterOrDigit() || it == '_' }) {
                            out.append(params[name]?.toString() ?: "")
                            i = end + 1
                            continue
                        }
                    }
                }
                out.append(c)
                i++
            }
            return out.toString()
        }

        /**
         * Resolves initial language: persisted `birdy-lang` if valid, else matching supported
         * [deviceLanguage], else [Lang.EN].
         */
        fun detect(storage: KeyValueStore, deviceLanguage: String): Lang {
            Lang.fromCode(storage.getString(StorageKeys.LANG))?.let { return it }
            return Lang.fromCode(deviceLanguage) ?: Lang.EN
        }

        /** Keys added by the native app only; kept apart so [STRINGS] still mirrors the legacy table. */
        val NATIVE_STRINGS: Map<String, LocalizedText> = mapOf(
            "remindTitle" to LocalizedText("Birdy", "Birdy"),
            // Record gate banner, blocky 3D letters (only A-Z/0-9 used: R E K O D B S T).
            "recordGate" to LocalizedText("Rekord {n}", "Best {n}"),
            "recordBonus" to LocalizedText("[trophy] Neuer Rekord! +{n} [coin]", "[trophy] New best! +{n} [coin]"),
            "shieldBonus" to LocalizedText("[shield] Schild schon aktiv! +{n} [coin]", "[shield] Already shielded! +{n} [coin]"),
            "shieldSaved" to LocalizedText("Gerettet!", "Saved!"),
            // Toasts for cleanly flown formations (Formation.textKey).
            "formationStaircase" to LocalizedText("Treppe geschafft! +{n} [coin]", "Staircase cleared! +{n} [coin]"),
            "formationSlalom" to LocalizedText("Slalom geschafft! +{n} [coin]", "Slalom cleared! +{n} [coin]"),
            "formationTunnel" to LocalizedText("Tunnel geschafft! +{n} [coin]", "Tunnel cleared! +{n} [coin]"),
            "formationWave" to LocalizedText("Welle geschafft! +{n} [coin]", "Wave cleared! +{n} [coin]"),
            "formationFunnel" to LocalizedText("Trichter geschafft! +{n} [coin]", "Funnel cleared! +{n} [coin]"),
            // Extends "legend", whose text is frozen by the golden fixture.
            "legendShield" to LocalizedText("[shield] fängt einen Crash ab", "[shield] absorbs one crash"),
            "recordIn" to LocalizedText("[trophy] noch {n}", "[trophy] {n} to go"),
            "remindStreak" to LocalizedText("Deine {n}-Tage-Serie läuft heute ab!", "Your {n}-day streak ends today!"),
            "remindGift" to LocalizedText("Dein Tagesgeschenk wartet (+{n} Münzen)", "Your daily gift is waiting (+{n} coins)"),
            "remindOn" to LocalizedText("Erinnerungen an", "Reminders on"),
            "remindOff" to LocalizedText("Erinnerungen aus", "Reminders off"),
            "remindBlocked" to LocalizedText("Mitteilungen in den Systemeinstellungen erlauben", "Allow notifications in system settings"),
            // Phase 5 UI/UX, Progression, Social, Shop & Privacy keys
            "settings" to LocalizedText("Einstellungen", "Settings"),
            "language" to LocalizedText("Sprache", "Language"),
            "zoneProgress" to LocalizedText("Zone {n} · {pct}%", "Zone {n} · {pct}%"),
            "comboX" to LocalizedText("Kombo ×{n}", "Combo ×{n}"),
            // Game over: what ended the run.
            "deathPipeTop" to LocalizedText("Zu hoch: oben angestoßen", "Too high: you hit the top pipe"),
            "deathPipeBottom" to LocalizedText("Zu tief: unten angestoßen", "Too low: you hit the bottom pipe"),
            "deathPlant" to LocalizedText("Ein Kaktus hat dich erwischt", "A cactus got you"),
            "deathBlocked" to LocalizedText("Diese Bahn war versperrt", "That lane was blocked"),
            "deathGround" to LocalizedText("Auf den Boden gefallen", "You fell to the ground"),
            "fever" to LocalizedText("FEVER!", "FEVER!"),
            "feverEnd" to LocalizedText("Fever vorbei", "Fever over"),
            "reviveFreeDaily" to LocalizedText("Gratis-Revive (1× täglich)", "Free revive (1/day)"),
            "shareScore" to LocalizedText("[trophy] Score teilen", "[trophy] Share score"),
            "shareChallenge" to LocalizedText(
                "Ich habe {score} Punkte bei Birdy geschafft! Schaffst du mehr? {url}",
                "I scored {score} in Birdy! Can you beat me? {url}",
            ),
            "leagueTitle" to LocalizedText("Wöchentliche Liga", "Weekly League"),
            "leagueBronze" to LocalizedText("Bronze-Liga", "Bronze League"),
            "leagueSilver" to LocalizedText("Silber-Liga", "Silver League"),
            "leagueGold" to LocalizedText("Gold-Liga", "Gold League"),
            "leagueDiamond" to LocalizedText("Diamant-Liga", "Diamond League"),
            "leagueMaster" to LocalizedText("Meister-Liga", "Master League"),
            "leaguePromote" to LocalizedText("Top {n} steigen auf", "Top {n} promote"),
            "leagueReward" to LocalizedText("Belohnung: +{n} [coin]", "Reward: +{n} [coin]"),
            "leagueClaim" to LocalizedText("Abholen · +{n} [coin]", "Claim · +{n} [coin]"),
            "starterPackTitle" to LocalizedText("Starter-Paket", "Starter Pack"),
            "starterPackDesc" to LocalizedText("Werbefrei + exklusiver Vogel + 500 [coin]", "Ad-free + exclusive bird + 500 [coin]"),
            "startBoostAd" to LocalizedText("[bolt] Start-Boost · Werbung", "[bolt] Start boost · ad"),
            "dailyBoxAd" to LocalizedText("[gift] Bonus-Kiste · Werbung", "[gift] Daily bonus box · ad"),
            "shopCatBird" to LocalizedText("[bird] Vogel", "[bird] Bird"),
            "shopCatStyle" to LocalizedText("[globe] Welten", "[globe] Worlds"),
            "shopCatPower" to LocalizedText("[bolt] Power", "[bolt] Power"),
            "shopCatDeals" to LocalizedText("[star] Angebote", "[star] Deals"),
            "adAgeTitle" to LocalizedText("Altersgruppe", "Age group"),
            "adAgeBody" to LocalizedText(
                "Wähle deine Altersgruppe für passende Anzeigen- und Datenschutzeinstellungen.",
                "Choose your age group for appropriate ad and privacy settings.",
            ),
            "adAgeUnder16" to LocalizedText("13–15 Jahre (keine automatischen Anzeigen)", "13–15 years (no automatic ads)"),
            "adAge16Plus" to LocalizedText("16+ Jahre", "16+ years"),
            "adAgeLater" to LocalizedText("Später entscheiden", "Decide later"),
            "adAgeLaterInfo" to LocalizedText(
                "Solange keine Altersgruppe gewählt ist, bleiben automatische Anzeigen pausiert.",
                "Automatic ads stay paused until you choose an age group.",
            ),
            "privacySummary" to LocalizedText(
                "Kein Konto nötig. Spielstände bleiben lokal auf deinem Gerät; Anzeigen & Käufe nutzen Google Play / AdMob.",
                "No account required. Progress stays locally on your device; ads & purchases use Google Play / AdMob.",
            ),
            "adFrequencyNote" to LocalizedText(
                "Automatische Anzeigen erscheinen ab 16 Jahren nur zwischen Runden nach längerem Flug – nie direkt nach belohnten Videos.",
                "For 16+, automatic ads only appear between runs after extended play – never right after a rewarded video.",
            ),
            "leagueDaysLeft" to LocalizedText("{n}d", "{n}d"),
            "reducedMotion" to LocalizedText("Weniger Bewegung", "Reduce motion"),
            "stateOn" to LocalizedText("An", "On"),
            "stateOff" to LocalizedText("Aus", "Off"),
            "a11ySound" to LocalizedText("Ton", "Sound"),
            "a11yReminders" to LocalizedText("Erinnerungen", "Reminders"),
            "a11yPause" to LocalizedText("Pause", "Pause"),
            "a11yEquipped" to LocalizedText("Ausgerüstet", "Equipped"),
            "a11yLocked" to LocalizedText("Gesperrt, {n} Münzen", "Locked, {n} coins"),
            "a11yNew" to LocalizedText("Neues verfügbar", "Something new"),
        )

        val STRINGS: Map<String, LocalizedText> = mapOf(
            "zoneFlap" to LocalizedText("flattern", "flap"),
            "zoneMove" to LocalizedText("wischen", "swipe"),
            "handFlap" to LocalizedText("Tippen oder hochwischen<br>= flattern", "Tap or swipe up<br>= flap"),
            "handSide" to LocalizedText("Zur Seite wischen<br>= ausweichen", "Swipe sideways<br>= dodge"),
            "best" to LocalizedText("Rekord", "Best"),
            "howto" to LocalizedText(
                "Wische <b>nach oben</b> (oder tippe) zum Flattern,<br /><b>nach links/rechts</b> zum Bahnwechsel.",
                "Swipe <b>up</b> (or tap) to flap,<br />swipe <b>left/right</b> to switch lanes.",
            ),
            "keys" to LocalizedText("Tastatur: Leertaste / ↑ flattern, ← → Spur", "Keyboard: Space / ↑ flap, ← → lane"),
            "legend" to LocalizedText(
                "[rainbow] unverwundbar · [magnet] Münz-Magnet · [mushroom] Mini-Vogel",
                "[rainbow] invincible · [magnet] coin magnet · [mushroom] mini bird",
            ),
            "play" to LocalizedText("Los geht's", "Play"),
            "shop" to LocalizedText("[bird] Shop", "[bird] Shop"),
            "achievements" to LocalizedText("[trophy] Erfolge", "[trophy] Awards"),
            "privacy" to LocalizedText("Datenschutz", "Privacy policy"),
            "adPrivacy" to LocalizedText("Werbe-Datenschutz", "Ad privacy choices"),
            "adAgeSettings" to LocalizedText("Altersgruppe", "Age group"),
            "rewardAd" to LocalizedText("▶ Anzeige ansehen · +30 Münzen ({n}/3 heute)", "▶ Watch an ad · +30 coins ({n}/3 today)"),
            "rewardGranted" to LocalizedText("+30 Münzen für die Anzeige!", "+30 coins for the ad!"),
            "rewardUnavailable" to LocalizedText("Gerade keine Anzeige verfügbar", "No ad available right now"),
            "stylePassAd" to LocalizedText(
                "[play] 1 Stunde alle Vögel & Welten testen · Anzeige ({n}/3 heute)",
                "[play] Try all birds & worlds for 1 hour · ad ({n}/3 today)",
            ),
            "stylePassActive" to LocalizedText("[sparkle] Style-Pass aktiv · noch {n} Min.", "[sparkle] Style Pass active · {n} min left"),
            "stylePassGranted" to LocalizedText(
                "Alle Vögel & Welten für 1 Stunde freigeschaltet (außer seltene)!",
                "All birds & worlds unlocked for 1 hour (except rare ones)!",
            ),
            "realBuy" to LocalizedText("Dauerhaft kaufen · {price} Echtgeld", "Own forever · {price} real money"),
            "removeAdsBuy" to LocalizedText("Automatische Werbung dauerhaft entfernen · {price}", "Remove automatic ads forever · {price}"),
            "removeAdsOwned" to LocalizedText("Automatische Werbung entfernt · freiwillige Anzeigen bleiben", "Automatic ads removed · optional ads remain"),
            "purchaseGranted" to LocalizedText("Dauerhaft freigeschaltet!", "Unlocked permanently!"),
            "purchaseUnavailable" to LocalizedText("Kauf gerade nicht möglich", "Purchase unavailable right now"),
            "achTitle" to LocalizedText("Erfolge", "Awards"),
            "back" to LocalizedText("Zurück", "Back"),
            "tab_skin" to LocalizedText("Farbe", "Colour"),
            "tab_pattern" to LocalizedText("Muster", "Pattern"),
            "tab_hat" to LocalizedText("Kopf", "Hats"),
            "tab_eyes" to LocalizedText("Augen", "Eyes"),
            "tab_beak" to LocalizedText("Schnabel", "Beak"),
            "tab_trail" to LocalizedText("Spuren", "Trails"),
            "tab_world" to LocalizedText("Welten", "Worlds"),
            "tab_pipe" to LocalizedText("Röhren", "Pipes"),
            "tab_upgrade" to LocalizedText("Power", "Power"),
            "tab_dice" to LocalizedText("Zufall", "Random"),
            "kind_skin" to LocalizedText("Farbe", "colour"),
            "kind_pattern" to LocalizedText("Muster", "pattern"),
            "kind_hat" to LocalizedText("Kopfschmuck", "hat"),
            "kind_eyes" to LocalizedText("Augen", "eyes"),
            "kind_beak" to LocalizedText("Schnabel", "beak"),
            "kind_trail" to LocalizedText("Spur", "trail"),
            "kind_world" to LocalizedText("Welt", "world"),
            "kind_pipe" to LocalizedText("Röhren-Design", "pipe design"),
            "level" to LocalizedText("Stufe {n}/{max}", "level {n}/{max}"),
            "upgrade" to LocalizedText("Verbessern · {n}", "Upgrade · {n}"),
            "maxed" to LocalizedText("Maximal", "Maxed out"),
            "needMore" to LocalizedText("Noch {n}", "{n} more"),
            "rare" to LocalizedText("Selten", "Rare"),
            "rareOr" to LocalizedText("[sparkle] Seltener Skin · oder gratis: {text}", "[sparkle] Rare skin · or free: {text}"),
            "rareOwned" to LocalizedText("[sparkle] Seltener animierter Skin", "[sparkle] Rare animated skin"),
            "skinReward" to LocalizedText("+ Skin „{name}“", "+ “{name}” skin"),
            "surprise" to LocalizedText("[gift] Überraschung · {n}", "[gift] Surprise · {n}"),
            "surpriseGot" to LocalizedText("[gift] Neu: {name}!", "[gift] New: {name}!"),
            "swipeHint" to LocalizedText("[hand] Wische nach links/rechts, um die Bahn zu wechseln", "[hand] Swipe left/right to switch lanes"),
            "pause" to LocalizedText("Pause", "Paused"),
            "resume" to LocalizedText("Tippen zum Weiterspielen", "Tap to continue"),
            "continue" to LocalizedText("Weiter", "Continue"),
            "zoneLabel" to LocalizedText("Zone", "Zone"),
            "gameOver" to LocalizedText("Game Over", "Game Over"),
            "score" to LocalizedText("Punkte", "Score"),
            "coins" to LocalizedText("Münzen", "Coins"),
            "newBest" to LocalizedText("Neuer Rekord!", "New best!"),
            "again" to LocalizedText("Nochmal", "Again"),
            "menu" to LocalizedText("Menü", "Menu"),
            "reviveTitle" to LocalizedText("Weiterfliegen?", "Keep flying?"),
            "reviveAd" to LocalizedText("Werbung ansehen", "Watch ad"),
            "reviveCoins" to LocalizedText("Weiter für {n} [coin]", "Continue for {n} [coin]"),
            "reviveNo" to LocalizedText("Nein danke", "No thanks"),
            "doubleCoinsAd" to LocalizedText("+{n} Münzen (Werbung)", "+{n} coins (ad)"),
            "doubleCoinsGranted" to LocalizedText("Münzen verdoppelt!", "Coins doubled!"),
            "missionsSummary" to LocalizedText("Missionen {done}/{total}", "Missions {done}/{total}"),
            "rotate" to LocalizedText("Bitte Handy hochkant halten", "Please hold your phone upright"),
            "missions" to LocalizedText("Tagesmissionen", "Daily missions"),
            "gift" to LocalizedText("[gift] Tagesgeschenk · +{n}", "[gift] Daily gift · +{n}"),
            "streak" to LocalizedText("[fire] Serie: Tag {d} · morgen +{n}", "[fire] Streak: day {d} · tomorrow +{n}"),
            "buy" to LocalizedText("Kaufen · {n}", "Buy · {n}"),
            "selected" to LocalizedText("Ausgewählt", "Selected"),
            "select" to LocalizedText("Auswählen", "Select"),
            "noTrail" to LocalizedText("Keine Spur", "No trail"),
            "tieRecord" to LocalizedText("Rekord eingestellt!", "You tied your best!"),
            "toRecord" to LocalizedText("Nur noch {n} bis zum Rekord!", "Only {n} more to beat your best!"),
            "achUnlocked" to LocalizedText("Erfolg: {name}", "Award: {name}"),
            "zoneReached" to LocalizedText("Zone {n} erreicht: {name}", "Reached zone {n}: {name}"),
            "unlockReady" to LocalizedText("[sparkle] {kind} „{name}“ jetzt freischaltbar! ›", "[sparkle] {kind} “{name}” ready to unlock! ›"),
            "unlockNext" to LocalizedText("Noch {n} [coin] bis {kind} „{name}“", "{n} [coin] more for {kind} “{name}”"),
            "recordToast" to LocalizedText("[trophy] Neuer Rekord!", "[trophy] New best!"),
            "near" to LocalizedText("Knapp!", "Close call!"),
            "zone" to LocalizedText("Zone {n}", "Zone {n}"),
            "tutDone" to LocalizedText("Super! Jetzt allein weiter [star]", "Great! Now on your own [star]"),
            "muteOn" to LocalizedText("Ton an", "Sound on"),
            "muteOff" to LocalizedText("Ton aus", "Sound off"),
            "lang" to LocalizedText("EN", "DE"),
            "langLabel" to LocalizedText("Switch to English", "Auf Deutsch umstellen"),
        )
    }
}

/**
 * Splits a rich-text string on `[name]` tags (icons.js `rich()`) into text/icon runs for the UI
 * to lay out, e.g. in a `Row`/`AnnotatedString`. Unknown tag names are left as literal text.
 */
sealed class RichSegment {
    data class Text(val text: String) : RichSegment()
    data class Icon(val name: String) : RichSegment()
}

object RichText {
    private val TAG = Regex("\\[(\\w+)]")

    fun parse(s: String, knownIcons: Set<String> = Icons.NAMES): List<RichSegment> {
        val segments = mutableListOf<RichSegment>()
        var last = 0
        for (m in TAG.findAll(s)) {
            val name = m.groupValues[1]
            if (name !in knownIcons) continue
            if (m.range.first > last) segments.add(RichSegment.Text(s.substring(last, m.range.first)))
            segments.add(RichSegment.Icon(name))
            last = m.range.last + 1
        }
        if (last < s.length) segments.add(RichSegment.Text(s.substring(last)))
        return segments
    }
}
