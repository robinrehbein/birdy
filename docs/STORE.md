# Play-Store-Vorbereitung

Stand: 28. Dezember 2026. Die native Kotlin-Version 2.0.0 wird automatisch nach jedem Merge
auf `main` im internen und geschlossenen Alpha-Test veröffentlicht. Die
aktualisierten deutschen und englischen Store-Texte sowie Werbe- und Datensicherheitsangaben
sind in der Play Console in der Vorabprüfung für die Einreichung. Je sieben neue Screenshots der
nativen Kotlin-App wurden am 29.09. für Deutsch und Englisch per Play-API eingereicht.
App-Icon, Adaptive-/Splash-Layer, Feature-Grafiken (DE/EN), Datenschutzerklärung und der
10-sprachige AdMob-Altersdialog wurden am 28.12.2026 für den Release aktualisiert.

## Play Console

- Paket-ID: `de.robinrehbein.birdy`
- [App-Dashboard](https://play.google.com/console/u/0/developers/7715182646695737952/app/4976256029001868876/app-dashboard)
- [Interner Test](https://play.google.com/console/u/0/developers/7715182646695737952/app/4976256029001868876/tracks/4700770597020690505)
- [Interner Testbeitritt](https://play.google.com/apps/internaltest/4700770597020690505)
- [Geschlossener Alpha-Test](https://play.google.com/console/u/0/developers/7715182646695737952/app/4976256029001868876/tracks/4699009912977551786)
- Tester-Liste „Tester“: 4 Personen; diese Liste ist bereits unter **Einstellungen → Lizenztest**
  ausgewählt. Im geschlossenen Test ist derzeit eine Person angemeldet. Für Produktionszugriff
  verlangt Google mindestens 12 angemeldete Tester über 14 Tage; Produktion ist hier nicht Teil
  des Releases.
- Alpha-Track: Deutschland, Feedback an `hello@robinrehbein.de`.
- Store-Eintrag: Deutsch und Englisch (USA) mit Icon und Vorstellungsgrafik. Je sieben native
  Kotlin-Screenshots im Format 1080×1920 wurden eingereicht; die lokalen Dateien unter
  `docs/store/` sind noch die ältere Web-Fassung.
- Datenschutzerklärung: <https://robinrehbein.github.io/birdy/privacy/> (Deutsch und Englisch),
  auch im App-Menü von Version 1.0.2 verlinkt.
- Entwickler-Website: <https://robinrehbein.github.io/>; die zugehörige
  [app-ads.txt](https://robinrehbein.github.io/app-ads.txt) enthält die AdMob-Publisher-ID.
- Zielgruppe: 13–15, 16–17 und 18+. IARC: USK 12, PEGI 7; unverändert.
- Werbung ist in Play als vorhanden deklariert. Die neuen Datensicherheitsangaben sind in der
  Veröffentlichungsübersicht am 29.09. als Änderung in der Vorabprüfung sichtbar.
- Google Play Games auf dem PC wurde deaktiviert. Die ausstehende Aktivierung wurde vor der
  Einreichung aus der Änderungsliste entfernt.

## Checkliste

| Punkt | Status |
|---|---|
| Release-Bundle (AAB) | ✅ Signiertes Kotlin-Bundle von CI in Play angenommen; der Merge vom 29.09. veröffentlichte `versionCode 207250181` auf `internal` und `alpha`. Neuere Codes stehen in den Play-Tracks und im [Release-Workflow](https://github.com/robinrehbein/birdy/actions/workflows/play-release.yml). |
| Versionsnummer | ✅ nativ: `versionName "2.0.0"` (`native/androidApp/build.gradle.kts`), `versionCode` aus `BIRDY_VERSION_CODE` (Default 5); der letzte Capacitor-Release war 1.0.3 (versionCode 4) |
| Android-Zurück-Taste | ✅ Spiel → Pause → Menü; Shop und Game-Over → Menü; Menü → App schließen |
| Hochformat, Vollbild, Bildschirm bleibt an | ✅ |
| Rewarded Ads und optionale In-App-Käufe | ✅ Kotlin-Release auf beiden Test-Tracks; 16 dauerhafte Produkte aktiv. ⚠️ Geräte-Test und AdMob-Freigabe offen. Interstitial-Update und Werbefrei-Produkt noch nicht veröffentlicht. |
| App-Icon 512×512 & Adaptive/Splash | ✅ Aktualisiert (28.12.2026): neues Studio-Icon `docs/store/icon-512.png`, getrennte Adaptive-Layer `birdy_launcher_bg.png` / `birdy_launcher_fg.png` (66-%-Safe-Zone, transparent für unbeschnittenen Android-12+-Splash), aktualisiertes `ic_launcher_monochrome.xml` und harmonisierte `birdy_splash`-Farbe |
| Feature-Grafik 1024×500 | ✅ Aktualisiert (28.12.2026): `docs/store/feature-birdy-1024x500.png` (DE), `docs/store/feature-birdy-1024x500-en.png` (EN) mit neuem Birdy-Artwork sowie `lilita_one.ttf` / `fredoka_semibold.ttf`. Für neue Store-Screenshots mit Action-Headlines existiert `scripts/generate_store_assets.py` (Ausgabe in `docs/store/generated/{de,en}/`). |
| Screenshots 1080×1920 | ✅ Je sieben native Kotlin-Screenshots für `de-DE` und `en-US` am 29.09. in Play eingereicht. Der [Screenshot-Workflow](https://github.com/robinrehbein/birdy/actions/workflows/store-screenshots.yml) erzeugt 24 echte Spielszenen pro Sprache; lokal liegen noch ältere Web-Bilder unter `docs/store/`. |
| Store-Texte DE/EN | ✅ Lokal auf aktuelles Pacing (90 s / 3 Runden, max. 8×/Tag, nie direkt nach freiwilligen Videos), Starter-Paket und wöchentliche Ligen synchronisiert (28.12.2026); erneuter Upload in Play Console erforderlich |
| Lokale Erinnerungen | ✅ `POST_NOTIFICATIONS` (ab Android 13, einmalig nach dem 3. Spiel) und `RECEIVE_BOOT_COMPLETED`; Alarm über `AlarmManager` (inexakt), kein Server. In der Datensicherheit **keine** zusätzliche Datenerhebung angeben; Datenschutzerklärung enthält den Abschnitt „Erinnerungen“. Auf einem Android-13-Gerät prüfen: Abfrage, Ablehnung, Ausschalter in den Einstellungen. |
| Datenschutzerklärung | ✅ Aktualisiert (28.12.2026) in `docs/privacy/index.html` (90 s / 3 Runden, max. 8×/Tag, Starter-Paket, alle Rewarded-Platzierungen, Einstellungen-Ort); live unter <https://robinrehbein.github.io/birdy/privacy/> |
| Altersdialog (AdMob) | ✅ Aktualisiert (28.12.2026): nativer Dialog in `AdMobAds.kt` für alle 10 Sprachen (`de, en, es, pt, fr, it, tr, id, ja, ko`, inkl. `in`→`id`-Mapping) lokalisiert; Verweis auf „Einstellungen“ synchronisiert |
| Angaben zur Datensicherheit für Monetarisierung | ✅ Fragebogen gespeichert und am 29.09. in der Play-Vorabprüfung sichtbar; Freigabe offen |
| **App-ID** | ✅ `de.robinrehbein.birdy` in `native/androidApp/build.gradle.kts` konfiguriert |
| **Signatur-Schlüssel** | ✅ Upload-Schlüssel lokal erstellt; Backup außerhalb des Projekts erforderlich |
| **Rechte-Check** | ⚠️ siehe „Risiken“ |
| Test auf Play-Gerät | ⚠️ Debug-APK startet im lokalen Emulator; dessen Play-Dienste sind für AdMob zu alt. Consent, Rewarded Ads und Testkäufe benötigen ein aktuelles Play-Testgerät. |

## Entscheidungen und verbleibende Schritte

1. **App-ID:** `de.robinrehbein.birdy` ist eingerichtet. Nach dem ersten Play-Upload kann die
   Paket-ID für diese App nicht mehr geändert werden.
2. **Name:** Birdy ist als App- und Store-Name vorgesehen. Vor einem öffentlichen Launch
   sollte eine Markenrecherche (DPMA/EUIPO/WIPO, Klassen 9 und 41) erfolgen.
3. **Zielgruppe:** 13 Jahre und älter wurde bestätigt und in der Play Console gespeichert.
4. **Datenschutz-URL:** Die App-spezifische GitHub-Pages-Seite ist veröffentlicht und in der
   Play Console sowie in Version 1.0.2 der App verlinkt.
5. **Geschlossener Test:** Die Kotlin-App liegt auf Alpha. Für den späteren
   Produktionszugriff fehlen mindestens 12 angemeldete Tester über 14 Tage; derzeit stehen vier
   Personen auf der Tester-Liste und laut Play-Dashboard ist eine Person beigetreten.

## Release signieren

Der Upload-Schlüssel liegt lokal unter `native/birdy-upload.jks`; die Zugangsdaten liegen in
`native/keystore.properties`. Beide Dateien sind aus Git ausgeschlossen. Erstelle ein sicheres
Backup außerhalb dieses Projekts. Bei Play App Signing kann ein verlorener Upload-Schlüssel
zurückgesetzt werden, aber das erfordert ein Verfahren über die Play Console.

```bash
keytool -list -keystore native/birdy-upload.jks -alias birdy-upload
```

Die vorhandene `native/keystore.properties` hat dieses Format:

```properties
storeFile=birdy-upload.jks
storePassword=…
keyAlias=birdy-upload
keyPassword=…
```

Dann `cd native && ./gradlew :androidApp:bundleRelease`. Das Bundle liegt unter
`native/androidApp/build/outputs/bundle/release/androidApp-release.aab`. In der Play Console
**Play App Signing** aktivieren; dann ist dein Schlüssel nur noch der Upload-Schlüssel.

Für manuelle Updates einen unbenutzten `versionCode` (per `BIRDY_VERSION_CODE`-Umgebungsvariable)
setzen; `versionName` ist fest `"2.0.0"` (`native/androidApp/build.gradle.kts`). Auch
Entwurfs-Bundles verbrauchen einen Versionscode. Die GitHub-Pipeline berechnet ihren Code aus
UTC-Tag, Workflow-Laufnummer und Versuch; damit liegt er oberhalb des am 28. September 2026
hochgeladenen Capacitor-Entwurfs `26092801`. Mehr zu Build/Signatur-Details:
[`docs/native/RELEASE.md`](native/RELEASE.md).

## Automatischer Release nach einem Merge

`.github/workflows/play-release.yml` baut nach jedem Push auf `main` (also auch nach einem
Merge) das signierte native Bundle (`native/androidApp:bundleRelease`) und veröffentlicht es im
internen Test und im geschlossenen
Alpha-Test, sobald sowohl `PLAY_PUBLISH_ENABLED` als auch
`BIRDY_MONETIZATION_RELEASE_READY` auf `true` gesetzt sind. Beide Variablen sind seit 29.09.
aktiviert. Der erste manuelle Workflow-Lauf veröffentlichte `versionCode 207250161` erfolgreich
auf `internal` und `alpha`; der nächste erfolgreiche Merge-Lauf lieferte `207250181` aus.
Jeder weitere Merge nach `main` startet den Upload automatisch.
Offener Test und Produktion sind im Workflow ausgeschlossen.

- **Optionaler Offener Test (`beta`, nur manuell):** `.github/workflows/play-release.yml` bietet
  beim manuellen Start (`workflow_dispatch`) den Schalter `publish_open_beta` (Standard: `false`).
  Automatische Pushes auf `main` veröffentlichen weiterhin ausschließlich auf `internal` und
  `alpha` – niemals auf `beta` oder `production`.
- **Store-Listing-Upload (nur manuell):** `.github/workflows/play-store-listing.yml` nutzt
  `scripts/upload_play_listing.py` und `docs/store/listing.json`, um die aktualisierten
  DE/EN-Texte, das 512×512-Icon, beide Feature-Grafiken (1024×500) und je sieben
  1080×1920-Screenshots über die Google Play Developer API hochzuladen (inklusive `dry_run`-Prüfung).

Für die Einrichtung unter **GitHub → Settings → Secrets and variables → Actions** werden diese
Repository-Secrets benötigt:

| Secret | Inhalt |
|---|---|
| `UPLOAD_KEYSTORE_BASE64` | Base64-Inhalt von `native/birdy-upload.jks` (ohne Zeilenumbrüche) |
| `UPLOAD_STORE_PASSWORD` | `storePassword` aus der lokalen `native/keystore.properties` |
| `UPLOAD_KEY_ALIAS` | `keyAlias` aus der lokalen `native/keystore.properties` |
| `UPLOAD_KEY_PASSWORD` | `keyPassword` aus der lokalen `native/keystore.properties` |
| `PLAY_SERVICE_ACCOUNT_JSON` | JSON-Schlüssel eines Dienstkontos mit Zugriff auf Birdy in der Play Console |

Das Google-Cloud-Projekt muss die **Google Play Developer API** aktiviert haben. Das Dienstkonto
braucht in der Play Console die Berechtigung, Releases für Birdy in den Test-Tracks zu erstellen
und zu veröffentlichen. Die Variable `PLAY_CLOSED_TRACK` kann den API-Namen des geschlossenen
Tracks festlegen; Standard ist `alpha`. Die Play API meldet `internal` und `alpha` als vorhandene
Tracks. Der Workflow validiert beide Tracks vor dem Commit und veröffentlicht
niemals in `production`.

Secrets und Keystore-Dateien bleiben außerhalb von Git. Nach dem Einrichten einmal den
manuellen Workflow starten und den Status in GitHub Actions und in beiden Play-Tracks prüfen.

> **Hinweis:** Die neuen Store-Texte und nativen Screenshots wurden in Play eingereicht.
> Google prüft die Änderungen noch; der öffentlich sichtbare Eintrag kann bis zur Freigabe
> die frühere Fassung zeigen. Die Dateien unter `docs/store/` dienen weiterhin als Archiv der
> alten Web-Fassung.

## Store-Eintrag – Deutsch

**Titel (max. 30):** Birdy – Wischen & Fliegen

**Kurzbeschreibung (max. 80):** Wischen, ausweichen, durchfliegen – ein Ein-Finger-Flieger in Low-Poly-3D.

**Beschreibung:**

> Flieg so weit du kannst! Birdy ist ein bunter Ein-Finger-Arcade-Flieger in Low-Poly-3D.
>
> 👆 **Wischen genügt:** Wische nach links oder rechts, um die Spur zu wechseln – tippe irgendwo
> oder wische nach oben, um zu flattern. Ein Zielring zeigt dir, ob du durch die nächste Lücke
> passt.
>
> 🌳 **Vier Zonen:** Fliege vom Stadtpark in den Herbstwald, durch den Canyon bis in den
> Blütenhain – jede Zone mit eigener Tageszeit, eigener Musik und eigenen Hindernissen:
> wandernde und atmende Lücken und grimmige Stachelkakteen, die im Takt aus den Röhren springen.
>
> 🌈 **Power-ups:** Regenbogen-Unverwundbarkeit, Münz-Magnet und Mini-Vogel.
>
> ✨ **Knapp!** Fliege haarscharf an den Röhren vorbei und hole dir Bonus-Münzen.
>
> 🎩 **Bau deinen Vogel:** In der Vogel-Werkstatt kombinierst du Farben, Muster, Hüte, Brillen
> und Schnäbel – von der Krone bis zur Propellermütze. Dazu 12 Flugspuren und sieben seltene,
> animierte Skins wie Lava, Galaxie oder Fußball.
>
> 🌍 **Neue Welten:** Schalte Winterland, Südsee, Zuckerland und Pilzwald frei, gib den Röhren ein
> neues Design und verbessere deine Power-ups.
>
> 📅 **Jeden Tag etwas Neues:** Tagesmissionen, Erfolge, wöchentliche Ligen und ein Tagesgeschenk
> mit Serien-Bonus.
>
> Kostenlos spielbar, ohne Konto. Ab 16 Jahren können zwischen Runden automatische Anzeigen
> erscheinen, sobald mindestens 90 Sekunden Flugzeit oder 3 Runden abgeschlossen sind (mindestens
> 90 Sekunden Pause dazwischen, höchstens 8× täglich, nie direkt nach freiwilligen Videos). Ein
> Einmalkauf entfernt diese dauerhaft (auch im optionalen Starter-Paket enthalten). Freiwillige
> Videoanzeigen geben Münzen, einen Style-Pass (1 Stunde Zugang zu Skins und Welten),
> Weiterfliegen (Revive), 2× Münzen, Start-Boost oder die tägliche Bonus-Kiste. Einzelne Skins,
> Welten und das Starter-Paket sind dauerhaft kaufbar.
> Eine Internetverbindung wird für Anzeigen und Käufe benötigt.

## Store listing – English

**Title:** Birdy – Swipe & Fly

**Short description:** Swipe, dodge, fly through – a one-finger low-poly 3D flyer.

**Description:**

> Fly as far as you can! Birdy is a colourful one-finger arcade flyer in low-poly 3D.
>
> 👆 **Just swipe:** swipe left or right to change lane – tap anywhere or swipe up to flap.
> A target ring shows whether you'll make the next gap.
>
> 🌳 **Four zones:** from the city park through the autumn forest and the canyon to the blossom
> grove – each with its own time of day, music and obstacles: moving and breathing gaps and
> grumpy spiky cacti that pop up on the beat.
>
> 🌈 **Power-ups:** rainbow invincibility, coin magnet and mini bird.
>
> ✨ **Close call!** Skim past the pipes for bonus coins.
>
> 🎩 **Build your bird:** mix colours, patterns, hats, glasses and beaks in the bird workshop –
> from a crown to a propeller cap. Plus 12 flight trails and seven rare animated skins such as
> lava, galaxy or football.
>
> 🌍 **New worlds:** unlock Winterland, South Seas, Candyland and Mushroom Woods, restyle the pipes
> and upgrade your power-ups.
>
> 📅 **Something new every day:** daily missions, awards, weekly leagues, and a daily gift with
> a streak bonus.
>
> Free to play, with no account required. For players aged 16+, automatic ads may appear
> between rounds after at least 90 seconds of flight time or 3 completed runs (with at least
> 90 seconds between ads, at most 8 times per day, and never immediately after an optional reward
> video). A one-time purchase removes them forever (also included in the optional Starter Pack).
> Optional video ads grant coins, a Style Pass (one hour of access to skins and worlds), a
> continue/revive, 2× coins, a start boost, or the daily bonus chest. Individual skins, worlds,
> and the Starter Pack can be bought permanently.
> Ads and purchases require an internet connection.

**Kategorie:** Spiele → Arcade.
**Tags:** Arcade, Auto-Runner, Casual.

## Datenschutz und Datensicherheit für den Monetarisierungs-Build

Die Datenschutzerklärung liegt unter <https://robinrehbein.github.io/birdy/privacy/>.

Der Play-Fragebogen wurde am 28.09.2026 mit „Datenerhebung/Weitergabe: Ja“ gespeichert und ist
am 29.09. in der Play-Veröffentlichungsübersicht unter „Änderungen, die überprüft werden“ sichtbar.
Erfasst und weitergegeben: ungefährer Standort (IP), bisherige Käufe, App-Interaktionen,
Diagnosedaten, andere App-Leistungsdaten und Geräte-/andere IDs. Übertragung verschlüsselt:
Ja. Es gibt kein Birdy-Konto und keinen eigenen Server. Die Angabe wartet auf Einreichung
über „Veröffentlichungen – Übersicht“ und muss auf einem Play-Testgerät geprüft werden.

### Quellen und geprüfte technische Fakten (28. September 2026)

- [Google Mobile Ads SDK 25.5.0: Play Data Disclosure](https://developers.google.com/admob/android/privacy/play-data-disclosure): Das SDK überträgt IP-Adresse, Nutzungsinteraktionen, Diagnosedaten und Gerätekennungen an Google für Werbung, Analyse und Betrugsprävention; Google nennt TLS für die Übertragung. Die IP kann zur ungefähren Standortbestimmung dienen.
- [Google Mobile Ads SDK: Interstitial-Anzeigen](https://developers.google.com/admob/android/interstitial) und [AdMob-Platzierungsregeln](https://support.google.com/admob/answer/6201350): Birdy lädt Interstitials vorab und zeigt sie ausschließlich am Rundenende nach der lokalen 90-Sekunden-/3-Runden-Regel (mindestens 90 s Cooldown, max. 8× pro Tag, nie direkt nach freiwilligen Belohnungsanzeigen).
- [Google UMP: Android-Integration](https://developers.google.com/admob/android/privacy): Der Consent-Status wird beim App-Start nach der lokalen Alterswahl aktualisiert; eine notwendige Nachricht wird aus der in AdMob veröffentlichten Konfiguration geladen. Die Nachricht „Birdy – EU-Einwilligung“ ist in AdMob seit 28.09. als „Veröffentlicht“ bestätigt (Englisch und Deutsch, mit Ablehnen-Option).
- [Google UMP: Nutzer unter dem Einwilligungsalter](https://developers.google.com/admob/android/privacy/gdpr) und [AdMob-Anzeigen-Targeting](https://developers.google.com/admob/android/targeting): TFUA unterdrückt den Consent-Dialog. Birdy setzt TFUA für 13–15 bei UMP und die entsprechende AdMob-Altersbehandlung `CHILD`; für 16+ nutzt es UMP ohne TFUA und die AdMob-Altersbehandlung `UNSPECIFIED`. Ohne Alterswahl lädt es keine Werbung. Die maximale Anzeigen-Einstufung bleibt G. Die Altersgruppe wird nur lokal gespeichert und ist in den Einstellungen änderbar.
- [Google Play Billing: Integration und Kaufzustände](https://developer.android.com/google/play/billing/integrate): Käufe werden über Google Play abgewickelt. Birdy fragt bestehende Käufe ab und verarbeitet lokal Produkt-ID, Token und Kaufzustand; es gibt kein Birdy-Konto und keinen eigenen Kaufserver. Käufe werden erst im Zustand `PURCHASED` freigeschaltet und anschließend bestätigt.
- Das native Manifest entfernt `com.google.android.gms.permission.AD_ID` ausdrücklich. Der Release-Merge enthält `BILLING` und `android.permission.ACCESS_ADSERVICES_AD_ID`, aber keine klassische `AD_ID`-Berechtigung. Die Play-Frage zur **klassischen Android-Werbe-ID** ist deshalb mit „Nein“ beantwortet; Gerätekennungen aus dem Ads-SDK sind im Datensicherheitsformular dennoch angegeben.

**Einstufung (IARC-Fragebogen):**
- Keine Gewalt gegen Figuren, kein Blut; der Vogel stößt nur gegen Röhren.
- Keine Interaktion zwischen Nutzern und kein Glücksspiel; optionale Käufe vorhanden.
- Erwartet: USK 0 / PEGI 3.

Lokale Erinnerungs-Benachrichtigungen (Tagesgeschenk/Serie) werden ausschließlich auf dem Gerät geplant
und angezeigt. Sie erheben und übertragen keine Daten und ändern die Angaben im Datensicherheitsformular nicht.

## Risiken beim Rechte-Check (bitte bewusst entscheiden)

| Element | Einschätzung | Stand |
|---|---|---|
| Hindernis | Die Piranha-Pflanze (rot mit weißen Punkten) ist durch einen eigenen grimmigen Stachelkaktus mit Blüte ersetzt. | erledigt |
| Grüne Röhren | Generisches Motiv, in vielen Spielen verbreitet. In Kombination mit der Pflanze aber näher an Mario. | niedrig |
| Vogel-Design | Gelber Vogel mit großen Augen und orangem Schnabel, ähnlich wie Flappy Bird. Im Spiel bleibt er (Vorgabe). Das aktualisierte Store-Icon zeigt ihn in dynamischer 3/4-Aufwärtsflug-Pose mit diagonalem Regenbogen-Schweif vor blauem Sunburst-Himmel. | reduziert |
| Wortlaut | „Flappy“ kommt in Store-Texten, README und Code nicht mehr vor. | erledigt |
| Schrift „Lilita One“ | SIL Open Font License, kommerziell nutzbar. | ok |
| Musik und Sounds | im Code erzeugt, keine fremden Samples | ok |

---

## Lokalisierte Store-Einträge & ASO-Keyword-Leitfaden (Top-10-Märkte)

Alle Titel halten das Play-Limit von **max. 30 Zeichen**, alle Kurzbeschreibungen **max. 80 Zeichen** ein.
In der Play Console werden mindestens diese 10 Store-Lokalisierungen gepflegt (passend zu `Lang.entries` und `res/values-{es,pt,fr,it,tr,in,ja,ko}/strings.xml`):

| Markt / Locale | Titel (≤ 30) | Kurzbeschreibung (≤ 80) | Primäre ASO-Keywords & Fokus |
|---|---|---|---|
| **DE** (`de-DE`) | `Birdy – Wischen & Fliegen` (25) | `Wischen, ausweichen, durchfliegen – ein Ein-Finger-Flieger in Low-Poly-3D.` (74) | `Arcade Spiel`, `Vogel Spiel`, `Ein-Finger-Spiel`, `Endlos-Flieger`, `Offline Arcade`, `Low Poly 3D`, `Highscore` |
| **EN** (`en-US`) | `Birdy – Swipe & Fly` (19) | `Swipe, dodge, fly through – a one-finger low-poly 3D flyer.` (59) | `arcade flyer`, `one finger game`, `endless bird game`, `3d dodge game`, `casual arcade`, `offline game`, `high score` |
| **ES** (`es-ES` / `es-419`) | `Birdy – Desliza y Vuela` (23) | `Desliza, esquiva y vuela en 3D: arcade rápido con un solo dedo.` (63) | `juego de pájaro`, `arcade 3d`, `juego sin internet`, `un solo dedo`, `esquivar obstáculos`, `vuelo infinito` |
| **PT-BR** (`pt-BR`) | `Birdy – Deslize e Voe` (21) | `Deslize, desvie e voe pelos canos – arcade 3D ágil com um dedo.` (64) | `jogo de passarinho`, `arcade 3d`, `jogo offline`, `um dedo`, `desviar de canos`, `jogo casual leve` |
| **FR** (`fr-FR`) | `Birdy – Glisse et Vole` (22) | `Glissez, esquivez et volez en 3D : un jeu d'arcade à un doigt.` (62) | `jeu d'oiseau`, `arcade 3d`, `jeu hors ligne`, `un seul doigt`, `réflexes`, `score infini`, `low poly` |
| **IT** (`it-IT`) | `Birdy – Scorri e Vola` (21) | `Scorri, schiva e vola tra i tubi: arcade 3D veloce con un dito.` (63) | `gioco uccello`, `arcade 3d`, `gioco offline`, `un dito`, `schiva ostacoli`, `gioco casual veloce` |
| **TR** (`tr-TR`) | `Birdy – Kaydır ve Uç` (20) | `Kaydır, kaçın ve borulardan geç – tek parmakla 3D arcade uçuş.` (63) | `kuş oyunu`, `3d arcade`, `internetsiz oyun`, `tek parmak`, `engel aşma`, `rekor kırma`, `refleks oyunu` |
| **ID** (`id`) | `Birdy – Geser & Terbang` (23) | `Geser, hindari rintangan & terbang – arcade 3D seru satu jari.` (63) | `game burung`, `arcade 3d`, `game offline ringan`, `satu jari`, `hindari pipa`, `skor tertinggi` |
| **JA** (`ja-JP`) | `Birdy – スワイプ飛行アクション` (18) | `スワイプで避けて飛ぶ！片手で遊べる爽快ローポリ3Dアーケード。` (32) | `片手ゲーム`, `鳥ゲーム`, `3Dアーケード`, `暇つぶし`, `オフラインゲーム`, `スワイプアクション`, `ハイスコア` |
| **KO** (`ko-KR`) | `Birdy – 스와이프 & 플라이` (17) | `스와이프로 피하고 날아오르자! 한 손으로 즐기는 3D 아케이드 비행.` (37) | `한손 게임`, `새 게임`, `3D 아케이드`, `킬링타임`, `오프라인 게임`, `스와이프 액션`, `최고 기록` |

### Hinweise zur Keyword-Pflege & Konversion (ASO)

- **Keine geschützten Marken in Metadaten:** Niemals „Flappy Bird“, „Mario“ oder „Crossy Road“ im Titel, in der Kurzbeschreibung oder in der Langbeschreibung verwenden (Play-Spam-/Impersonation-Richtlinie).
- **Erste 2 Zeilen der Langbeschreibung:** Die ersten ~160 Zeichen direkt vor „Mehr ansehen“ sollten den Core-Loop („Ein-Finger-Steuerung: wischen zum Spurwechsel, tippen zum Flattern“) plus Haupt-Differenziator („4 Zonen, Fever-Combo, wöchentliche Ligen & Vogel-Werkstatt“) enthalten.
- **Lokale Preis- & Feature-Synchronisation:** Store-Texte (DE/EN) sind auf die aktuelle Pacing-Regelung (90 s / 3 Runden, max. 8×/Tag, nie direkt nach freiwilligen Videos), das Starter-Paket (`birdy_starter_pack`) und wöchentliche Ligen synchronisiert; bei den übrigen 8 Store-Lokalisierungen in der Play Console nachziehen.
- **Asset-Pipeline:** Store-Screenshots mit lokalisierten Action-Headlines über `python3 scripts/generate_store_assets.py` erzeugen (siehe auch [`docs/ASO_GROWTH.md`](ASO_GROWTH.md)).

---

## Checkliste: Kommerzielle Lizenz & Marken-Schutz (vor Public Launch)

- [ ] **Markenrecherche „Birdy“ abschließen:**
  - [ ] Recherche beim **DPMA** (DE), **EUIPO** (EU) und **WIPO Global Brand Database** (US/Intl.) für die Nizza-Klassen **9** (Computerspiele/Apps) und **41** (Online-Spiele/Unterhaltung).
  - [ ] Prüfen, ob ältere verwechslungsfähige Marken für mobile Arcade-/Vogelspiele existieren; bei Konfliktrisiko rechtzeitig Untertitel-Marke (z. B. *Birdy: Sky Lanes*) oder Namens-Pivot vorbereiten.
  - [ ] Dokumentation der Recherche-Ergebnisse inkl. Datum archivieren.
- [ ] **Kommerzielle Lizenz-Strategie bereinigen:**
  - [ ] Aktuell liegt im Repository-Root eine **MIT-Lizenz** (`README.md`). Vor einem kommerziellen Top-100-Push entscheiden:
    1. Proprietären/neuen Code (Monetarisierung, Ligen, Live-Ops, finale UI-Assets) in ein privates Repo oder unter eigene kommerzielle Lizenz stellen, damit keine 1:1-Klone im Store erscheinen.
    2. Drittlizenzen sauber trennen und behalten: `Lilita One` & `Fredoka` unter **SIL OFL 1.1** (`native/licenses/OFL.txt`, `docs/ASSETS.md`), Kotlin/Compose/AdMob/Play-Billing-Abhängigkeiten gemäß deren Lizenzbedingungen.
- [ ] **Store- & Policy-Abschlussprüfung:**
  - [ ] `app-ads.txt` unter `https://robinrehbein.github.io/app-ads.txt` aktiv und mit AdMob-Publisher-ID verknüpft.
  - [ ] Datenschutzerklärung (`https://robinrehbein.github.io/birdy/privacy/`) deckt Analytics/Crashlytics, AdMob/Mediation und Play Billing in DE + EN (und ggf. Links für weitere Märkte) ab.
  - [ ] Play-Datensicherheit, Alterszielgruppe (13+ / 16+ für Ads) und `AD_ID`-Deklaration stimmen mit dem Release-AAB überein.

