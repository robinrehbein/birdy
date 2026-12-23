package de.robinrehbein.birdy.shots

import de.robinrehbein.birdy.game.Formation
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.GapSpec
import de.robinrehbein.birdy.game.PowerType
import de.robinrehbein.birdy.game.ShopTab
import de.robinrehbein.birdy.game.TutorialStep
import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.game.sim.GateRows
import de.robinrehbein.birdy.meta.Kind
import kotlin.math.ceil

/**
 * A scripted session: one fresh deterministic [ShotGame] (same save, seed and fixed clock every
 * time) driven like scripts/store-shots.mjs; each [Capture.shot] writes `NN-name.png`.
 * The JS side (scripts/native-shots/js-reference.mjs) takes the same named states.
 */
class Session(
    val save: String = STORE_SAVE,
    val lang: String = "de",
    val store: Boolean = false,
    val script: Capture.(ShotGame) -> Unit,
)

/** Callback that renders the current state (3D + overlay) under [name]. */
fun interface Capture {
    fun shot(name: String)
}

/** A save wearing [skin] and [trail] (both owned). */
private fun wearing(skin: String, trail: String, hat: String = "none") =
    """{"coins":2400,"best":32,"runs":6,"tutorialDone":true,"achieved":["score10","score25"],""" +
        """"items":{"skin":["sunny","$skin"],"trail":["none","$trail"],"hat":["none","$hat"]},""" +
        """"equip":{"skin":"$skin","trail":"$trail","hat":"$hat"}}"""

object Shots {
    const val WIDTH = 1080
    // Play phone screenshots must be no taller than twice their width; 9:16 is recommended.
    const val HEIGHT = 1920
    /** 1080 physical pixels at devicePixelRatio 2.625 (about 412 CSS px wide). */
    const val DENSITY = 2.625f

