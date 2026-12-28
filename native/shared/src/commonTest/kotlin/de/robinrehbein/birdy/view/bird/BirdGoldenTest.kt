package de.robinrehbein.birdy.view.bird

import de.robinrehbein.birdy.Golden
import de.robinrehbein.birdy.engine.assertClose
import de.robinrehbein.birdy.engine.d
import de.robinrehbein.birdy.engine.get
import de.robinrehbein.birdy.engine.i
import de.robinrehbein.birdy.engine.list
import de.robinrehbein.birdy.engine.math.Color
import de.robinrehbein.birdy.engine.math.Vec3
import de.robinrehbein.birdy.engine.scene.Mesh
import de.robinrehbein.birdy.engine.scene.PerspectiveCamera
import de.robinrehbein.birdy.engine.scene.Scene
import de.robinrehbein.birdy.engine.scene.StandardMaterial
import de.robinrehbein.birdy.game.GameMode
import de.robinrehbein.birdy.game.PowerType
import de.robinrehbein.birdy.game.sim.FakeProgress
import de.robinrehbein.birdy.game.sim.squashAmount
import de.robinrehbein.birdy.game.sim.updateBirdVisual
import de.robinrehbein.birdy.meta.Catalog
import de.robinrehbein.birdy.meta.Kind
import de.robinrehbein.birdy.view.FrameInfo
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BirdGoldenTest {
    @Test
    fun wingColorRuleForAllSkins() {
        val g = Golden.json("bird-fx-wing-color-rule.json")
        val rows = g["perSkinResults"].list
        assertEquals(Catalog.skins.size, rows.size)
        for (r in rows) {
            val id = r["id"].jsonPrimitive.content
            val skin = Catalog.skins.first { it.id == id }
            val wc = wingColor(skin)
            val tinted = r["branch"].jsonPrimitive.content == "bodyTinted"
            assertEquals(tinted, wc.wing != skin.wing || wc.cover != skin.cover, "$id branch")
            assertEquals(r["cover"].i, wc.cover, "$id cover")
            if (tinted) {
                // The generator lerps the sRGB bytes; bird.js uses three.js Color.lerp, which (with
                // ColorManagement on) lerps linear components. We follow three.js, e.g. sunny ->
                // 0xf8d65d (three r186) where the fixture says 0xf8d54e.
                assertEquals(Color.hex(skin.body).lerp(Color.hex(skin.belly), 0.12).getHex(), wc.wing, "$id wing")
                assertEquals(srgbLerp(skin.body, skin.belly, 0.12), r["wing"].i, "$id fixture formula")
            } else {
                assertEquals(r["wing"].i, wc.wing, "$id wing")
            }
            // The rig applies it to the shared wing/cover materials.
            val rig = BirdRig()
            rig.setSkin(skin)
            assertEquals(wc.wing, rig.material("wing").color.getHex(), "$id wing material")
            assertEquals(wc.cover, rig.material("cover").color.getHex(), "$id cover material")
        }
    }

    @Test
    fun sunnyWingMatchesThreeJs() {
        assertEquals(0xf8d65d, wingColor(Catalog.skins[0]).wing)
    }

    private fun srgbLerp(a: Int, b: Int, t: Double): Int {
        fun ch(h: Int, s: Int) = (h shr s) and 0xff
        fun mix(s: Int): Int = kotlin.math.floor((ch(a, s) / 255.0 + (ch(b, s) / 255.0 - ch(a, s) / 255.0) * t) * 255 + 0.5).toInt()
        return (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    @Test
    fun animateWingsMatchesGolden() {
        val g = Golden.json("bird-fx-wing-animate.json")
        val rig = BirdRig()
        for (s in g["phaseSamples"].list) checkPose(rig, s)
        for (s in g["simulation60fps_flapAtFrame0"].list) checkPose(rig, s)
    }

    private fun checkPose(rig: BirdRig, s: kotlinx.serialization.json.JsonElement) {
        rig.animateWings(s["phase"].d)
        val w = rig.wingRotations()
        val a = s["wingRotZ_perSide"].d
        assertClose(-a, w[0].toDouble(), 2e-6, "left wing")
        assertClose(a, w[1].toDouble(), 2e-6, "right wing")
        assertClose(s["propellerRotY"].d, rig.propellerRotY.toDouble(), 1e-5, "propeller")
        assertClose(s["haloRingY"].d, rig.haloRingY.toDouble(), 1e-6, "halo")
    }

    @Test
    fun wingSpeedRelaxationFeedsTheRig() {
        // The simulation integrates wing speed/phase; the view animates from state.wingPhase.
        val g = Golden.json("bird-fx-wing-animate.json")
        val h = harness()
        val s = h.sim.state
        s.wingSpeed = 38.0
        s.wingPhase = 0.0
        for (row in g["simulation60fps_flapAtFrame0"].list) {
            h.sim.updateBirdVisual(DT)
            h.view.update(h.frame(DT))
            assertClose(row["wingSpeed"].d, s.wingSpeed, 1e-5, "wingSpeed")
            assertClose(row["phase"].d, s.wingPhase, 1e-5, "phase")
            assertClose(row["wingRotZ_perSide"].d, h.view.rig.wingRotations()[1].toDouble(), 2e-5, "rot")
        }
    }

    @Test
    fun squashStretchMatchesGolden() {
        val g = Golden.json("bird-fx-squash-stretch.json")
        val h = harness()
        val s = h.sim.state
        s.mode = GameMode.Ready
        val frames = g["frames"].list
        // Frame 0 is the flap itself (squash = 1, not decayed yet).
        assertClose(frames[0]["q"].d, squashAmount(1.0), 1e-6)
        s.squash = 1.0
        for (f in frames.drop(1)) {
            h.sim.updateBirdVisual(DT)
            h.view.update(h.frame(DT))
            assertClose(f["squash"].d, s.squash, 1e-6, "squash")
            val sc = h.view.rig.root.scale
            assertClose(f["scale"]["x"].d, sc.x.toDouble(), 1e-5, "x frame ${f["frame"].i}")
            assertClose(f["scale"]["y"].d, sc.y.toDouble(), 1e-5, "y")
            assertClose(f["scale"]["z"].d, sc.z.toDouble(), 1e-5, "z")
        }
    }

    @Test
    fun viewCopiesPoseBlinkAndDeathSplat() {
        val h = harness()
        val s = h.sim.state
        s.mode = GameMode.Playing
        s.x = 3.0; s.y = 6.0
        s.pose.rotX = 0.3; s.pose.rotZ = -0.2
        s.pose.scaleX = 1.43; s.pose.scaleY = 0.792; s.pose.scaleZ = 1.375
        s.pose.visible = false
        h.view.update(h.frame(0.0))
        val g = h.view.rig.root
        assertEquals(3f, g.position.x)
        assertEquals(6f, g.position.y)
        assertEquals(0.3f, g.rotation.x)
        assertEquals(-0.2f, g.rotation.z)
        assertEquals(0.792f, g.scale.y)
        assertFalse(g.visible)
        // Over: wings freeze.
        s.mode = GameMode.Over
        s.wingPhase = 1.0
        h.view.rig.animateWings(0.0)
        h.view.update(h.frame(0.0))
        assertEquals(0f, h.view.rig.wingRotations()[1])
    }

    @Test
    fun rainbowGlowSkipsHalo() {
        val h = harness()
        val s = h.sim.state
        s.mode = GameMode.Playing
        s.time = 0.2
        s.power[PowerType.Star.ordinal] = 3.0
        h.view.update(h.frame(0.0))
        val expected = Color().setHSL(0.3, 1.0, 0.5).multiplyScalar(0.48f)
        val rig = h.view.rig
        assertEquals(expected.getHex(), rig.material("body").emissive.getHex())
        assertTrue(rig.glowMaterials.isNotEmpty())
        assertFalse(rig.haloMaterial in rig.glowMaterials)
        assertEquals(0xffc629, rig.haloMaterial.emissive.getHex())
        // Star over: glow off, halo untouched.
        s.power[PowerType.Star.ordinal] = 0.0
        h.view.update(h.frame(0.0))
        assertEquals(0, rig.material("body").emissive.getHex())
        assertEquals(0xffc629, rig.haloMaterial.emissive.getHex())
        // Every bird mesh material without OWN_GLOW is in the glow set; OWN_GLOW materials are excluded.
        var meshes = 0
        var ownGlowExcluded = 0
        rig.root.traverse { n ->
            val m = (n as? Mesh)?.material as? StandardMaterial ?: return@traverse
            meshes++
            if (m.userData[BirdParts.OWN_GLOW] == true) {
                assertFalse(m in rig.glowMaterials)
                ownGlowExcluded++
            } else {
                assertTrue(m in rig.glowMaterials)
            }
        }
        assertTrue(meshes > 40)
        assertTrue(ownGlowExcluded >= 6, "eyes, pupils, highlights, halo, and dark eyewear excluded ($ownGlowExcluded)")
    }

    @Test
    fun lookIsRadioPerCategory() {
        val rig = BirdRig()
        rig.setLook(BirdLook(pattern = "spots", hat = "crown", eyes = "shades", beak = "toucan"))
        for (kind in BirdLook.WORKSHOP_KINDS) {
            val parts = rig.part { it.of(kind) }
            val visible = parts.filterValues { it.visible }.keys
            assertEquals(setOf(rig.look.idOf(kind)), visible, "$kind")
            // Every catalog id of this kind has a part.
            for (item in Catalog.items(kind)) assertNotNull(parts[item.id], "${kind.id}:${item.id}")
        }
        rig.setLook(BirdLook())
        assertTrue(rig.part { it.beak }.getValue("round").visible)
        assertFalse(rig.part { it.hat }.getValue("crown").visible)
    }

    @Test
    fun skinMaterialsAndFx() {
        val rig = BirdRig()
        val gold = Catalog.skins.first { it.metal }
        rig.setSkin(gold)
        assertEquals(0.55f, rig.material("body").metalness)
        assertEquals(0f, rig.material("beak").metalness)
        assertEquals(0.3f, rig.material("beak").roughness)
        assertEquals(0.3f, rig.material("tail").roughness)
        val sunny = Catalog.skins[0]
        rig.setSkin(sunny)
        assertEquals(0.45f, rig.material("tail").roughness)
        assertEquals(0.55f, rig.material("belly").roughness)
        assertEquals(0f, rig.material("body").metalness)
        assertEquals(sunny.body, rig.material("body").color.getHex())
        assertNull(rig.material("body").patch)
        for (skin in Catalog.skins.filter { it.fx != null }) {
            rig.setSkin(skin)
            assertEquals(SkinFx.fxId(skin.fx), rig.skinFx.active, skin.id)
            assertTrue(SkinFx.fxId(skin.fx) > 0, "${skin.fx} is a known effect")
            for (key in listOf("body", "belly", "wing", "cover", "tail")) assertNotNull(rig.material(key).patch, "$key patched")
            assertNull(rig.material("beak").patch)
        }
        rig.setSkin(sunny)
        assertEquals(0, rig.skinFx.active)
        assertNull(rig.material("wing").patch)
        assertEquals(7, Catalog.skins.count { it.fx != null })
    }

    @Test
    fun patternColoursFollowSkin() {
        val rig = BirdRig()
        val skin = Catalog.skins.first { it.id == "parrot" }
        rig.setSkin(skin)
        rig.setLook(BirdLook(pattern = "stripes"))
        val stripe = rig.part { it.pattern }.getValue("stripes").children[0] as Mesh
        assertEquals(skin.tail, stripe.material.color.getHex())
        rig.setLook(BirdLook(pattern = "spots"))
        val spot = rig.part { it.pattern }.getValue("spots").children[0] as Mesh
        assertEquals(skin.belly, spot.material.color.getHex())
        rig.setSkin(skin.copy(belly = skin.body))
        assertEquals(0xffffff, spot.material.color.getHex())

        // High-contrast adaptive overrides on tricky skins.
        val cheek = rig.part { it.pattern }.getValue("cheeks").children[0] as Mesh
        val maskBand = rig.part { it.pattern }.getValue("mask").children[0] as Mesh
        rig.setSkin(Catalog.skins.first { it.id == "snowy" })
        assertEquals(0x8da4bd, spot.material.color.getHex())
        rig.setSkin(Catalog.skins.first { it.id == "lava" })
        assertEquals(0xffb03a, spot.material.color.getHex())
        assertEquals(0xff7a1a, stripe.material.color.getHex())
        assertEquals(0x6e5f8a, maskBand.material.color.getHex())
        rig.setSkin(Catalog.skins.first { it.id == "sunny" })
        assertEquals(0xd98a18, stripe.material.color.getHex())
        rig.setSkin(Catalog.skins.first { it.id == "penguin" })
        assertEquals(0x7ea6c8, stripe.material.color.getHex())
        assertEquals(0x6e5f8a, maskBand.material.color.getHex())
        rig.setSkin(Catalog.skins.first { it.id == "galaxy" })
        assertEquals(0x6e5f8a, maskBand.material.color.getHex())
        rig.setSkin(Catalog.skins.first { it.id == "flamingo" })
        assertEquals(0xff3b7a, cheek.material.color.getHex())
        rig.setSkin(Catalog.skins.first { it.id == "coral" })
        assertEquals(0xffd2a6, cheek.material.color.getHex())
        rig.setSkin(Catalog.skins.first { it.id == "cardinal" })
        assertEquals(0xffb38a, cheek.material.color.getHex())
        rig.setSkin(Catalog.skins.first { it.id == "toadstool" })
        assertEquals(0xffd2a6, cheek.material.color.getHex())
    }

    @Test
    fun skinFxTimeWraps() {
        val fx = SkinFx()
        fx.tick(1234.5)
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 7), SkinFx.NAMES.indices.toList())
        assertEquals(0, SkinFx.fxId("nope"))
        assertEquals(0, SkinFx.fxId(null))
        assertEquals(7, SkinFx.fxId("toadstool"))
    }

    @Test
    fun browsSitAboveTheEyes() {
        val rig = BirdRig()
        rig.setLook(BirdLook(eyes = "brows"))
        rig.root.updateWorldMatrix(null)
        val brows = rig.part { it.eyes }.getValue("brows")
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        brows.traverse { node ->
            if (node is Mesh) {
                val p = node.geometry.positions
                for (i in p.indices step 3) {
                    val v = Vec3(p[i], p[i + 1], p[i + 2]).applyMat4(node.worldMatrix)
                    if (v.y < minY) minY = v.y
                    if (v.y > maxY) maxY = v.y
                }
            }
        }
        assertTrue(minY > 0.34f && maxY <= 0.51f, "brows must hug upper eye clear of Viking rim (minY=$minY, maxY=$maxY)")
    }

    @Test
    fun eyewearClearsThePupils() {
        val rig = BirdRig()
        val pupilCenters = listOf(Vec3(-0.50f, 0.27f, -0.50f), Vec3(0.50f, 0.27f, -0.50f))
        val pupilRadius = 0.09f
        for (id in listOf("shades", "hearts", "goggles")) {
            rig.setLook(BirdLook(eyes = id))
            rig.root.updateWorldMatrix(null)
            val node = rig.part { it.eyes }.getValue(id)
            // First 2 children placed by overEyesWrapped() are the left and right eye mounts.
            for (sideIdx in 0..1) {
                val mount = node.children[sideIdx]
                val e = mount.worldMatrix.e
                val forward = Vec3(e[8], e[9], e[10]).normalize()
                val p = Vec3(e[12], e[13], e[14])
                val distAlongNormal = p.clone().sub(pupilCenters[sideIdx]).dot(forward)
                assertTrue(
                    distAlongNormal >= pupilRadius + 0.015f,
                    "$id mount $sideIdx must clear pupil along lens normal (dist=$distAlongNormal)",
                )
            }
            // Verify arched bridge clears BeakShapes.toucan() upper ridge (y = 0.31 at z = -0.69).
            var bridgeMinY = Float.POSITIVE_INFINITY
            var bridgeVerts = 0
            for (child in node.children.drop(2)) {
                child.traverse { n ->
                    if (n is Mesh) {
                        val pos = n.geometry.positions
                        for (i in pos.indices step 3) {
                            val v = Vec3(pos[i], pos[i + 1], pos[i + 2]).applyMat4(n.worldMatrix)
                            if (kotlin.math.abs(v.x) < 0.20f && v.z < -0.65f) {
                                if (v.y < bridgeMinY) bridgeMinY = v.y
                                bridgeVerts++
                            }
                        }
                    }
                }
            }
            assertTrue(bridgeVerts > 0 && bridgeMinY > 0.31f, "$id bridge must clear toucan beak (minY=$bridgeMinY, verts=$bridgeVerts)")
        }
    }

    @Test
    fun backHeartIsRightSideUp() {
        val rig = BirdRig()
        rig.setLook(BirdLook(pattern = "heart"))
        rig.root.updateWorldMatrix(null)
        val heart = rig.part { it.pattern }.getValue("heart")
        val worldVerts = ArrayList<Vec3>()
        heart.traverse { node ->
            if (node is Mesh) {
                val p = node.geometry.positions
                for (i in p.indices step 3) {
                    worldVerts += Vec3(p[i], p[i + 1], p[i + 2]).applyMat4(node.worldMatrix)
                }
            }
        }
        val tipY = worldVerts.filter { kotlin.math.abs(it.x) < 0.02f }.minOf { it.y }
        val lobeY = worldVerts.filter { kotlin.math.abs(it.x) > 0.10f }.maxOf { it.y }
        assertTrue(lobeY > tipY + 0.15f, "heart lobes ($lobeY) must be higher than bottom tip ($tipY)")
        assertTrue(tipY > 0.34f, "heart tip ($tipY) must sit clear above the 3 tail feathers")
    }

    @Test
    fun spotsStayClearOfTail() {
        val rig = BirdRig()
        rig.setLook(BirdLook(pattern = "spots"))
        rig.root.updateWorldMatrix(null)
        val spots = rig.part { it.pattern }.getValue("spots")
        for ((idx, child) in spots.children.withIndex()) {
            val e = child.worldMatrix.e
            val dirZ = e[14] / BirdShapes.BODY.z
            assertTrue(dirZ <= 0.72f, "spot $idx normalized Z ($dirZ) must stay clear of tail feathers")
        }
    }

    @Test
    fun capBrimPointsForwardAndPartyRingTilts() {
        val rig = BirdRig()
        rig.setLook(BirdLook(hat = "cap"))
        rig.root.updateWorldMatrix(null)
        val cap = rig.part { it.hat }.getValue("cap")
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        cap.traverse { node ->
            if (node is Mesh) {
                val p = node.geometry.positions
                for (i in p.indices step 3) {
                    val v = Vec3(p[i], p[i + 1], p[i + 2]).applyMat4(node.worldMatrix)
                    if (v.x < minX) minX = v.x
                    if (v.x > maxX) maxX = v.x
                    if (v.z < minZ) minZ = v.z
                }
            }
        }
        assertTrue(minZ < -0.35f, "cap brim must extend forward toward -Z (minZ=$minZ)")
        assertTrue(kotlin.math.abs(maxX + minX) < 0.05f, "cap must stay centered in X (minX=$minX, maxX=$maxX)")

        rig.setLook(BirdLook(hat = "party"))
        val party = rig.part { it.hat }.getValue("party")
        val tiltedGroup = party.children[0]
        assertTrue(kotlin.math.abs(tiltedGroup.rotation.z) > 0.1f, "party cone + ring share tilted parent")
        assertTrue(tiltedGroup.children.size >= 3, "party cone, ring, pom-pom, and dots live together")
    }

    private class Harness(val sim: de.robinrehbein.birdy.game.GameSimulation, val view: BirdView) {
        val camera = PerspectiveCamera()
        fun frame(dt: Double) = FrameInfo(dt, sim.state.time, 0.0, sim, camera)
    }

    private fun harness(): Harness {
        val sim = de.robinrehbein.birdy.game.GameSimulation(FakeProgress(), kotlin.random.Random(1)) {}
        val view = BirdView()
        view.attach(Scene())
        return Harness(sim, view)
    }

    private companion object {
        const val DT = 1.0 / 60
    }
}
