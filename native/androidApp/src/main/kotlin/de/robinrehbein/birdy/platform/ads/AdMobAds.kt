package de.robinrehbein.birdy.platform.ads

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.widget.Toast
import androidx.core.content.edit
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AgeRestrictedTreatment
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import de.robinrehbein.birdy.platform.Ads
import de.robinrehbein.birdy.platform.AdsStatus
import de.robinrehbein.birdy.platform.RewardKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Ad-unit ids (platform.md §1.6, `BirdyAdsPlugin.java:27-29`). */
private const val TEST_UNIT = "ca-app-pub-3940256099942544/5224354917"
private const val LIVE_COINS_UNIT = "ca-app-pub-1786159152036324/7854280106"
private const val LIVE_PASS_UNIT = "ca-app-pub-1786159152036324/8020434087"
private const val TEST_INTERSTITIAL_UNIT = "ca-app-pub-3940256099942544/1033173712"
private const val LIVE_INTERSTITIAL_UNIT = "ca-app-pub-1786159152036324/6477156238"

/**
 * Port of `ads.js` + `BirdyAdsPlugin.java` (platform.md §1) onto the Google Mobile Ads SDK + UMP.
 * All calls run on the UI thread, as the Java plugin did. [activity] resolves the current
 * Activity needed to show a consent form or a rewarded ad; a null result (e.g. called after the
 * Activity was destroyed) is treated like "not shown yet" and simply skipped, matching the JS
 * behaviour of never crashing when ads aren't available.
 */