    val sessions: List<Session> = listOf(
        // Menus.
        Session { g ->
            g.advance(1.5)
            shot("01-menu")
            g.post(UiCommand.OpenShop(true))
            g.post(UiCommand.SelectShopTab(ShopTab.Skin))
            g.post(UiCommand.ShopItem(Kind.Skin, "cardinal"))
            g.post(UiCommand.ShopAction)
            g.advance(2.5)
            shot("02-shop-skins")
            g.post(UiCommand.SelectShopTab(ShopTab.Hat))
            g.post(UiCommand.ShopItem(Kind.Hat, "crown"))
            g.advance(2.5)
            shot("03-shop-hats")
            g.post(UiCommand.SelectShopTab(ShopTab.World))
            g.post(UiCommand.ShopItem(Kind.World, "candy"))
            g.advance(3.0)
            shot("04-shop-worlds")
            g.post(UiCommand.SelectShopTab(ShopTab.Upgrade))
            g.advance(1.5)
            shot("05-shop-upgrades")
        },
        Session(store = true) { g ->
            g.post(UiCommand.OpenShop(true))
            g.post(UiCommand.SelectShopTab(ShopTab.Skin))
            g.post(UiCommand.ShopItem(Kind.Skin, "gold"))
            g.advance(2.5)
            shot("06-shop-store")
        },
        Session { g ->
            g.post(UiCommand.OpenAchievements(true))
            g.advance(2.0)
            shot("07-achievements")
        },
        // A run through the zones (store-shots: park, herbstwald, cactus, rainbow).
        Session { g ->
            g.startRun()
            g.run(9.0)
            shot("08-run-park")
            g.run(90.0) { g.state.zone >= 1 }
            g.run(3.0)
            shot("09-zone-2")
            g.run(90.0) { g.state.zone >= 2 }
            g.run(2.0)
            shot("10-zone-3")
            cactus(g)
            shot("11-cactus")
            g.run(90.0) { g.state.zone >= 3 }
            g.run(3.0)
            shot("12-zone-4")
            crash(g)
            g.advance(0.1)
            shot("16-crash")
            g.advance(1.5)
            shot("17-gameover")
        },
        // The golden record marker on the row that beats the previous best (best >= 5).
        Session(save = """{"best":5,"runs":6,"tutorialDone":true,"coins":120}""") { g ->
            g.startRun()
            g.run(1.0)
            // Normally the row with index == best; here simply the third row ahead.
            g.sim.gates.filter { it.active && !it.passed }.sortedByDescending { it.z }.getOrNull(2)?.record = true
            g.advance(0.2)
            shot("25-record-marker")
        },
        // Game over with a ready rewarded ad: the gold "+N coins (ad)" button.
        Session(store = true) { g ->
            g.startRun()
            g.run(8.0)
            g.state.coins = 17
            crash(g)
            g.advance(1.6)
            shot("26-gameover-x2")
        },
        // Crash near the record (best 32) with a ready revive ad: the "Weiterfliegen?" offer.
        Session(store = true) { g ->
            g.startRun()
            g.run(8.0)
            g.state.score = 30
            crash(g)
            g.advance(0.8)
            shot("27-revive")
        },
        // Wandering gap: the open column (right) trades places with the pipe in the middle.
        Session { g ->
            g.startRun()
            g.run(4.0)
            wander(g, 0.15)
            shot("11b-wander-start")
            wander(g, 0.5)
            shot("11c-wander-swap")
        },
        Session { g ->
            g.startRun()
            g.run(5.0)
            g.sim.debug.activatePower(PowerType.Star)
            g.run(1.5)
            shot("13-power-star")
        },
        Session { g ->
            g.startRun()
            g.run(5.0)
            g.sim.debug.activatePower(PowerType.Magnet)
            g.run(1.5)
            shot("14-power-magnet")
        },
        Session { g ->
            g.startRun()
            g.run(5.0)
            g.sim.debug.activatePower(PowerType.Mini)
            g.run(1.5)
            shot("15-power-mini")
        },
        // The last 1.5 s of a power-up: the ring around the bird blinks (here its "off" half).
        Session { g ->
            g.startRun()
            g.run(5.0)
            g.sim.debug.activatePower(PowerType.Mini)
            g.run(7.0)
            shot("34-mini-before-end")
            g.run(2.0) { g.state.powerEnding(PowerType.Mini) }
            g.run(1.0) { g.state.time * 4 % 1 >= 0.5 }
            shot("34b-mini-ending")
        },
        // Shield: the pickup ahead, the bubble with its HUD chip, and the pop on a blocked lane.
        Session { g ->
            g.startRun()
            g.run(5.8)
            val pickup = g.sim.pickups.first { it.type == PowerType.Shield && !it.active }
            pickup.active = true
            pickup.visible = true
            pickup.x = -3.0
            pickup.y = 5.5
            pickup.z = -5.0
            g.advance(0.1)
            shot("28-shield-pickup")
            pickup.active = false
            pickup.visible = false
            g.sim.debug.activatePower(PowerType.Shield)
            g.run(1.5)
            shot("28b-power-shield")
            g.sim.debug.setGod(false)
            val row = g.sim.gates.filter { it.active && !it.passed }.maxByOrNull { it.z }
            g.sim.debug.scriptedRow(-2.5, listOf(GapSpec(5.0, 5.0), null, GapSpec(5.0, 5.0)), row)
            g.state.lane = 1
            g.state.x = 0.0
            while (g.state.power(PowerType.Shield) > 0) g.advance(1.0 / 30)
            g.advance(0.17)
            shot("28c-shield-pop")
        },
        // Fever running, then lost on a row passed with room to spare.
        Session { g ->
            g.startRun()
            g.run(5.8)
            passRow(g, 1.5, chain = 3)
            g.advance(0.2)
            shot("33-fever")
            passRow(g, 5.0, chain = 4)
            g.advance(0.2)
            shot("33b-fever-end")
        },
        // Formations with their coin line, and the toast for a clean one.
        Session { g ->
            formation(g, Formation.Slalom)
            shot("30-formation-slalom")
        },
        Session { g ->
            formation(g, Formation.Staircase)
            shot("30b-formation-staircase")
            g.run(12.0) { g.ui.toast != null }
            g.run(0.4)
            shot("30c-formation-toast")
        },
        Session { g ->
            formation(g, Formation.Tunnel)
            shot("30d-formation-tunnel")
        },
        Session { g ->
            g.startRun()
            g.run(4.0)
            g.post(UiCommand.Back)
            g.advance(0.5)
            shot("18-pause")
        },
        // First launch: the guided tutorial run.
        Session(save = "{}") { g ->
            g.advance(1.0)
            shot("19-tutorial-flap")
            g.post(UiCommand.Touch(0.5f, 0.6f))
            g.post(UiCommand.TouchUp)
            var t = 0.0
            while (g.state.tutorialStep != TutorialStep.Switch && g.state.mode == GameMode.Playing && t < 30) {
                if (g.state.y < 5.2 && g.state.vy < 2) g.sim.flap()
                g.advance(1.0 / 30)
                t += 1.0 / 30
            }
            g.advance(0.6)
            shot("20-tutorial-dodge")
        },
        // Skins and trails in flight.
        Session(save = wearing("galaxy", "rainbow")) { g ->
            g.startRun()
            g.run(4.0)
            shot("21-skin-galaxy-rainbow")
        },
        Session(save = wearing("gold", "fire", hat = "crown")) { g ->
            g.startRun()
            g.run(4.0)
            shot("22-skin-gold-fire")
        },
        Session(save = wearing("diamond", "stardust", hat = "halo")) { g ->
            g.advance(1.5)
            g.post(UiCommand.OpenShop(true))
            g.post(UiCommand.SelectShopTab(ShopTab.Trail))
            g.advance(2.5)
            shot("23-shop-trail-diamond")
        },
        Session(lang = "en") { g ->
            g.advance(1.5)
            shot("24-menu-en")
        },
        // The height marker in every zone: a ring where the bird fits, a cross where it would crash.
        Session { g ->
            g.startRun()
            g.run(1.0)
            for (zone in 0..3) {
                if (zone > 0) g.sim.debug.jumpToZone(zone)
                g.run(3.2)
                marker(g, fits = true)
                shot("31-ring-zone${zone + 1}")
                marker(g, fits = false)
                shot("31-cross-zone${zone + 1}")
            }
        },
        Session { g ->
            g.post(UiCommand.OpenSettings(true))
            g.advance(1.0)
            shot("32-settings")
            g.post(UiCommand.SetReducedMotion(true))
            g.advance(0.1)
            shot("32b-settings-reduced-motion")
        },
        // A new player's menu: how-to and power-up legend.
        Session(save = """{"runs":1,"tutorialDone":true}""") { g ->
            g.advance(1.5)
            shot("29-menu-first-runs")
        },
    )

