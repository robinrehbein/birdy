# Birdy – Goal: Top 100 & Monetarisierung

**Zielbild:** Mit **Birdy** (`de.robinrehbein.birdy`) in die **Top 100** (z. B. Google Play *Arcade Free DE* als Sprungbrett für weitere Märkte) aufsteigen und planbar Einnahmen über Werbung + In-App-Käufe erzielen (`LTV > CPI` bzw. profitables organisches Wachstum).

---

## Ziel-KPIs (Benchmarks vor Skalierung)

Bevor Marketing-Budget oder ein großer Push gestartet wird, sollten diese Kennzahlen messbar erreicht sein:

| Kennzahl | Zielwert | Bedeutung |
| --- | --- | --- |
| **Day-1-Retention (D1)** | ≥ 35–40 % | Spieler kommen am nächsten Tag zurück |
| **Day-7-Retention (D7)** | ≥ 10–15 % | Langzeitmotivation trägt über die erste Woche |
| **Ø Spielzeit Tag 0** | ≥ 10–15 Min. | Ausreichend Runden für Ad-Impressions & Progression |
| **Tutorial-Completion** | ≥ 85 % | Kaum Abbrüche in den ersten 30 Sekunden |
| **Store-Rating** | ≥ 4,5 ★ | Hohe organische Conversion & Algorithmus-Rückenwind |
| **Crash-Free Sessions** | ≥ 99,5 % | Technische Stabilität über alle Android-Geräte |
| **Unit Economics (Paid UA)** | `LTV (30d) > CPI` | Skalierbarkeit ohne Verlustgeschäft |

---

## Phase 1 – Launch-Blocker, Recht & Messbarkeit

Ohne Produktionszugang, funktionierende Live-Ads und Telemetrie lässt sich weder optimieren noch wachsen.

- [ ] **Produktionsfreigabe Google Play:** Mindestens 12 angemeldete Tester für 14 Tage im geschlossenen Test organisieren (aktuell laut `docs/STORE.md` 1/12 angemeldet) und Produktions-Track freischalten.
- [ ] **Echtgeräte-Abnahme Monetarisierung:** Play Billing (`PURCHASED`, Wiederherstellung, Pending/Erstattungen), UMP-Consent, Rewarded Ads, Interstitials und Datensicherheitsangaben auf einem echten Play-Gerät testen (`docs/MONETIZATION.md`).
- [ ] **AdMob-Verknüpfung abschließen:** App in AdMob mit dem Play-Store-Eintrag verknüpfen und Überprüfung abschließen, damit Live-Anzeigen ausgeliefert werden.
- [ ] **Firebase Analytics & Crashlytics integrieren** (`native/androidApp/build.gradle.kts` + Plattform-Bridge):
  - `tutorial_start`, `tutorial_complete`
  - `run_start`, `run_end` (`score`, `duration_sec`, `zone`, `death_cause`)
  - `revive_offered`, `revive_accepted`, `revive_declined`
  - `ad_impression` (`ad_type`, `placement`), `iap_purchase` (`product_id`)
  - `shop_open`, `skin_unlocked`
- [ ] **Marken- & Lizenz-Risiko klären:**
  - Markenrecherche für „Birdy“ (DPMA/EUIPO, Klassen 9 und 41 – siehe `docs/STORE.md`).
  - Kommerzielle Lizenz-Strategie festlegen: Das Repo steht aktuell unter MIT (`README.md`); für einen kommerziellen Top-100-Push sollte neuer/kommerzieller Code nicht ungeschützt als 1:1-Klon-Vorlage offen bleiben.

---

## Phase 2 – Gameplay, Game Feel & 3D-Lesbarkeit

In den ersten 10–30 Sekunden entscheidet sich der CPI und die D1-Retention.

- [ ] **Zero-Friction-FTUE (First Time User Experience):**
  - System-`AlertDialog` zur Altersabfrage und UMP-Consent (`AdMobAds.kt`) **erst nach der ersten Tutorial-Runde** anzeigen; vorher keine Ads initialisieren. Der Spieler startet direkt in den Flug.
  - „Später“-Option im Altersdialog (`AdMobAds.kt`) entschärfen, sodass sie Ads nicht dauerhaft stilllegt, ohne dass der Nutzer versteht warum.
