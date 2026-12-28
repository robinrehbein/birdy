package de.robinrehbein.birdy.game.loop

import de.robinrehbein.birdy.audio.GameAudio
import de.robinrehbein.birdy.audio.MusicMode
import de.robinrehbein.birdy.audio.Sfx
import de.robinrehbein.birdy.engine.RenderBackend
import de.robinrehbein.birdy.engine.scene.PerspectiveCamera
import de.robinrehbein.birdy.engine.scene.Scene
import de.robinrehbein.birdy.game.GameEvent
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.GameSimulation
import de.robinrehbein.birdy.game.GameOverUi
import de.robinrehbein.birdy.game.Menu
import de.robinrehbein.birdy.game.PowerType
import de.robinrehbein.birdy.game.ReviveOffer
import de.robinrehbein.birdy.game.ReviveUi
import de.robinrehbein.birdy.game.RevivePay
import de.robinrehbein.birdy.game.RunSummary
import de.robinrehbein.birdy.game.ShopTab
import de.robinrehbein.birdy.game.ShopUi
import de.robinrehbein.birdy.game.ButtonUi
import de.robinrehbein.birdy.game.Tuning
import de.robinrehbein.birdy.game.StartMenuUi
import de.robinrehbein.birdy.game.AchievementsUi
import de.robinrehbein.birdy.game.ThumbnailUi
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.game.UiEffect
import de.robinrehbein.birdy.game.UiState
import de.robinrehbein.birdy.game.WorldConst
import de.robinrehbein.birdy.game.jsName
import de.robinrehbein.birdy.game.jsRound
import de.robinrehbein.birdy.meta.Kind
import de.robinrehbein.birdy.meta.LeagueStanding
import de.robinrehbein.birdy.meta.LocalProgressRepository
import de.robinrehbein.birdy.meta.ContentTexts
import de.robinrehbein.birdy.meta.ZoneBiome
import de.robinrehbein.birdy.meta.PipeItem
import de.robinrehbein.birdy.meta.ProgressData
import de.robinrehbein.birdy.meta.ProgressRepository
import de.robinrehbein.birdy.meta.Settings
import de.robinrehbein.birdy.meta.SkinItem
import de.robinrehbein.birdy.meta.Strings
import de.robinrehbein.birdy.meta.TrailItem
import de.robinrehbein.birdy.meta.WeeklyLeague
import de.robinrehbein.birdy.meta.WorldItem
import de.robinrehbein.birdy.platform.AdsStatus
import de.robinrehbein.birdy.platform.BillingStatus
import de.robinrehbein.birdy.platform.PlatformServices
import de.robinrehbein.birdy.platform.ReviewGate
import de.robinrehbein.birdy.platform.RewardKind
import de.robinrehbein.birdy.platform.StorageKeys
import de.robinrehbein.birdy.platform.ads.InterstitialPacing
import de.robinrehbein.birdy.platform.purchase.ProductIds
import de.robinrehbein.birdy.view.FrameInfo
import de.robinrehbein.birdy.view.SceneView
import de.robinrehbein.birdy.view.bird.BirdLook
import de.robinrehbein.birdy.view.bird.BirdView
import de.robinrehbein.birdy.view.fx.Bursts
import de.robinrehbein.birdy.view.fx.FxView
import de.robinrehbein.birdy.view.thumb.ThumbnailRenderer
import de.robinrehbein.birdy.view.world.Biome
import de.robinrehbein.birdy.view.world.PipePreview
import de.robinrehbein.birdy.view.world.WorldPicks
import de.robinrehbein.birdy.view.world.WorldView
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** The visual layers the game drives besides generic [SceneView]s (all optional for tests). */
open class GameViews(
    val world: WorldView? = null,
    val bird: BirdView? = null,
    val fx: FxView? = null,
    val thumbs: ThumbnailRenderer? = null,
) {
    /** Updated in this order every frame (open: the frame-cost probe measures between the layers). */
    open val layers: List<SceneView> = listOfNotNull(world, bird, fx)
}

/**
 * Everything main.js does around the simulation once storage is ready: input mapping, command
 * handling, [GameEvent] routing (audio, haptics, toasts, flash, HUD animations, fx), menus and
 * the shop, camera, quality and the [UiState] snapshot. Owned by [de.robinrehbein.birdy.game.BirdyGame];
 * game thread only.
 */