    /** In zone 2, just past the first row of [kind]: the coin points to the second one. */
    private fun formation(g: ShotGame, kind: Formation) {
        g.startRun()
        g.run(1.0)
        g.sim.debug.jumpToZone(1)
        g.state.score = 14
        g.run(3.2) // the zone banner is gone
        check(g.sim.debug.startFormation(kind))
        val first = g.sim.gates.first { it.formation != null && it.formationStep == 0 }
        g.advance(1.0 / 30)
        g.run(10.0) { first.z > -26 }
        // Not invincible from here on: only a clean flight pays.
        g.sim.debug.setGod(false)
        g.run(10.0) { first.z > 3 }
        check(g.state.mode == GameMode.Playing)
    }

    /** A row ahead whose gap the bird is level with ([fits]) or well below. */
    private fun marker(g: ShotGame, fits: Boolean) {
        val s = g.state
        val row = g.sim.gates.filter { it.active && !it.passed }.maxByOrNull { it.z }
        val gap = GapSpec(if (fits) 5.6 else 9.0, 4.4)
        g.sim.debug.scriptedRow(-16.0, listOf(gap, gap, gap), row)
        s.lane = 1
        s.x = 0.0
        s.y = 5.6
        s.vy = 0.0
        g.advance(1.0 / 30)
    }

    /** Flies level through a row with gaps of [size], with [chain] near misses before it. */
    private fun passRow(g: ShotGame, size: Double, chain: Int) {
        val s = g.state
        g.sim.debug.setGod(false)
        s.nearChain = chain
        val row = g.sim.gates.filter { it.active && !it.passed }.maxByOrNull { it.z }
        val gap = GapSpec(5.0, size)
        val scripted = g.sim.debug.scriptedRow(-2.5, listOf(gap, gap, gap), row)
        scripted.minClear = null
        while (!scripted.passed) {
            s.y = 5.0
            s.vy = 0.0
            g.advance(1.0 / 30)
        }
        g.sim.debug.setGod(true)
        s.vy = 6.0
    }

    /** No god mode, dive into the ground. */
    private fun crash(g: ShotGame) {
        g.sim.debug.setGod(false)
        for (p in PowerType.entries) g.state.power[p.ordinal] = 0.0
        g.state.grace = 0.0
        var t = 0.0
        while (g.state.mode == GameMode.Playing && t < 10) {
            g.state.vy = -22.0
            g.advance(1.0 / 30)
            t += 1.0 / 30
        }
    }

    /** store-shots.mjs "kaktus": a real row with a fully risen cactus next to the bird. */
    private fun cactus(g: ShotGame) {
        val s = g.state
        val row = g.sim.gates.filter { it.active && !it.passed }.maxByOrNull { it.z }
        g.sim.debug.scriptedRow(
            -5.5,
            listOf(GapSpec(5.0, 5.0), GapSpec(5.4, 5.0, plant = true, plantOffset = 0.0), GapSpec(5.0, 5.0)),
            row,
        )
        s.lane = 0
        s.x = -3.0
        s.y = 5.2
        val bar = 240.0 / 124
        s.time = 2.95 * 60 / 124 + ceil(s.time / bar) * bar - 1.0 / 30
        g.advance(1.0 / 30)
    }

    /** A scripted wandering-gap row ahead of the bird, posed at slide progress [t]. */
    private fun wander(g: ShotGame, t: Double) {
        val s = g.state
        val row = g.sim.gates.filter { it.active && !it.passed }.maxByOrNull { it.z }
        val z = -(GateRows.WANDER_START - t * (GateRows.WANDER_START - GateRows.WANDER_END)) * s.speed
        g.sim.debug.scriptedRow(z, listOf(GapSpec(5.4, 4.4), GapSpec(5.8, 4.4, wanderFrom = 2), null), row)
        s.lane = 1
        s.x = 0.0
        s.y = 5.6
        g.advance(1.0 / 30)
    }
}