- [ ] **Steuerung (Swipe vs. Flap) verfeinern:**
  - In `GameSimulation.kt` löst `pointerDown()` sofort `flap()` (inkl. Flap-Sound) aus, bevor `swipe()` den Zug in einen Spurwechsel korrigiert. Touch-Handling so abstimmen, dass Spurwechsel sauberer und ohne irritierenden Fehl-Flap-Sound wirken.
  - Input-Buffering für schnelle aufeinanderfolgende Spurwechsel prüfen, damit sich das Ausweichen im Late-Game (hohes Tempo ab Punkt 40) knackig anfühlt.
- [ ] **3D-Tiefenwahrnehmung verbessern:**
  - Stärkere visuelle Trennung zwischen der **nächsten aktiven Röhrenreihe** und dahinterliegenden Reihen (z. B. stärkerer Distanznebel / Entsättigung weiter hinten, klareres Highlight an der nächsten offenen Lücke).
  - Zielring (rot/grün) so skalieren/positionieren, dass er auch vor bunten Zonen und Kakteen sofort lesbar bleibt.
- [ ] **HUD & Sichtfeld aufräumen (`HudScreen.kt`):**
  - Zonen-Banner (z. B. „Zone 3 Canyon“) aus der zentralen Flugbahn/Röhren-Sichtlinie ins obere Drittel verschieben.
  - Sichtbaren **Pause-Button** im HUD ergänzen (aktuell nur über System-Zurück-Taste erreichbar).
  - Dünnen **Zonen-Fortschrittsbalken** oben integrieren, damit der Spieler stets sieht, wie nah der nächste Münzregen/Zonenwechsel ist.
- [ ] **Combo- & Fever-Loop ausbauen (`Playing.kt`):**
  - Die vorhandene `nearChain` („Knapp!“, `Tuning.NEAR_MISS`) zu einem sichtbaren **Score-/Münz-Multiplikator** (`×2`, `×3`, `×5`) mit Fever-Feedback (Partikel, Kamera-Zoom/Speedlines, steigende Audio-Intensität) ausbauen.

---

## Phase 3 – UI/UX-Polish & Retention-Loops

Aus einem guten Arcade-Prototyp eine marktreife, klebende Game-UX machen.

- [ ] **Startmenü entschlacken & inszenieren (`StartMenuScreen.kt`):**
  - Den Vogel im Startmenü wie im Shop in einer **ansprechenden 3/4-Frontansicht** zeigen (statt von hinten auf einer gelben Bahn), mit weichem Kameraschwenk hinter den Vogel beim Spielstart.
  - Überladenes Panel mit 3 Text-Missionen + Geschenkbalken durch einen luftigen Hero-Screen ersetzen: großer **PLAY**-CTA, kompakte Icon-Badges für **Tagesmissionen** / **Tagesgeschenk** (mit Notification-Dot) und ein **Settings-Modal** (Sprache, Datenschutz, Altersgruppe, Erinnerungen).
- [ ] **Visuelle UI-Palette & Juice modernisieren:**
  - Khaki/Beige-Panels über dem sandgelben Boden durch kontrastreichere, modernere Karten/Farben mit klarer Typo-Hierarchie ersetzen.
  - Mikro-Animationen ergänzen: Button-Bounce auf Tap, Münz-Flug-Animation ins Wallet, klareres Feedback bei Missionsabschluss.
- [ ] **Shop-Struktur vereinfachen (`ShopScreen.kt`):**
  - 10 Tabs + bis zu 7 untereinander gestapelte Buttons reduzieren (z. B. 4 klare Hauptbereiche: **Vogel-Werkstatt** mit Sub-Pills für Farbe/Muster/Kopf/Augen/Schnabel, **Welten & Effekte**, **Power-Ups**, **Deals / Werbefrei**).
- [ ] **Revive-UX korrigieren (`ReviveScreen.kt`, `GameSimulation.kt`, `Tuning.kt`):**
  - Bedingung `REVIVE_MIN_BEST = 10` und `>= 80 %` Rekord lockern, damit auch neue Spieler in den ersten Sessions ein Revive erleben.
  - Countdown von `3.0 s` (`REVIVE_OFFER_TIME`) auf `5–6 s` erhöhen und `0,6 s` Input-Lock einbauen.
  - **Hintergrund-Tap zum Ablehnen entfernen** (aktuell schließt jeder reflexartige Tipp auf den Screen das Revive-Angebot sofort versehentlich).
  - Faire Regelung für `birdy_remove_ads`-Käufer: Revive nicht allein an `100` Münzen koppeln (`REVIVE_COINS`), sondern z. B. 1 Gratis-Revive pro Tag oder freiwillige Ad-Option prüfen, damit zahlende Nutzer keinen Nachteil spüren.
