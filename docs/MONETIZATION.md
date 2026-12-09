# Birdy: Monetarisierung, Telemetrie & Mediation

## Anzeigen (AdMob & UMP)

- Android: AdMob-App-ID `ca-app-pub-1786159152036324~5284705514`.
- **Zero-Friction FTUE:** Beim ersten App-Start startet der Spieler ohne Wartezeit direkt in den Tutorial-Flug. `AdMobAds.init()`, der Altersgruppen-Dialog und UMP-Consent werden erst nach Abschluss des Tutorials (beim Übergang ins Menü oder nach dem ersten Game Over) ausgelöst. Vor Consent werden weder das SDK initialisiert noch Anzeigen geladen.
- **Rewarded-Placements:**
  - `Coins` (+30 Münzen, max. 3/Tag gemeinsam mit Style-Pass): `ca-app-pub-1786159152036324/7854280106`.
  - `Pass` (60 Min. Style-Pass für nicht-seltene Skins & Welten): `ca-app-pub-1786159152036324/8020434087`.
  - `Revive` (Weiterfliegen nach Crash nahe Rekord): eigener Preload-Slot (aktuell auf `LIVE_COINS_UNIT`, eigenen Block empfohlen).
  - `DoubleCoins` (Game-Over 2× Münzen, max. 5/Tag): teilt sich den Coins-Ad-Slot.
  - `StartBoost` (optionaler Start-Magnet vor dem Run): eigener Preload-Slot in `AdMobAds.kt`.
  - `DailyBox` (tägliche Bonus-Kiste im Menü, +50 Münzen, 1×/Tag): eigener Preload-Slot in `AdMobAds.kt`.
- **Interstitial-Pacing (`InterstitialPacing.kt`):**
  - Block: `ca-app-pub-1786159152036324/6477156238`, ausschließlich für Altersgruppe `16+` mit gültigem Consent und ohne Werbefrei-Kauf (`birdy_remove_ads` oder `birdy_starter_pack`).
  - Auslöser: **90 Sekunden** aufsummierte Flugzeit (`INTERVAL_MS = 90_000L`) **ODER 3 abgeschlossene Runden** (`MIN_RUNS = 3`), mit **90 Sekunden Cooldown** (`COOLDOWN_MS = 90_000L`), maximal **8 Impressionen pro lokalem Tag** (`DAILY_LIMIT = 8`).
  - **Rewarded-Schutz:** Nach jeder gesehenen Rewarded Ad (`markRewardedShown()`) werden die Zähler zurückgesetzt und ein voller 90s-Cooldown gestartet, sodass nie direkt nach einer freiwilligen Anzeige ein Interstitial folgt.
  - Die 13–15-Gruppe erhält keine automatischen Interstitial-Anzeigen.
- **Altersdialog („Später“):** Tippt der Nutzer beim ersten Prompt auf „Später (Ads aus)“, bleibt die Auswahl ungesetzt (wird beim nächsten App-Start erneut angeboten und ist jederzeit im Menü/Shop unter „Altersgruppe“ einstellbar) und ein Hinweis erklärt, dass bis zur Auswahl alle Anzeigen inkl. Belohnungsanzeigen deaktiviert bleiben.
- **Debug-Builds:** Verwenden ausschließlich Googles offizielle Test-Anzeigenblöcke.

## Play Billing & IAP-Produkte

- Die Android-Billing-Library `9.1.0` ist eingebunden. Verarbeitet werden nur bestätigte `PURCHASED`-Käufe, inklusive Wiederherstellung bei Start/Vordergrundrückkehr (`syncOwnedPurchases`) und `acknowledgePurchase` nach lokalem Speichern.
- **Dauerhafte Entfernung automatischer Werbung:** `birdy_remove_ads` und `birdy_starter_pack` setzen `ProductIds.isAdFree(...) == true`. Freiwillige Rewarded Ads bleiben verfügbar.

### Produkt-Übersicht