class GameSession(
    private val services: PlatformServices,
    private val renderer: RenderBackend?,
    val strings: Strings,
    val progress: ProgressRepository,
    val audio: GameAudio,
    val views: GameViews,
    val scene: Scene,
    val camera: PerspectiveCamera,
    simRandom: Random,
    private val uiRandom: Random,
    private val emitEffect: (UiEffect) -> Unit,
) {
    private val pending = ArrayList<GameEvent>()
    val sim = GameSimulation(progress, simRandom) { pending += it }
    val settings = Settings(services.storage)
    private val reminders = ReminderController(services.storage, services.clock, services.reminders, progress, strings)
    private val interstitialPacing = InterstitialPacing(services.storage, services.clock)
    private val reviewGate = ReviewGate(services.storage, services.clock)
    private val league = WeeklyLeague(services.storage, services.clock)
    val rig = CameraRig(camera, uiRandom)
    val input = InputMapper(rig)
    val toasts = ToastQueue()
    val scheduler = Scheduler()
    val flash = Flash()
    /** Golden screen-edge glow when the record falls (keeps the centre clear). */
    private val recordGlow = Flash(duration = 1.1)
    val hud = HudFx()
    private val zones = ZonesOverlay()
    val quality = QualityController(settings, renderer)
    val texts = MenuTexts(progress, strings)
    private val extraViews = ArrayList<SceneView>()
    private var pipePreview: PipePreview? = null
    val shop: ShopController

    /** Monotonic ms of real (unclamped) time, the `performance.now()` of this session. */
    var realTimeMs = 0.0
        private set
    var surfaceWidth = 1
        private set
    var surfaceHeight = 1
        private set
    var density = 1.0
        set(value) {
            field = value
            quality.density = value
        }

    private val menuFrames = HashMap<Menu, MenuFrameInfo>()
    private var shopPreviewTop = 0.1355
    private var shopPreviewBottom = 0.4083
    private var shopDragX: Double? = null
    private var showFps = settings.fpsOverlay
    private var reducedMotion = settings.reducedMotion(default = services.systemAnimationsOff)
    private val secretTaps = SecretTaps()
    /** Longest vibration requested since [routeEvents] last played one, 0 = none. */
    private var pulse = 0
    private var scorePop = 0
    private var coinBump = 0
    private var walletBump = 0
    private var summary: RunSummary? = null
    private var gameOverUi: GameOverUi? = null
    /** The current run was revived with a rewarded ad: skip the interstitial at its game over. */
    private var revivedWithAd = false
    /** Game-over "coins x2": used for this game over / ad in flight with the coins it will double. */
    private var doubleCoinsUsed = false
    private var doubleCoinsPending = 0
    /** Start boost / daily box ads requested and not answered yet: a double tap must not ask twice. */
    private val menuAdsPending = HashSet<RewardKind>()
    /** Paid for with an ad, so it is stored until a run uses it. */
    private var startBoostArmed = services.storage.getString(StorageKeys.START_BOOST) == "1"
        set(value) {
            field = value
            services.storage.putString(StorageKeys.START_BOOST, if (value) "1" else "0")
        }
    private var settingsOpen = false
    private var leagueOpen = false
    private var missionsOpen = false
    private var tutorialStartedLogged = false
    private var lastReviveOffer: ReviveOffer? = null
    private var leagueStanding: LeagueStanding = recoverRun()
    private val thumbnails = HashMap<String, ThumbnailUi>()
    private var thumbnailVersion = 0

    // Menu snapshots are rebuilt only when something they show may have changed.
    private var menuDirty = true
    private var lastData: ProgressData? = null
    private var lastAds: AdsStatus? = null
    private var lastBilling: BillingStatus? = null
    private var lastLang = strings.lang.value
    private var shopRefresh = 0.0
    private var startUi = StartMenuUi()
    private var achUi = AchievementsUi()
    private var shopUi: ShopUi? = null
    private var trailOf: ProgressData? = null

    private val preview = object : ShopPreview {
        override fun applyBird() = this@GameSession.applyBird()
        override fun showBird(skin: SkinItem, look: Map<Kind, String>) {
            views.bird?.setSkin(skin)
            views.bird?.setLook(lookOf(look))
        }
        override fun previewTrail(trail: TrailItem?) {
            views.fx?.previewTrail = trail
        }
        override fun previewWorld(world: WorldItem) {
            val w = views.world ?: return
            val b = Biome.of(world)
            if (w.biomes.current === b) return
            w.biomes.set(0, 0.5, b)
            w.scenery.setTheme(world.scenery, true)
        }
        override fun pipeStyle(world: WorldItem, pipe: PipeItem) {
            views.world?.setPipeStyle(WorldPicks.pipeFor(world, pipe))
        }
        override fun pipePreviewVisible(visible: Boolean) {
            pipePreview?.group?.visible = visible
        }
    }

    private val feedback = object : ShopFeedback {
        override fun sfx(effect: Sfx) = audio.sfx(effect)
        override fun toast(text: String) = toasts.push(text)
        override fun burst(burst: MenuBurst) = this@GameSession.burst(burst)
        override fun celebrateLater(delayMs: Int) = scheduler.after(delayMs) { celebrateMenuAchievements() }
        override fun walletBump() {
            walletBump++
        }
        override fun effect(effect: UiEffect) = emitEffect(effect)
    }

    init {
        applyMotion()
        shop = ShopController(progress, strings, preview, feedback, uiRandom) { skinId, source ->
            services.analytics.logSkinUnlocked(skinId, source)
        }
        sim.clockMillis = { realTimeMs.toLong() }
        sim.reviveOption = { reviveOption() }
        views.world?.attach(scene)
        views.bird?.attach(scene)
        views.fx?.attach(scene)
        views.world?.let { w ->
            w.boot(progress)
            // Beside the bird as seen by the shop camera.
            pipePreview = w.createPipePreview().apply {
                group.position.set(-2.4f, 0f, 2.6f)
                setGap(3.3, 6.7)
            }
        }
        applyBird()
        audio.setMode(MusicMode.Menu) // calm version until the first run starts
        if (!progress.data.value.tutorialDone) {
            // First launch: straight into the guided first run.
            tutorialStartedLogged = true
            services.analytics.logTutorialStart()
            sim.startTutorialRun()
        } else {
            // Existing saves: pay out achievements already earned before they existed.
            scheduler.after(800) { celebrateMenuAchievements() }
        }
        routeEvents()
    }

    fun addView(view: SceneView) {
        extraViews += view
        view.attach(scene)
    }

    fun resize(width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        rig.resize(surfaceWidth, surfaceHeight)
    }

    private fun applyMotion() {
        rig.reducedMotion = reducedMotion
        views.fx?.reducedMotion = reducedMotion
    }

    // --- per frame --------------------------------------------------------------------------

    /** Real-time parts of a tick (timers, CSS-like animations, quality windows). */
    fun tickRealtime(rawDt: Double) {
        realTimeMs += rawDt * 1000
        val s = sim.state
        quality.tick(rawDt, s.mode == GameMode.Playing && !s.paused)
        scheduler.advance(rawDt)
        flash.update(rawDt)
        recordGlow.update(rawDt)
        hud.update(rawDt)
        zones.tick(rawDt)
        shopRefresh += rawDt
        if (shopRefresh >= 60) {
            // The style-pass countdown ticks while the shop is open.
            shopRefresh = 0.0
            menuDirty = true
        }
        routeEvents()
        syncReviveAnalytics()
    }

    /** main.js `update(rawDt)` (skipped by the caller while paused). [beat] null = game time. */
    fun update(rawDt: Double, beat: Double?) {
        val dt = min(rawDt, 1.0 / 30)
        val hitStop = sim.state.hitStop > 0
        sim.update(rawDt, beat)
        routeEvents()
        syncReviveAnalytics()
        if (!hitStop) toasts.update(dt)
        syncTrail()
        val info = FrameInfo(dt, sim.state.time, sim.state.beat, sim, camera)
        for (v in views.layers) v.update(info)
        for (v in extraViews) v.update(info)
        val s = sim.state
        rig.update(dt, s, if (s.mode == GameMode.Ready) menuFrames[s.menu] ?: DEFAULT_FRAMES[s.menu] else null)
    }

    fun render(target: de.robinrehbein.birdy.engine.RenderTarget? = null) {
        renderer?.render(scene, camera, target)
    }

    // --- commands -----------------------------------------------------------------------------

    private fun startAudio() {
        audio.unlock()
        audio.musicStart()
    }

    fun handle(cmd: UiCommand) {
        val s = sim.state
        menuDirty = true
        when (cmd) {
            is UiCommand.Touch -> pointerDown(cmd.x.toDouble(), cmd.y.toDouble())
            is UiCommand.TouchMove -> {
                if (s.mode == GameMode.Ready && s.menu == Menu.Shop) {
                    shopDragX?.let { previous ->
                        views.bird?.let { it.shopYaw += ((cmd.x - previous) * kotlin.math.PI * 2).toFloat() }
                        shopDragX = cmd.x.toDouble()
                    }
                } else {
                    val w = surfaceWidth.toDouble()
                    val h = surfaceHeight.toDouble()
                    if (input.isHorizontalDrag(cmd.x.toDouble(), cmd.y.toDouble(), w, h, density)) {
                        sim.cancelPendingFlap()
                    }
                    val dir = input.move(cmd.x.toDouble(), cmd.y.toDouble(), w, h, density)
                    if (dir != 0) swipe(dir)
                }
            }
            is UiCommand.TouchUp -> {
                shopDragX = null
                input.up()
                sim.pointerUp()
            }
            is UiCommand.Swipe -> swipe(cmd.direction)
            is UiCommand.Back -> back()
            is UiCommand.SetPaused -> if (!cmd.paused || s.mode == GameMode.Playing) sim.setPaused(cmd.paused)
            is UiCommand.Resume -> if (s.paused) sim.setPaused(false)
            is UiCommand.Restart, is UiCommand.GameOverTap -> {
                // A second tap on the now disabled "coins x2" button lands on the tap-to-retry layer.
                if (cmd == UiCommand.GameOverTap && doubleCoinsPending > 0) return
                settingsOpen = false
                leagueOpen = false
                missionsOpen = false
                startAudio()
                sim.tryRestart()
            }
            is UiCommand.GoToMenu -> goToMenu()
            is UiCommand.NextUnlock -> {
                settingsOpen = false
                leagueOpen = false
                missionsOpen = false
                startAudio()
                val next = texts.nextUnlock()
                goToMenu()
                openShop(true)
                if (next != null) shop.show(ShopTab.of(next.kind), next.id)
            }
            is UiCommand.Play -> {
                settingsOpen = false
                leagueOpen = false
                missionsOpen = false
                startAudio()
                sim.flap()
            }
            is UiCommand.OpenShop -> {
                settingsOpen = false
                leagueOpen = false
                missionsOpen = false
                if (cmd.open) startAudio()
                openShop(cmd.open)
            }
            is UiCommand.OpenAchievements -> {
                settingsOpen = false
                leagueOpen = false
                missionsOpen = false
                if (cmd.open) {
                    startAudio()
                    audio.sfx(Sfx.Swoosh)
                }
                openAchievements(cmd.open)
            }
            is UiCommand.OpenSettings -> {
                settingsOpen = cmd.open
                if (cmd.open) {
                    leagueOpen = false
                    missionsOpen = false
                }
            }
            is UiCommand.OpenLeague -> {
                leagueOpen = cmd.open
                if (cmd.open) {
                    settingsOpen = false
                    missionsOpen = false
                    leagueStanding = league.standing()
                }
            }
            is UiCommand.OpenMissions -> {
                missionsOpen = cmd.open
                if (cmd.open) {
                    settingsOpen = false
                    leagueOpen = false
                }
            }
            is UiCommand.ShopTab -> shop.selectTab(ShopTab.of(cmd.kind))
            is UiCommand.SelectShopTab -> shop.selectTab(cmd.tab)
            is UiCommand.SelectShopCategory -> shop.selectCategory(cmd.category)
            is UiCommand.ShopItem -> shop.selectItem(cmd.id)
            is UiCommand.ShopAction -> shop.action()
            is UiCommand.BuyUpgrade -> shop.buyUpgrade(cmd.id)
            is UiCommand.Surprise -> shop.surprise()
            is UiCommand.RandomizeOutfit -> shop.dice()
            is UiCommand.ClaimGift -> claimGift()
            is UiCommand.RewardEarned -> adResult(cmd.kind, true)
            is UiCommand.RewardResult -> adResult(cmd.kind, cmd.earned)
            is UiCommand.InterstitialShown -> if (cmd.shown) {
                interstitialPacing.markShown()
                services.analytics.logAdImpression("interstitial", "game_over")
            }
            is UiCommand.RequestRewardedAd -> when (cmd.kind) {
                RewardKind.DoubleCoins -> requestDoubleCoins()
                RewardKind.DailyBox -> requestDailyBox()
                RewardKind.StartBoost -> requestStartBoost()
                else -> shop.requestAd(cmd.kind)
            }
            is UiCommand.AdPrivacy -> emitEffect(UiEffect.ShowPrivacyOptions)
            is UiCommand.AdAgeSettings -> emitEffect(UiEffect.ShowAgeSettings)
            is UiCommand.BuyReal -> shop.buyReal(cmd.productId)
            is UiCommand.PurchaseEnded -> shop.purchaseEnded(cmd.failed)
            UiCommand.PurchaseGranted -> shop.purchaseGranted(s.mode == GameMode.Ready && s.menu == Menu.Shop)
            is UiCommand.SetMuted -> {
                startAudio()
                audio.setMuted(cmd.muted)
            }
            is UiCommand.SetReminders -> {
                val shown = runCatching { reminders.switchTo(cmd.on) }.getOrDefault(cmd.on)
                toasts.push(t(if (!cmd.on) "remindOff" else if (shown) "remindOn" else "remindBlocked"))
            }
            is UiCommand.SetReducedMotion -> {
                reducedMotion = cmd.on
                settings.setReducedMotion(cmd.on)
                applyMotion()
            }
            is UiCommand.SetLang -> {
                strings.setLang(cmd.lang)
                zones.invalidate()
                gameOverUi = summary?.let { texts.gameOver(it) }
            }
            is UiCommand.ToggleFps -> toggleFps()
            is UiCommand.TitleTap -> if (secretTaps.tap(realTimeMs)) toggleFps()
            is UiCommand.ReviveAccept -> acceptRevive()
            is UiCommand.ReviveDecline -> {
                val hadOffer = sim.state.revive != null && !sim.state.revive!!.pending
                sim.declineRevive()
                if (hadOffer && sim.state.revive == null) {
                    services.analytics.logReviveDeclined("user")
                }
                lastReviveOffer = sim.state.revive
            }
            is UiCommand.ShareScore -> {
                val sum = summary ?: return
                services.analytics.logShareScore(sum.score, sum.result.isBest)
                emitEffect(UiEffect.ShareScore(sum.score, progress.data.value.best, sum.result.isBest, strings.lang.value))
            }
            is UiCommand.ClaimLeagueReward -> {
                val reward = league.claimWeeklyReward() ?: return
                startAudio()
                if (reward.coins > 0) {
                    progress.grantBonusCoins(reward.coins)
                    walletBump++
                    toasts.push("[trophy] +${reward.coins} [coin]")
                    audio.sfx(Sfx.PowerUp(PowerType.Star))
                    for (i in 0 until 4) scheduler.after(100 + i * 70) { audio.sfx(Sfx.Coin) }
                    burst(MenuBurst.Confetti)
                }
                leagueStanding = league.standing()
                menuDirty = true
            }
            is UiCommand.AppVisible -> visibility(cmd.visible)
            is UiCommand.MenuFrame -> {
                menuFrames[cmd.menu] = MenuFrameInfo.fromLayout(cmd.titleBottom.toDouble(), cmd.panelTop.toDouble())
                if (cmd.menu == Menu.Shop) {
                    shopPreviewTop = cmd.titleBottom.toDouble()
                    shopPreviewBottom = cmd.panelTop.toDouble()
                }
            }
        }
        routeEvents()
    }

    /**
     * Canvas `pointerdown` (swipe controls): unpause, or flap in the current lane wherever the
     * finger lands, plus swipe tracking and the ▲ ripple at the bird.
     */
    private fun pointerDown(x: Double, y: Double) {
        startAudio()
        val s = sim.state
        if (s.mode == GameMode.Ready && s.menu == Menu.Shop) {
            shopDragX = if (y in shopPreviewTop..shopPreviewBottom) x else null
            return
        }
        if (s.mode == GameMode.Ready && s.menu != Menu.Start) return // menus cover the canvas
        if (s.mode == GameMode.Over && !s.paused) {
            // The game-over panel covers the canvas: a tap retries.
            sim.tryRestart()
            return
        }
        sim.pointerDown()
        input.down(x, y)
    }

    private fun swipe(dir: Int) {
        sim.swipe(dir)
    }

    /** Ripple at the bird's (new) lane: [dir] -1 ◀, 0 ▲, +1 ▶ (the finger would hide the bird). */
    private fun laneFx(dir: Int) {
        val s = sim.state
        val p = rig.project(if (dir == 0) s.x else WorldConst.LANES[s.lane], s.y, 0.0)
        hud.tap(p[0], p[1], dir)
    }

    private fun back() {
        if (settingsOpen) {
            settingsOpen = false
            return
        }
        if (leagueOpen) {
            leagueOpen = false
            return
        }
        if (missionsOpen) {
            missionsOpen = false
            return
        }
        val s = sim.state
        if (s.revive != null) {
            // Back on the revive offer declines it immediately (the run is still saved via game over).
            val hadOffer = !s.revive!!.pending
            sim.declineRevive(force = true)
            if (hadOffer && sim.state.revive == null) {
                services.analytics.logReviveDeclined("back")
            }
            lastReviveOffer = sim.state.revive
            return
        }
        if (s.mode == GameMode.Dead) {
            // Back in the short death freeze: skip to the game over, which saves the run.
            sim.showGameOver()
            return
        }
        when (MenuFlow.backAction(s.mode, s.paused, s.menu)) {
            BackAction.Pause -> sim.setPaused(true)
            BackAction.ToMenu -> goToMenu()
            BackAction.CloseShop -> openShop(false)
            BackAction.CloseAchievements -> openAchievements(false)
            BackAction.Exit -> emitEffect(UiEffect.ExitApp)
        }
    }

    /** Background / foreground (`visibilitychange`). */
    private fun visibility(visible: Boolean) {
        val s = sim.state
        if (!visible) {
            // Android may kill the process from here on without another call.
            if (sim.hasUnsavedRun) savePendingRun()
            runCatching { reminders.onBackground() }
            if (s.mode == GameMode.Playing) sim.setPaused(true) else audio.setSuspended(true)
        } else {
            runCatching { reminders.onForeground() }
            if (!s.paused) audio.setSuspended(false)
        }
    }

    // --- unfinished runs --------------------------------------------------------------------------

    /** The league gets the score only once: from [runEnded], or from [recoverRun] for this week. */
    private fun savePendingRun() = progress.savePendingRun(sim.currentRun(), league.openWeek())

    /** Credits a run the last process never finished, in its own league week before that one is closed. */
    private fun recoverRun(): LeagueStanding {
        val data = progress.data.value
        val run = data.pendingRun
        val week = data.pendingRunWeek
        // League first: dying in between repeats this harmlessly, the run is still pending.
        if (run != null && week != null) league.recordRecovered(run.score, week)
        progress.recoverPendingRun()
        return league.standing()
    }

    // --- revive -----------------------------------------------------------------------------------

    private fun freeDailyReviveKey() = "birdy-free-revive-day"

    private fun hasFreeDailyRevive(): Boolean {
        if (!ProductIds.isAdFree(progress.data.value.paidProducts)) return false
        return services.storage.getString(freeDailyReviveKey()) != services.clock.today().key()
    }

    /**
     * How a revive could be paid now: one free daily revive then coins once automatic ads were
     * removed, otherwise only with a loaded rewarded ad (no offer at all without one). Never
     * touches the shop's 3/day count.
     */
    private fun reviveOption(): RevivePay? {
        if (ProductIds.isAdFree(progress.data.value.paidProducts)) {
            return if (hasFreeDailyRevive()) RevivePay.FreeDaily else RevivePay.Coins
        }
        val ads = services.ads?.status?.value ?: return null
        return if (ads.supported && RewardKind.Revive in ads.ready) RevivePay.Ad else null
    }

    private fun acceptRevive() {
        val offer = sim.state.revive ?: return
        if (offer.pay == RevivePay.Coins && progress.data.value.coins < Tuning.REVIVE_COINS) return
        when (val pay = sim.acceptRevive()) {
            RevivePay.Ad -> {
                services.analytics.logReviveAccepted("ad")
                // The process may not survive the ad: finishRun or the next launch settles this copy.
                savePendingRun()
                emitEffect(UiEffect.ShowRewardedAd(RewardKind.Revive))
            }
            RevivePay.Coins -> {
                services.analytics.logReviveAccepted("coins")
                val paid = progress.spendCoins(Tuning.REVIVE_COINS)
                if (paid) walletBump++
                sim.reviveResult(paid)
                lastReviveOffer = sim.state.revive
            }
            RevivePay.FreeDaily -> {
                services.analytics.logReviveAccepted("free_daily")
                services.storage.putString(freeDailyReviveKey(), services.clock.today().key())
                sim.reviveResult(true)
                lastReviveOffer = sim.state.revive
            }
            null -> Unit
        }
    }

    private fun adResult(kind: RewardKind, earned: Boolean) {
        menuAdsPending -= kind
        if (earned) {
            interstitialPacing.markRewardedShown()
            services.analytics.logAdImpression("rewarded", kind.name.lowercase())
        }
        when (kind) {
            RewardKind.Revive -> Unit
            RewardKind.DoubleCoins -> return rewardResult(kind, earned)
            RewardKind.StartBoost -> {
                if (earned) {
                    startBoostArmed = true
                    audio.sfx(Sfx.PowerUp(PowerType.Magnet))
                    burst(MenuBurst.Upgrade(PowerType.Magnet.color))
                    menuDirty = true
                } else {
                    toasts.push(t("rewardUnavailable"))
                }
                return
            }
            RewardKind.DailyBox -> {
                val granted = if (earned) progress.grantDailyBox() else 0
                if (granted > 0) {
                    audio.sfx(Sfx.Coin)
                    burst(MenuBurst.Gift)
                    toasts.push("[gift] +$granted [coin]")
                    walletBump++
                    menuDirty = true
                } else if (!earned) {
                    toasts.push(t("rewardUnavailable"))
                }
                return
            }
            RewardKind.Coins, RewardKind.Pass -> return shop.adResult(kind, earned)
        }
        if (earned && sim.state.revive?.pending == true) revivedWithAd = true
        sim.reviveResult(earned)
        lastReviveOffer = sim.state.revive
    }

    private fun reviveUi(): ReviveUi? {
        val offer = sim.state.revive ?: return null
        val coins = offer.pay == RevivePay.Coins
        val freeDaily = offer.pay == RevivePay.FreeDaily
        val percent = jsRound(offer.timeLeft / Tuning.REVIVE_OFFER_TIME * 100).coerceIn(0, 100)
        val accept = when (offer.pay) {
            RevivePay.Coins -> ButtonUi(
                t("reviveCoins", mapOf("n" to Tuning.REVIVE_COINS)),
                !offer.pending && progress.data.value.coins >= Tuning.REVIVE_COINS,
            )
            RevivePay.FreeDaily -> ButtonUi(t("reviveFreeDaily"), !offer.pending)
            RevivePay.Ad -> ButtonUi(t("reviveAd"), !offer.pending)
        }
        return ReviveUi(t("reviveTitle"), percent, accept, coins, t("reviveNo"), offer.isDeclineLocked, freeDaily)
    }

    fun goToMenu() {
        settingsOpen = false
        leagueOpen = false
        missionsOpen = false
        sim.goToMenu()
        routeEvents()
    }

    fun openShop(open: Boolean) {
        shopDragX = null
        input.up()
        views.bird?.shopYaw = 0f
        sim.state.menu = if (open) Menu.Shop else Menu.Start
        if (open) services.analytics.logShopOpen()
        shop.open(open)
        menuDirty = true
    }

    fun openAchievements(open: Boolean) {
        sim.state.menu = if (open) Menu.Achievements else Menu.Start
        menuDirty = true
    }

    private fun claimGift() {
        startAudio()
        progress.claimGift() ?: return
        scheduler.after(600) { celebrateMenuAchievements() }
        audio.sfx(Sfx.PowerUp(PowerType.Star))
        for (i in 0 until 5) scheduler.after(120 + i * 70) { audio.sfx(Sfx.Coin) }
        burst(MenuBurst.Gift)
        walletBump++
    }

    /** Achievements earned outside a run (gift streak, unlocks) are paid at once. */
    fun celebrateMenuAchievements() {
        for (a in progress.checkAchievements()) {
            toasts.push("[trophy] ${ContentTexts.achievementName(a, strings.lang.value)} +${a.reward}")
            audio.sfx(Sfx.PowerUp(PowerType.Star))
        }
        walletBump++
        menuDirty = true
    }

    private fun startBoostUi(ads: AdsStatus, firstRuns: Boolean): ButtonUi? = when {
        firstRuns -> null
        startBoostArmed -> ButtonUi(t("startBoostAd"), enabled = false)
        RewardKind.StartBoost in ads.ready -> ButtonUi(t("startBoostAd"), enabled = true)
        else -> null
    }

    private fun dailyBoxUi(ads: AdsStatus, firstRuns: Boolean): ButtonUi? =
        if (!firstRuns && progress.dailyBoxAvailable() && RewardKind.DailyBox in ads.ready) {
            ButtonUi(t("dailyBoxAd"), enabled = true)
        } else null

    private fun doubleCoinsUi(ads: AdsStatus): ButtonUi? {
        val sum = summary ?: return null
        return texts.doubleCoins(
            sum.coins, RewardKind.DoubleCoins in ads.ready, progress.doubleCoinsAdsLeft,
            ProductIds.isAdFree(progress.data.value.paidProducts), doubleCoinsUsed, doubleCoinsPending > 0,
        )
    }

    private fun requestDoubleCoins() {
        val ads = services.ads?.status?.value ?: return
        if (summary == null || doubleCoinsUi(ads)?.enabled != true) return
        doubleCoinsPending = summary?.coins ?: return
        emitEffect(UiEffect.ShowRewardedAd(RewardKind.DoubleCoins))
    }

    private fun requestStartBoost() {
        val ads = services.ads?.status?.value ?: return
        if (startBoostArmed || RewardKind.StartBoost !in ads.ready || !menuAdsPending.add(RewardKind.StartBoost)) return
        emitEffect(UiEffect.ShowRewardedAd(RewardKind.StartBoost))
    }

    private fun requestDailyBox() {
        val ads = services.ads?.status?.value ?: return
        if (!progress.dailyBoxAvailable() || RewardKind.DailyBox !in ads.ready || !menuAdsPending.add(RewardKind.DailyBox)) return
        emitEffect(UiEffect.ShowRewardedAd(RewardKind.DailyBox))
    }

    private fun rewardResult(kind: RewardKind, earned: Boolean) {
        if (kind != RewardKind.DoubleCoins) return shop.adResult(kind, earned)
        val coins = doubleCoinsPending
        doubleCoinsPending = 0
        if (!earned) {
            toasts.push(t("rewardUnavailable"))
        } else if (!doubleCoinsUsed && progress.grantDoubleCoins(coins) > 0) {
            doubleCoinsUsed = true
            toasts.push(t("doubleCoinsGranted"))
            gameOverUi = summary?.let { texts.gameOver(it) } // the next-unlock goal counts wallet coins
            for (i in 0 until 3) scheduler.after(i * 75) { audio.sfx(Sfx.Coin) }
            burst(MenuBurst.Gift)
            walletBump++
            menuDirty = true
        }
    }

    private fun toggleFps() {
        showFps = !showFps
        runCatching { settings.fpsOverlay = showFps }
    }

    private fun burst(b: MenuBurst) {
        val fx = views.fx ?: return
        val o = when (b) {
            MenuBurst.Confetti -> Bursts.confetti
            MenuBurst.Gift -> Bursts.celebrate
            is MenuBurst.Dice -> Bursts.skin(progress.equipped(Kind.Skin) as SkinItem)
            is MenuBurst.Upgrade -> Bursts.upgrade(b.color)
            is MenuBurst.Item -> Bursts.item(b.colors)
        }
        fx.burst(sim, o)
    }

    /** `applyBird()`: the equipped skin and look on the 3D bird. */
    fun applyBird() {
        val bird = views.bird ?: return
        bird.setSkin(progress.equipped(Kind.Skin) as SkinItem)
        bird.setLook(lookOf(LOOK_KINDS.associateWith { progress.equipped(it).id }))
        bird.setTrail(progress.equipped(Kind.Trail) as TrailItem)
    }

    private fun lookOf(m: Map<Kind, String>) = BirdLook(
        pattern = m[Kind.Pattern] ?: "plain",
        hat = m[Kind.Hat] ?: "none",
        eyes = m[Kind.Eyes] ?: "normal",
        beak = m[Kind.Beak] ?: "round",
    )

    /** The run trail follows the equipped one (JS reads `progress.trail` live). */
    private fun syncTrail() {
        val d = progress.data.value
        if (d === trailOf) return
        trailOf = d
        views.bird?.setTrail(progress.equipped(Kind.Trail) as TrailItem)
    }

    // --- event routing ----------------------------------------------------------------------------

    /** Routes [event] as if the simulation had emitted it (tests, tools). */
    fun inject(event: GameEvent) {
        pending += event
        routeEvents()
    }

    fun routeEvents() {
        while (pending.isNotEmpty()) {
            val batch = ArrayList(pending)
            pending.clear()
            for (e in batch) route(e)
        }
        if (pulse > 0) {
            val millis = pulse
            pulse = 0
            runCatching { services.haptics.vibrate(millis) }
        }
    }

    private fun t(key: String, params: Map<String, Any?> = emptyMap()) = strings.t(key, params)
    private fun biomeName(b: Biome): String = when (val s = b.source) {
        is WorldItem -> ContentTexts.itemName(s, strings.lang.value)
        is ZoneBiome -> ContentTexts.zoneName(s, strings.lang.value)
        else -> b.name.get(strings.lang.value)
    }

    private fun zoneBiome(zone: Int): Biome = WorldPicks.zoneBiome(zone, progress)

    /**
     * Requests a vibration for the events routed together; the longest one plays. The device drops a
     * running vibration for a new one, so a weak pulse right after a strong one would cut it off.
     */
    private fun vibrate(millis: Int) {
        if (!audio.muted) pulse = max(pulse, millis)
    }

    /** Analytics and weekly league for a run that was just saved. */
    private fun runEnded(run: RunSummary) {
        services.analytics.logRunEnd(
            score = run.score,
            durationSec = kotlin.math.floor(run.time + 0.5).toInt(),
            zone = run.zone + 1,
            deathCause = run.cause?.jsName,
        )
        for (ach in run.result.achievements) {
            ach.skin?.let { services.analytics.logSkinUnlocked(it, "achievement") }
        }
        leagueStanding = league.recordScore(run.score)
    }

    private fun syncHype() {
        val s = sim.state
        audio.setHype(s.mode == GameMode.Playing && (s.power(PowerType.Star) > 0 || s.feverActive))
    }

    private fun route(e: GameEvent) {
        views.fx?.onEvent(e, sim)
        val s = sim.state
        when (e) {
            GameEvent.Flap -> {
                audio.sfx(Sfx.Flap)
                if (s.mode == GameMode.Playing && !s.hold) laneFx(0)
            }
            is GameEvent.LaneSwitch -> {
                audio.sfx(Sfx.Swoosh)
                if (s.mode == GameMode.Playing) laneFx(sign(e.to - e.from))
            }
            is GameEvent.Point -> {
                scorePop++
                audio.sfx(Sfx.Point)
                syncHype()
            }
            is GameEvent.CoinCollected -> {
                coinBump++
                audio.sfx(Sfx.Coin)
            }
            is GameEvent.PowerUp -> {
                syncHype()
                audio.sfx(Sfx.PowerUp(e.type))
                vibrate(18)
            }
            is GameEvent.PowerEnding -> vibrate(12)
            is GameEvent.PowerDown -> {
                audio.sfx(Sfx.PowerDown)
                syncHype()
            }
            is GameEvent.ShieldPopped -> {
                audio.sfx(Sfx.ShieldPop)
                syncHype()
                flash.hit(0.25)
                val p = rig.project(s.x, s.y + 1.2, 0.0)
                hud.popup(t("shieldSaved"), p[0], p[1])
            }
            is GameEvent.NearMiss -> {
                coinBump++
                audio.sfx(Sfx.Near(e.chain - 1))
                syncHype()
                if (e.chain == Tuning.FEVER_CHAIN) vibrate(24)
                val p = rig.project(s.x, s.y + 1.2, 0.0)
                val label = when {
                    e.fever -> "${t("near")} ×${e.multiplier} ${t("fever")}"
                    e.multiplier > 1 -> "${t("near")} ×${e.multiplier}"
                    else -> t("near")
                }
                hud.popup(label, p[0], p[1])
            }
            GameEvent.FeverEnded -> {
                syncHype()
                // Under the star the music stays hyped: the "it ran out" sound would mean the star.
                if (s.power(PowerType.Star) <= 0) audio.sfx(Sfx.PowerDown)
                val p = rig.project(s.x, s.y + 1.2, 0.0)
                hud.popup(t("feverEnd"), p[0], p[1])
            }
            is GameEvent.ZoneEntered -> {
                val b = zoneBiome(e.zone)
                views.world?.biomes?.set(e.zone, 3.0, b)
                audio.setTheme(e.zone)
                hud.banner(t("zone", mapOf("n" to e.zone + 1)), biomeName(b))
                audio.sfx(Sfx.Zone)
                vibrate(14)
            }
            GameEvent.Bounce -> {
                audio.sfx(Sfx.Bounce)
                vibrate(16)
            }
            is GameEvent.Revived -> {
                audio.sfx(Sfx.PowerUp(PowerType.Star))
                zones.invalidate()
            }
            is GameEvent.Died -> {
                audio.sfx(Sfx.Hit)
                audio.duck()
                audio.setHype(false)
                flash.hit()
            }
            is GameEvent.GameOver -> {
                audio.setMode(MusicMode.Menu)
                summary = e.summary
                gameOverUi = texts.gameOver(e.summary)
                doubleCoinsUsed = false
                doubleCoinsPending = 0
                runEnded(e.summary)
                interstitialPacing.onRunFinished(e.summary.time)
                // A run revived with a rewarded ad already showed an ad: no second one right away.
                val adJustShown = revivedWithAd
                revivedWithAd = false
                val showInterstitial = !adJustShown && interstitialPacing.canShow(
                    services.ads?.status?.value?.interstitialReady == true,
                    ProductIds.isAdFree(progress.data.value.paidProducts),
                )
                val newBest = e.summary.result.isBest && e.summary.score > 0
                if (newBest) reviewGate.onNewBest(e.summary.score)
                val askReview = newBest && !showInterstitial && reviewGate.shouldRequestReview()
                // The notification prompt waits for a game over without a full-screen ad or review prompt.
                runCatching { reminders.onRunFinished(mayAsk = !showInterstitial && !askReview) }
                if (showInterstitial) emitEffect(UiEffect.ShowInterstitialAd)
                if (askReview) {
                    reviewGate.markRequested()
                    services.analytics.logReviewRequested(reviewGate.bestCount)
                    emitEffect(UiEffect.RequestReview)
                }
                val r = e.summary.result
                if (r.completed.isNotEmpty() || r.achievements.isNotEmpty() || s.coins > 0) walletBump++
            }
            is GameEvent.RunAbandoned -> {
                // No interstitial, review or permission prompt here: those belong to a game over.
                runEnded(e.summary)
                walletBump++
            }
            is GameEvent.MissionPreview -> for (id in e.missionIds) {
                val m = progress.missions().firstOrNull { it.id == id } ?: continue
                toasts.push("[check] ${ContentTexts.missionText(m.id, m.goal, strings.lang.value)} +${m.reward}")
                audio.sfx(Sfx.PowerUp(PowerType.Star))
            }
            is GameEvent.AchievementPreview -> for (a in e.achievements) {
                toasts.push("[trophy] ${ContentTexts.achievementName(a, strings.lang.value)} +${a.reward}")
                audio.sfx(Sfx.PowerUp(PowerType.Star))
            }
            is GameEvent.Buzz -> vibrate(e.millis)
            is GameEvent.Toast -> {
                if (e.key == "tutDone") services.analytics.logTutorialComplete()
                if (e.key == "recordBonus") {
                    recordGlow.hit(1.0)
                    coinBump++
                }
                if (e.delayMs > 0) scheduler.after(e.delayMs) { toasts.push(t(e.key, e.params)) }
                else toasts.push(t(e.key, e.params))
            }
            is GameEvent.RunStarted -> {
                services.analytics.logRunStart()
                if (e.tutorial && !tutorialStartedLogged) {
                    tutorialStartedLogged = true
                    services.analytics.logTutorialStart()
                }
                toasts.clear() // no leftovers from the menu or the last run
                hud.clear()
                views.world?.recordLabel = strings.t("recordGate", mapOf("n" to progress.data.value.best))
                views.world?.let { w ->
                    val b0 = zoneBiome(0)
                    if (w.biomes.current !== b0) w.biomes.set(0, 1.2, b0)
                    // The last run may have switched the scenery for a zone it never reached.
                    else w.scenery.setTheme(b0.scenery)
                }
                audio.setTheme(0)
                audio.setMode(MusicMode.Game)
                audio.setHype(false)
                applyBird()
                summary = null
                gameOverUi = null
                revivedWithAd = false
                zones.invalidate()
            }
            GameEvent.HoldEnded -> {
                if (startBoostArmed && !s.tutorialActive) {
                    startBoostArmed = false
                    sim.activatePower(PowerType.Magnet)
                }
            }
            is GameEvent.PauseChanged -> audio.setSuspended(e.paused)
            GameEvent.WentToMenu -> {
                audio.setHype(false)
                audio.setMode(MusicMode.Menu)
                applyBird()
                summary = null
                gameOverUi = null
            }
            is GameEvent.SceneryTheme -> views.world?.scenery?.setTheme(zoneBiome(e.zone).scenery)
            is GameEvent.Fanfare -> {
                if (e.delayMs > 0) scheduler.after(e.delayMs) { audio.sfx(Sfx.PowerUp(PowerType.Star)) }
                else audio.sfx(Sfx.PowerUp(PowerType.Star))
            }
        }
        menuDirty = true
    }

    // --- snapshot -------------------------------------------------------------------------------

    /** "🏆 noch 3" under the score while a new record is a few rows away. */
    private fun recordHint(mode: GameMode, score: Int, best: Int): String? {
        if (mode != GameMode.Playing || best < 5) return null
        val left = best + 1 - score
        return if (left in 1..Tuning.RECORD_HINT_ROWS) t("recordIn", mapOf("n" to left)) else null
    }

    fun snapshot(base: UiState): UiState {
        val s = sim.state
        val data = progress.data.value
        val ads = services.ads?.status?.value ?: AdsStatus()
        val billing = services.billing?.status?.value ?: BillingStatus()
        val lang = strings.lang.value
        if (data !== lastData || ads != lastAds || billing != lastBilling || lang != lastLang) {
            lastData = data
            lastAds = ads
            lastBilling = billing
            lastLang = lang
            menuDirty = true
        }
        shop.ads = ads
        shop.billing = billing
        val ready = s.mode == GameMode.Ready
        if (menuDirty && ready) {
            menuDirty = false
            leagueStanding = league.standing()
            val firstRuns = data.runs < 2
            startUi = texts.start(
                adPrivacy = ads.privacyOptionsRequired,
                startBoostAd = startBoostUi(ads, firstRuns),
                startBoostArmed = startBoostArmed,
                dailyBoxAd = dailyBoxUi(ads, firstRuns),
            )
            if (ready && s.menu == Menu.Achievements) achUi = texts.achievements()
            shopUi = if (ready && s.menu == Menu.Shop) shop.ui(ads.privacyOptionsRequired) else null
            shopUi?.let { renderThumbnails(it) }
        }
        val needsBird = s.hand != de.robinrehbein.birdy.game.HandMode.None
        val bird = if (needsBird) rig.project(s.x, s.y, 0.0) else null
        val hand = if (bird != null) {
            TutorialHand.ui(
                s.hand, bird[0], bird[1], realTimeMs / 1000,
                t(if (s.hand == de.robinrehbein.birdy.game.HandMode.Side) "handSide" else "handFlap"),
            )
        } else null
        val zonesUi = zones.update(s.zonesHint, s.zonesShowSerial, s.lane, { input.laneBounds(s.y) }, t("zoneFlap"), t("zoneMove"))
        val fps = quality.fps
        return base.copy(
            booted = true,
            mode = s.mode,
            menu = s.menu,
            paused = s.paused,
            hold = s.hold,
            score = s.score,
            runCoins = s.coins,
            lane = s.lane,
            zone = s.zone,
            power = base.power.updated { (s.power(it) / sim.powerDuration(it)).toFloat().coerceIn(0f, 1f) },
            powerActive = base.powerActive.updated { s.power(it) > 0 },
            powerEnding = base.powerEnding.updated { s.powerEnding(it) },
            toast = toasts.visible,
            // Screen flashes (hit, shield, record glow) are off with reduced motion.
            flashAlpha = if (reducedMotion) 0f else flash.alpha,
            recordFx = if (reducedMotion) 1f else recordGlow.progress,
            recordHint = recordHint(s.mode, s.score, data.best),
            tutorialHand = hand,
            zonesHint = zonesUi,
            gameOver = if (s.mode == GameMode.Over) summary else null,
            gameOverUi = if (s.mode == GameMode.Over) gameOverUi?.copy(
                doubleCoins = doubleCoinsUi(ads),
                startBoostAd = startBoostUi(ads, firstRuns = false),
                startBoostArmed = startBoostArmed,
            ) else null,
            revive = if (s.mode == GameMode.Dead) reviveUi() else null,
            shopKind = shop.tab.kind ?: base.shopKind,
            progress = data,
            lang = lang,
            muted = audio.muted,
            remindersOn = reminders.shownOn,
            reducedMotion = reducedMotion,
            ads = ads,
            billing = billing,
            showFps = showFps,
            fps = fps.toInt(),
            fpsText = if (showFps) "${jsFixed0(fps)} fps · ${renderer?.stats?.drawCalls ?: 0} dc · Q${quality.quality}" else null,
            scorePop = scorePop,
            coinBump = coinBump,
            walletBump = walletBump,
            popup = hud.popup,
            zoneBanner = hud.banner,
            tapFx = hud.tapFx,
            start = startUi,
            achievements = achUi,
            shop = shopUi,
            thumbnails = if (thumbnails.size == base.thumbnails.size) base.thumbnails else HashMap(thumbnails),
            thumbnailVersion = thumbnailVersion,
            quality = quality.quality,
            drawCalls = if (showFps) renderer?.stats?.drawCalls ?: 0 else 0,
            league = leagueStanding,
            comboMultiplier = s.comboMultiplier,
            feverActive = s.feverActive,
            zoneProgress = (((s.score + s.unscoredRows) - s.zone * Tuning.ZONE_ROWS).toFloat() / Tuning.ZONE_ROWS).coerceIn(0f, 1f),
            settingsOpen = settingsOpen,
            leagueOpen = leagueOpen,
            missionsOpen = missionsOpen,
        )
    }

    /** One value per [PowerType]; the same list again while no value changed. */
    private inline fun <T> List<T>.updated(value: (PowerType) -> T): List<T> {
        for (p in PowerType.entries) if (getOrNull(p.ordinal) != value(p)) return PowerType.entries.map(value)
        return this
    }

    private fun syncReviveAnalytics() {
        val current = sim.state.revive
        val prev = lastReviveOffer
        if (current === prev) return
        if (prev != null && current == null && sim.state.mode == GameMode.Over && !prev.pending) {
            services.analytics.logReviveDeclined("timeout")
        }
        if (current != null) {
            services.analytics.logReviveOffered(current.pay.name.lowercase())
        }
        lastReviveOffer = current
    }

    /** `thumbUrl()` for the visible workshop tiles, rendered on demand on the GL thread. */
    private fun renderThumbnails(ui: ShopUi) {
        val thumbs = views.thumbs ?: return
        val kind = ui.tab.kind ?: return
        if (kind !in LOOK_KINDS) return
        val skin = progress.equipped(Kind.Skin) as SkinItem
        var added = false
        for (tile in ui.tiles) {
            val key = tile.thumbKey ?: continue
            if (key in thumbnails) continue
            val px = runCatching { thumbs.thumbnail(kind, tile.id, skin) }.getOrNull() ?: continue
            thumbnails[key] = ThumbnailUi(thumbs.size, px)
            added = true
        }
        if (added) thumbnailVersion++
    }

    companion object {
        /**
         * Menu framing when the UI has not reported its layout yet: the JS layout measured at
         * 412x915 CSS px (see scripts/native-shots/js-reference.mjs, `menuFrames`).
         */
        val DEFAULT_FRAMES: Map<Menu, MenuFrameInfo> = mapOf(
            Menu.Start to MenuFrameInfo.fromLayout(0.1552, 0.5137),
            Menu.Shop to MenuFrameInfo.fromLayout(0.1355, 0.4083),
            Menu.Achievements to MenuFrameInfo.fromLayout(0.1596, 0.3979),
        )

        private fun sign(v: Int) = if (v > 0) 1 else if (v < 0) -1 else 0

        /** `Number.toFixed(0)`. */
        private fun jsFixed0(v: Double): String = kotlin.math.floor(v + 0.5).toLong().toString()
    }
}