class AdMobAds(
    private val context: Context,
    private val isDebug: Boolean,
    private val activity: () -> Activity?,
) : Ads {
    private val state = MutableStateFlow(AdsStatus())
    override val status: StateFlow<AdsStatus> = state

    private val rewardedAds = HashMap<RewardKind, RewardedAd>()
    private val loading = HashSet<RewardKind>()
    private var interstitial: InterstitialAd? = null
    private var loadingInterstitial = false
    private var consent: ConsentInformation? = null
    private var initialized = false
    private var disabledForSession = false
    private var deferredThisSession = false
    private var ageDialogShowing = false
    private val agePreferences = context.getSharedPreferences("birdy_ad_age", Context.MODE_PRIVATE)

    /** True once [init] has run and at least one consent/SDK setup path has begun. */
    val isConsentFlowStarted: Boolean get() = consent != null || initialized || deferredThisSession

    override fun init() {
        if (disabledForSession) return
        val age = agePreferences.getString("group", null)
        if (age == null) {
            if (!deferredThisSession) showAgeDialog(firstRun = true)
            return
        }
        startForAge(age)
    }

    /** The locally selected age group can be changed without sharing a birth date. */
    fun showAgeSettings() = showAgeDialog(firstRun = false)

    private fun showAgeDialog(firstRun: Boolean) {
        if (ageDialogShowing) return
        val act = activity()?.takeUnless { it.isFinishing || it.isDestroyed } ?: return
        val copy = ageDialogCopy(context.resources.configuration.locales[0].language)
        ageDialogShowing = true
        val choose: (String) -> Unit = { chosen ->
            val previous = agePreferences.getString("group", null)
            deferredThisSession = false
            agePreferences.edit { putString("group", chosen) }
            if (firstRun) {
                startForAge(chosen)
            } else if (chosen != previous) {
                // Previously loaded ads must never be shown with the wrong age treatment.
                disabledForSession = true
                rewardedAds.clear()
                interstitial = null
                publishStatus()
                act.recreate()
            }
        }
        val deferOnFirstRun: () -> Unit = {
            if (firstRun) {
                deferredThisSession = true
                Toast.makeText(act, copy.deferredToast, Toast.LENGTH_LONG).show()
                publishStatus()
            }
        }
        AlertDialog.Builder(act)
            .setTitle(copy.title)
            .setMessage(copy.message)
            .setNegativeButton("13–15") { _, _ -> choose("13-15") }
            .setPositiveButton("16+") { _, _ -> choose("16+") }
            .setNeutralButton(if (firstRun) copy.later else copy.cancel) { _, _ -> deferOnFirstRun() }
            .setOnCancelListener { deferOnFirstRun() }
            .setOnDismissListener { ageDialogShowing = false }
            .show()
    }

    private data class AgeDialogCopy(
        val title: String,
        val message: String,
        val later: String,
        val cancel: String,
        val deferredToast: String,
    )

    private fun ageDialogCopy(language: String): AgeDialogCopy = when (language) {
        "de" -> AgeDialogCopy(
            title = "Altersgruppe für Werbung",
            message = "Ab 16 zeigt Birdy nach längerer Spielzeit gelegentlich eine Anzeige zwischen Runden. Freiwillige Belohnungsanzeigen bleiben verfügbar.\n\nOhne Auswahl bleiben alle Anzeigen (auch freiwillige Belohnungen) deaktiviert. Du kannst dies jederzeit in den Einstellungen unter „Altersgruppe“ ändern.",
            later = "Später (Ads aus)",
            cancel = "Abbrechen",
            deferredToast = "Keine Altersgruppe gewählt – Anzeigen bleiben vorerst aus. Jederzeit in den Einstellungen unter „Altersgruppe“ änderbar.",
        )
        "es" -> AgeDialogCopy(
            title = "Grupo de edad para anuncios",
            message = "A partir de 16 años, Birdy muestra ocasionalmente un anuncio entre rondas tras jugar un rato. Los anuncios de recompensa opcionales siguen disponibles.\n\nSin elección, todos los anuncios (incluidas las recompensas opcionales) permanecen desactivados. Puedes cambiarlo en cualquier momento en Ajustes en «Grupo de edad».",
            later = "Más tarde (sin anuncios)",
            cancel = "Cancelar",
            deferredToast = "No se eligió grupo de edad: los anuncios siguen desactivados. Cámbialo en Ajustes en «Grupo de edad».",
        )
        "pt" -> AgeDialogCopy(
            title = "Faixa etária para anúncios",
            message = "A partir de 16 anos, Birdy exibe ocasionalmente um anúncio entre rodadas após algum tempo de jogo. Os anúncios de recompensa opcionais continuam disponíveis.\n\nSem escolha, todos os anúncios (incluindo recompensas opcionais) ficam desativados. Você pode alterar isso quando quiser em Configurações em “Faixa etária”.",
            later = "Depois (sem anúncios)",
            cancel = "Cancelar",
            deferredToast = "Nenhuma faixa etária escolhida — anúncios desativados por enquanto. Altere em Configurações em “Faixa etária”.",
        )
        "fr" -> AgeDialogCopy(
            title = "Tranche d'âge pour les publicités",
            message = "À partir de 16 ans, Birdy affiche parfois une publicité entre deux parties après un moment de jeu. Les publicités à récompense facultatives restent disponibles.\n\nSans choix, toutes les publicités (y compris les récompenses facultatives) restent désactivées. Vous pouvez modifier cela à tout moment dans Paramètres sous « Tranche d'âge ».",
            later = "Plus tard (pubs désactivées)",
            cancel = "Annuler",
            deferredToast = "Aucune tranche d'âge choisie — publicités désactivées pour l'instant. Modifiable dans Paramètres sous « Tranche d'âge ».",
        )
        "it" -> AgeDialogCopy(
            title = "Fascia d'età per gli annunci",
            message = "Dai 16 anni, Birdy mostra occasionalmente un annuncio tra una partita e l'altra dopo un po' di gioco. Gli annunci premio facoltativi restano disponibili.\n\nSenza una scelta, tutti gli annunci (inclusi i premi facoltativi) restano disattivati. Puoi cambiare questa opzione in qualsiasi momento in Impostazioni sotto «Fascia d'età».",
            later = "Più tardi (annunci off)",
            cancel = "Annulla",
            deferredToast = "Nessuna fascia d'età scelta: annunci disattivati per ora. Modificabile in Impostazioni sotto «Fascia d'età».",
        )
        "tr" -> AgeDialogCopy(
            title = "Reklamlar için yaş grubu",
            message = "16 yaş ve üzeri için Birdy, belirli bir oyun süresinden sonra turlar arasında zaman zaman reklam gösterir. İsteğe bağlı ödüllü reklamlar kullanılabilir kalır.\n\nSeçim yapılmazsa tüm reklamlar (isteğe bağlı ödüller dahil) kapalı kalır. Bunu istediğin zaman Ayarlar içindeki “Yaş grubu” bölümünden değiştirebilirsin.",
            later = "Sonra (reklam kapalı)",
            cancel = "İptal",
            deferredToast = "Yaş grubu seçilmedi — reklamlar şimdilik kapalı. Ayarlar içindeki “Yaş grubu” bölümünden değiştirebilirsin.",
        )
        "id", "in" -> AgeDialogCopy(
            title = "Kelompok usia untuk iklan",
            message = "Untuk usia 16+, Birdy sesekali menampilkan iklan di antara ronde setelah bermain beberapa saat. Iklan hadiah opsional tetap tersedia.\n\nTanpa pilihan, semua iklan (termasuk hadiah opsional) tetap nonaktif. Kamu bisa mengubahnya kapan saja di Pengaturan pada bagian “Kelompok usia”.",
            later = "Nanti (iklan nonaktif)",
            cancel = "Batal",
            deferredToast = "Belum ada kelompok usia dipilih — iklan nonaktif sementara. Ubah kapan saja di Pengaturan pada bagian “Kelompok usia”.",
        )
        "ja" -> AgeDialogCopy(
            title = "広告の年齢層",
            message = "16歳以上では、しばらくプレイするとラウンド間に広告が表示されることがあります。任意のリワード広告は引き続き利用できます。\n\n未選択の場合、すべての広告（任意のリワードを含む）はオフになります。この設定はいつでも設定の「年齢層」から変更できます。",
            later = "あとで（広告オフ）",
            cancel = "キャンセル",
            deferredToast = "年齢層が未選択のため、広告はオフのままです。設定の「年齢層」からいつでも変更できます。",
        )
        "ko" -> AgeDialogCopy(
            title = "광고 연령대 설정",
            message = "16세 이상인 경우 일정 시간 플레이 후 라운드 사이에 광고가 가끔 표시됩니다. 선택형 보상 광고는 계속 이용할 수 있습니다.\n\n선택하지 않으면 모든 광고(선택형 보상 포함)가 꺼진 상태로 유지됩니다. 설정의 ‘연령대’에서 언제든지 변경할 수 있습니다.",
            later = "나중에 (광고 끄기)",
            cancel = "취소",
            deferredToast = "연령대를 선택하지 않아 광고가 꺼진 상태로 유지됩니다. 설정의 ‘연령대’에서 언제든지 변경할 수 있습니다.",
        )
        else -> AgeDialogCopy(
            title = "Age group for ads",
            message = "At 16+, Birdy occasionally shows an ad between rounds after extended play. Optional reward ads remain available.\n\nWithout a choice, all ads (including optional rewards) remain off. You can change this anytime in Settings under “Age group”.",
            later = "Later (ads off)",
            cancel = "Cancel",
            deferredToast = "No age group chosen — ads stay off for now. Change anytime in Settings under “Age group”.",
        )
    }

    private fun startForAge(age: String) {
        if (disabledForSession) return
        val underAge = age == "13-15"
        MobileAds.setRequestConfiguration(
            RequestConfiguration.Builder()
                .setAgeRestrictedTreatment(if (underAge) AgeRestrictedTreatment.CHILD else AgeRestrictedTreatment.UNSPECIFIED)
                .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                .build()
        )
        val info = UserMessagingPlatform.getConsentInformation(context)
        consent = info
        val params = ConsentRequestParameters.Builder().setTagForUnderAgeOfConsent(underAge).build()
        val act = activity()
        if (act == null) {
            startAdsIfAllowed()
            return
        }
        info.requestConsentInfoUpdate(
            act,
            params,
            {
                // Re-resolve after the network round trip: the Activity may be gone by now.
                val current = activity()?.takeUnless { it.isFinishing || it.isDestroyed }
                if (current == null) {
                    startAdsIfAllowed()
                } else {
                    runCatching {
                        UserMessagingPlatform.loadAndShowConsentFormIfRequired(current) { startAdsIfAllowed() }
                    }.onFailure { startAdsIfAllowed() }
                }
            },
            { startAdsIfAllowed() },
        )
    }

    /**
     * The loaded ad behind a [RewardKind]: the game-over x2 bonus reuses the coin ad, the revive
     * keeps its own preloaded instance (so a revive never eats the shop's coin ad).
     */
    private fun adSlot(kind: RewardKind): RewardKind = when (kind) {
        RewardKind.Coins, RewardKind.DoubleCoins -> RewardKind.Coins
        RewardKind.Pass -> RewardKind.Pass
        RewardKind.Revive -> RewardKind.Revive
        RewardKind.StartBoost -> RewardKind.StartBoost
        RewardKind.DailyBox -> RewardKind.DailyBox
    }

    override fun showRewarded(kind: RewardKind, onResult: (earned: Boolean) -> Unit) {
        val unit = adSlot(kind)
        val act = activity()
        // Pop the ad regardless of outcome (platform.md §1.6 `showRewarded` step 2): a failed
        // show must not leave a stale ad instance around.
        val ad = rewardedAds.remove(unit)
        publishStatus()
        val allowed = consent?.canRequestAds() == true
        if (ad == null || !allowed || act == null || disabledForSession) {
            onResult(false)
            return
        }
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                onResult(earned)
                loadRewarded(unit)
            }

            override fun onAdFailedToShowFullScreenContent(p0: com.google.android.gms.ads.AdError) {
                onResult(false)
                loadRewarded(unit)
            }
        }
        ad.setImmersiveMode(true)
        ad.show(act) { earned = true }
    }

    override fun showInterstitial(onResult: (shown: Boolean) -> Unit) {
        val act = activity()
        val ad = interstitial
        interstitial = null
        publishStatus()
        if (ad == null || act == null || act.isFinishing || act.isDestroyed || !interstitialAllowed()) {
            onResult(false)
            return
        }
        var reported = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                reported = true
                onResult(true)
            }

            override fun onAdDismissedFullScreenContent() {
                if (!reported) onResult(false)
                loadInterstitial()
            }

            override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                if (!reported) onResult(false)
                loadInterstitial()
            }
        }
        ad.setImmersiveMode(true)
        ad.show(act)
    }

    override fun showPrivacyOptions() {
        val info = consent ?: return
        val act = activity() ?: return
        if (info.privacyOptionsRequirementStatus != ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) return
        UserMessagingPlatform.showPrivacyOptionsForm(act) { startAdsIfAllowed() }
    }

    private fun startAdsIfAllowed() {
        val info = consent
        if (disabledForSession || info == null || !info.canRequestAds()) {
            publishStatus()
            return
        }
        if (initialized) {
            loadAllRewarded()
            loadInterstitial()
            publishStatus()
            return
        }
        MobileAds.initialize(context) {
            initialized = true
            loadAllRewarded()
            loadInterstitial()
            publishStatus()
        }
    }

    private fun loadAllRewarded() {
        for (slot in RewardKind.entries.map(::adSlot).distinct()) loadRewarded(slot)
    }

    /** Also called opportunistically from [showRewarded]/status reads, mirroring `getStatus()`. */
    private fun loadRewarded(kind: RewardKind) {
        val info = consent
        if (disabledForSession || !initialized || info == null || !info.canRequestAds()) return
        if (rewardedAds.containsKey(kind) || loading.contains(kind)) return
        loading += kind
        val unit = if (isDebug) TEST_UNIT else when (adSlot(kind)) {
            // Revive, x2 bonus, StartBoost, and DailyBox reuse the coin reward's AdMob unit ID
            // while keeping dedicated preloaded instances for StartBoost, DailyBox, and Revive.
            RewardKind.Coins, RewardKind.Revive, RewardKind.DoubleCoins, RewardKind.StartBoost, RewardKind.DailyBox -> LIVE_COINS_UNIT
            RewardKind.Pass -> LIVE_PASS_UNIT
        }
        RewardedAd.load(context, unit, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) {
                loading -= kind
                if (!disabledForSession) rewardedAds[kind] = ad
                publishStatus()
            }

            override fun onAdFailedToLoad(error: com.google.android.gms.ads.LoadAdError) {
                loading -= kind
                // No retry/backoff here (platform.md §1.6): the next getStatus()/showRewarded
                // round trip (below) is what retries.
            }
        })
    }

    private fun interstitialAllowed(): Boolean = !disabledForSession &&
        agePreferences.getString("group", null) == "16+" && consent?.canRequestAds() == true

    private fun loadInterstitial() {
        if (!initialized || !interstitialAllowed() || interstitial != null || loadingInterstitial) return
        loadingInterstitial = true
        val unit = if (isDebug) TEST_INTERSTITIAL_UNIT else LIVE_INTERSTITIAL_UNIT
        InterstitialAd.load(context, unit, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) {
                loadingInterstitial = false
                if (interstitialAllowed()) interstitial = ad
                publishStatus()
            }

            override fun onAdFailedToLoad(error: com.google.android.gms.ads.LoadAdError) {
                loadingInterstitial = false
            }
        })
    }

    private fun publishStatus() {
        // Every status read is also a load-retry trigger, like the Java plugin's getStatus().
        loadAllRewarded()
        loadInterstitial()
        val allowed = !disabledForSession && consent?.canRequestAds() == true
        state.value = AdsStatus(
            supported = true,
            ready = RewardKind.entries.filter { allowed && rewardedAds.containsKey(adSlot(it)) }.toSet(),
            interstitialReady = interstitialAllowed() && interstitial != null,
            privacyOptionsRequired = consent?.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED,
        )
    }
}