| Produkt-ID | Anzeige im Shop | Inhalt | Preis in Deutschland | Kaufart |
| --- | --- | --- | ---: | --- |
| `birdy_starter_pack` | Starter-Pack | Dauerhaft keine automatischen Ads + Goldvogel (`gold`), Krone (`crown`), Goldregen-Spur (`goldrain`) + **500 Bonus-Münzen** (idempotent gegen Doppelgutschrift bei Restore) | ~3,99 € | Einmalkauf, dauerhaft |
| `birdy_remove_ads` | Automatische Werbung entfernen | Dauerhaft keine automatischen Anzeigen; freiwillige Belohnungsanzeigen bleiben verfügbar | 3,59 € | Einmalkauf, dauerhaft |
| `birdy_skin_<id>` | Einzelner Vogel-Skin | Dauerhafte Freischaltung des ausgewählten Skins | 0,99–1,99 € | Einmalkauf, dauerhaft |
| `birdy_world_<id>` | Einzelne Welt | Dauerhafte Freischaltung der ausgewählten Welt | 1,99–3,49 € | Einmalkauf, dauerhaft |

### Setup für `birdy_starter_pack` in der Google Play Console

1. **Play Console → Monetarisierung → Produkte → In-App-Produkte → Produkt erstellen**.
2. **Produkt-ID:** exakt `birdy_starter_pack` (muss mit `ProductIds.STARTER_PACK` übereinstimmen).
3. **Produkttyp:** Einmaliges, nicht-verbrauchbares Produkt (*Managed / Non-consumable*). Hinweis: Die 500 Bonus-Münzen sind über `ProgressData.starterPackCoinsGranted` im Client idempotent abgesichert, sodass eine Play-Wiederherstellung (`Restore`) die Münzen niemals ein zweites Mal gutschreibt.
4. **Name & Beschreibung (DE/EN):**
   - DE: *Starter-Pack* – „Werbefrei, Goldvogel-Set (Goldvogel + Krone + Goldregen-Spur) und 500 Münzen“.
   - EN: *Starter Pack* – “Ad-free, Golden Bird bundle (Golden Bird + Crown + Gold Rain trail) and 500 coins”.
5. **Preis:** 3,99 € brutto DE (Play rechnet regional um) → Status auf **Aktiv** setzen, bevor das App-Release auf `internal`/`alpha`/`production` hochgeladen wird.

## Firebase Analytics & Crashlytics Setup

Die App definiert in `commonMain` das Interface `Analytics` (`PlatformServices.analytics`) für alle Kern-Events (`tutorial_start`, `tutorial_complete`, `run_start`, `run_end`, `revive_offered`, `revive_accepted`, `revive_declined`, `ad_impression`, `iap_purchase`, `shop_open`, `skin_unlocked`, `share_score`, `review_requested`).

`BirdyAnalytics` (`native/androidApp/.../platform/analytics/BirdyAnalytics.kt`) aktiviert Firebase Analytics & Crashlytics automatisch per Reflection, sobald Firebase initialisiert ist, und fällt ohne `google-services.json` sauber auf strukturiertes Logcat-Logging (`BirdyAnalytics`) zurück — CI- und Debug-Builds funktionieren damit ohne Secrets.

**Aktivierung für Production-Builds:**
1. Firebase-Projekt für `de.robinrehbein.birdy` anlegen und `google-services.json` nach `native/androidApp/google-services.json` kopieren (nicht ins öffentliche Repo committen; in CI als Secret injizieren).
2. `native/androidApp/build.gradle.kts` erkennt `google-services.json` automatisch und bindet `firebase-bom`, `firebase-analytics` und `firebase-crashlytics` ein.
3. Für den Gradle-Plugin-Upload von Crashlytics-Mapping-Dateien in Release-Builds zusätzlich in `native/build.gradle.kts` und `native/androidApp/build.gradle.kts` bei Bedarf `com.google.gms.google-services` und `com.google.firebase.crashlytics` (nur wenn `google-services.json` vorhanden ist) aktivieren.
4. Datenschutzhinweise & Play Datensicherheitsformular um Nutzungs-/Absturztelemetrie (pseudonymisiert) ergänzen.

## Ad-Mediation & eCPM-Optimierung (AdMob Mediation / AppLovin MAX)

Um Fill-Rate und eCPM über reines AdMob hinaus zu steigern, sollte Mediation mit Bidding-Netzwerken (z. B. Meta Audience Network, Unity Ads, AppLovin, Liftoff/Vungle) genutzt werden:

### Variante A: AdMob Mediation (empfohlen als erster Schritt)
- Geringster Umbauaufwand, da `AdMobAds.kt` und UMP bereits aktiv sind.
- In der **AdMob-Konsole → Mediation → Vermittlungsgruppen** für Interstitial (`6477156238`) und Rewarded (`7854280106`, `8020434087`) neue Vermittlungsgruppen (DE + Tier-1-Märkte) anlegen.
- Bidding-Adapter in `native/androidApp/build.gradle.kts` ergänzen (z. B. `com.google.ads.mediation:applovin:...`, `com.google.ads.mediation:unity:...`, `com.google.ads.mediation:vungle:...`), inklusive Adapter-Initialisierung nach UMP-Consent.
- AdMob Test Suite / Ad Inspector zur Verifizierung aller Adapter auf einem Testgerät ausführen.

### Variante B: AppLovin MAX
- Wenn später auf AppLovin MAX als primären Mediator gewechselt wird, implementiert eine neue `MaxAds : Ads`-Klasse (`platform/ads/MaxAds.kt`) dasselbe `Ads`-Interface aus `commonMain` (`init`, `showRewarded`, `showInterstitial`, `showPrivacyOptions`) ohne Änderungen an `GameSession` oder UI.
- UMP bzw. MAX CMP Flow bleibt dabei strikt hinter dem Altersgruppen-/FTUE-Gate.

## Policy-Checkliste: `AD_ID` & `MAX_AD_CONTENT_RATING`

- [ ] **`AD_ID`-Berechtigung (`AndroidManifest.xml`):** Aktuell entfernt `<uses-permission android:name="com.google.android.gms.permission.AD_ID" tools:node="remove" />` die Werbe-ID.
  - **Wichtig:** Wenn personalisierte Ads / Bidding-Mediation / Paid-UA-Attribution (SKAd/Play Install Referrer + AAID) für die 16+-Zielgruppe genutzt werden sollen, muss diese `tools:node="remove"`-Zeile entfernt UND in der Play Console unter **App-Inhalte → Werbe-ID** sowie **Datensicherheit** die Nutzung von Advertising ID korrekt deklariert werden.
  - Solange `tools:node="remove"` aktiv bleibt, darf in Play Data Safety keine Advertising-ID-Erfassung deklariert werden (begrenzt allerdings eCPM & Attribution).
- [ ] **`MAX_AD_CONTENT_RATING` (`AdMobAds.kt`):**
  - Aktuell ist `RequestConfiguration.MAX_AD_CONTENT_RATING_G` global gesetzt, was auch für die 16+-Zielgruppe viele gut zahlende Game-Creatives (z. B. RPG/Action-Ads mit Rating `PG`/`T`) herausfiltert.
  - Für Nutzer mit Auswahl `13–15` zwingend `AgeRestrictedTreatment.CHILD` + `setTagForUnderAgeOfConsent(true)` + `MAX_AD_CONTENT_RATING_G` beibehalten.
  - Für Nutzer mit Auswahl `16+` prüfen, ob `MAX_AD_CONTENT_RATING_T` mit den Store-Altersfreigaben (USK/PEGI/IARC in `Play Console`) übereinstimmt — falls ja, erhöht dies erfahrungsgemäß Fill-Rate und eCPM spürbar.
- [ ] **Google Play Families / Zielgruppe:** In der Play Console sicherstellen, dass die deklarierte Zielgruppe (z. B. `13–15` & `16–17` & `18+`, nicht „Unter 13“) zur Altersabfrage in `AdMobAds.kt` passt.

## Vor einem Test-Release mit Monetarisierung

1. ✅ Test-Build mit `BILLING`-Berechtigung auf `internal` und `alpha` ausliefern; Produkte inkl. `birdy_starter_pack` in Play Console als `ACTIVE` anlegen.
2. Wiederherstellung, Kaufbestätigung, ausstehende Käufe, Erstattungen sowie idempotente Starter-Pack-Münzgutschrift auf einem Play-Testgerät prüfen.
3. Gespeicherte Play-Datensicherheitsangaben (inkl. Firebase & `AD_ID`-Entscheidung) prüfen und zur Freigabe einreichen.
4. AdMob-App mit dem Play-Store-Eintrag verknüpfen und Test-/Live-Anzeigen inkl. FTUE-Verzögerung auf einem echten Android-Gerät abnehmen.