- [ ] **Langzeit-Progression & Social Hooks:**
  - Power-Up-Upgrades über Level 3 (`Catalog.UPGRADE_MAX`) hinaus erweitern, um einen nachhaltigen Münz-Sink zu schaffen.
  - **Score-Share-Card** direkt auf dem `GameOverScreen.kt` („Schlag meinen Rekord von X!“ + Store-Link).
  - **Wöchentliche Ligen / Google Play Leaderboards** einführen.
  - **Google Play In-App Review** direkt nach dem 2. oder 3. neuen Highscore triggern.

---

## Phase 4 – Monetarisierung auf Marktniveau

Aktuell verschenkt die Konfiguration erheblichen Umsatz pro aktivem Nutzer (ARPDAU).

- [ ] **Interstitial-Pacing per A/B-Test optimieren (`InterstitialPacing.kt`):**
  - Aktuell greift erst nach **5 Minuten Flugzeit** ein Interstitial (max. 3/Tag). Über Firebase/Remote-Config testen: z. B. erstes Interstitial ab Runde 3 oder 60–90 s Spielzeit mit ~60–90 s Cooldown (nie direkt nach einer Rewarded Ad), während D1-Retention überwacht wird.
- [ ] **Zusätzliche optionale Rewarded-Placements:**
  - Optionales **Start-Power-Up** (z. B. Start-Magnet oder Regenbogen für 1 Video) oder tägliche Bonus-Kiste im Startmenü.
- [ ] **Starter-Pack (IAP) einführen:**
  - Einmaliges Einstiegsangebot (z. B. **Werbefrei + exklusiver Vogel + Start-Münzen** für ~3,99 €), da Bundles deutlich besser konvertieren als rein kosmetische Einzelskins.
- [ ] **Ad-Mediation & eCPM-Optimierung:**
  - Statt alleinigem AdMob (`AdMobAds.kt`) **Mediation / Bidding** (AppLovin MAX, Unity LevelPlay oder AdMob Mediation mit mehreren Netzwerken) einbinden.
  - `AD_ID`-Entfernung im `AndroidManifest.xml` sowie `MAX_AD_CONTENT_RATING_G` (`AdMobAds.kt`) für die 16+-Zielgruppe im Einklang mit Google-Play-Richtlinien prüfen, um Fill-Rate und eCPM nicht unnötig zu deckeln.

---

## Phase 5 – Wachstum, ASO, Lokalisierung & iOS

Ohne Traffic gibt es keine Top 100 – egal wie gut das Spiel ist.

- [ ] **Top-100-Traffic-Strategie umsetzen (Fokus wählen):**
  - *Organisch (0 € Budget):* 30–60 Tage lang täglich 10–20 s Gameplay-Clips auf **TikTok, YouTube Shorts und Instagram Reels** („99 % scheitern bei Punkt 40“, Kaktus-Fails im Takt, absurde Vogel-Kombis, „Build-in-Public: Solo-Dev auf dem Weg in die Top 100“).
  - *Paid UA (mit Testbudget):* 5–10 unterschiedliche Video-Creatives (starker Hook in den ersten 3 Sekunden) über Google App Campaigns / TikTok Ads testen; erst skalieren, wenn `LTV > CPI` nachgewiesen ist.
  - *Publisher-Check:* Mit verifizierten D1/D7-Zahlen und 3–5 starken Creatives bei Publishern pitchen, falls kein eigenes Skalierungsbudget vorhanden ist.
- [ ] **ASO (App Store Optimization):**
  - Knackiges **15–30 s Store-Promo-Video** erstellen.
  - Neue native Store-Screenshots mit großen, klaren Action-Headlines statt reiner Roh-Screenshots.
  - **Google Play Store Listing Experiments** für App-Icon und ersten Screenshot laufend testen.
- [ ] **Lokalisierung ausbauen:**
  - Von DE/EN auf mindestens **ES, PT-BR, FR, IT, TR, ID, JA, KO** erweitern (Store-Eintrag + In-Game-Strings).
- [ ] **iOS-Launch (`docs/native/IOS.md`):**
  - Bestehenden `shared`-KMP-Kern für iOS (`StoreKit 2`, `AdMob iOS + UMP`) ausrollen – iOS liefert typischerweise deutlich höhere eCPMs und stärkere IAP-Umsätze.
