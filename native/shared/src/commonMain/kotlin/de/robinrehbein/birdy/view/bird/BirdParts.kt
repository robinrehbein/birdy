package de.robinrehbein.birdy.view.bird

import de.robinrehbein.birdy.engine.math.Vec3
import de.robinrehbein.birdy.engine.mesh.Primitives
import de.robinrehbein.birdy.engine.mesh.rotateX
import de.robinrehbein.birdy.engine.scene.Material
import de.robinrehbein.birdy.engine.scene.Mesh
import de.robinrehbein.birdy.engine.scene.Node
import de.robinrehbein.birdy.engine.scene.Side
import de.robinrehbein.birdy.engine.scene.StandardMaterial
import de.robinrehbein.birdy.meta.Kind
import de.robinrehbein.birdy.view.bird.BirdShapes.bodyRing
import de.robinrehbein.birdy.view.bird.BirdShapes.decal
import de.robinrehbein.birdy.view.bird.BirdShapes.disc
import de.robinrehbein.birdy.view.bird.BirdShapes.overEyes
import de.robinrehbein.birdy.view.bird.BirdShapes.sphere
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Workshop parts per category, keyed by catalog id (bird.js `buildParts`). */
internal class BirdParts(
    val pattern: Map<String, Node>,
    val hat: Map<String, Node>,
    val eyes: Map<String, Node>,
    val beak: Map<String, Node>,
    /** `hat.cap.userData.propeller`, spun by `animateWings`. */
    val propeller: Node,
    /** `hat.halo.userData.ring`, bobbed by `animateWings`. */
    val haloRing: Mesh,
) {
    fun of(kind: Kind): Map<String, Node> = when (kind) {
        Kind.Pattern -> pattern
        Kind.Hat -> hat
        Kind.Eyes -> eyes
        Kind.Beak -> beak
        else -> emptyMap()
    }

    companion object {
        fun build(beakMat: Material, beakLowMat: Material, patDark: Material, patLight: Material, roundBeak: Node): BirdParts {
            val dark = flatMat(0x2e2530)
            val pink = flatMat(0xff8fb0)
            val red = flatMat(0xff3864)
            val gold = StandardMaterial().apply {
                color.setHex(0xffc629); roughness = 0.3f; metalness = 0.6f; flatShading = true
            }

            // Patterns
            val pattern = LinkedHashMap<String, Node>()
            pattern["plain"] = Node()
            pattern["cheeks"] = group(
                *listOf(-1, 1).map { s ->
                    decal(disc(0.115), pink, Vec3(s * 0.74f, 0.01f, -0.67f), lift = 0.008f).scaled(1.18, 1.0, 0.88)
                }.toTypedArray(),
            )
            pattern["spots"] = group(
                *listOf(
                    doubleArrayOf(0.32, 0.82, 0.38, 0.105), doubleArrayOf(-0.36, 0.76, 0.42, 0.12),
                    doubleArrayOf(0.0, 0.52, 0.85, 0.115), doubleArrayOf(0.56, 0.42, 0.58, 0.095),
                    doubleArrayOf(-0.58, 0.36, 0.58, 0.10), doubleArrayOf(0.12, 0.94, -0.02, 0.09),
                    doubleArrayOf(-0.22, 0.18, 0.94, 0.09), doubleArrayOf(0.34, 0.14, 0.90, 0.085),
                    doubleArrayOf(-0.68, 0.52, 0.25, 0.085), doubleArrayOf(0.66, 0.56, 0.22, 0.08),
                ).map { (x, y, z, r) ->
                    decal(disc(r), patLight, Vec3(x.toFloat(), y.toFloat(), z.toFloat()), lift = 0.008f)
                }.toTypedArray(),
            )
            pattern["stripes"] = group(
                *listOf(0.12, 0.34, 0.54).map { z ->
                    bodyRing(patDark, z, 0.044, PI * 0.90).apply { rotation.z = (PI * 0.05).toFloat() }
                }.toTypedArray(),
            )
            val band = bodyRing(dark, 0.0, 0.12, PI * 2)
            band.rotation.x = (PI / 2).toFloat()
            band.scaled(0.54, 0.62, 0.6)
            band.position.set(0f, 0.26f, -0.02f)
            pattern["mask"] = group(
                band,
                decal(disc(0.12), dark, Vec3(0f, 0.36f, -0.88f), lift = 0.008f).scaled(1.4, 1.0, 0.7),
                decal(disc(0.145), dark, Vec3(0.68f, 0.28f, -0.60f), lift = 0.006f).scaled(1.25, 1.0, 0.85),
                decal(disc(0.145), dark, Vec3(-0.68f, 0.28f, -0.60f), lift = 0.006f).scaled(1.25, 1.0, 0.85),
                sphere(0.065, dark).at(0.0, 0.24, 0.65),
                sphere(0.08, dark, 1.0, 0.7, 1.4).at(0.1, 0.22, 0.66, 0.6, 0.4),
                sphere(0.08, dark, 1.0, 0.7, 1.4).at(-0.1, 0.22, 0.66, 0.6, -0.4),
            )
            val heart = decal(BirdShapes.heartGeometry(0.32), red, Vec3(0f, 0.5f, 1f), lift = 0.012f)
            heart.geometry.rotateX(-PI / 2)
            pattern["heart"] = group(heart)

            // Hats (anchored on the top of the head)
            val hat = LinkedHashMap<String, Node>()
            hat["none"] = Node()
            fun head() = Node().at(0.0, 0.5, -0.12, 0.12)
            hat["crest"] = head().apply {
                add(
                    sphere(0.08, patDark, 0.9, 1.4, 1.1).at(0.0, 0.08, 0.0),
                    Mesh(Primitives.cone(0.085, 0.36, 6), patDark).at(0.0, 0.19, 0.03, -0.52, 0.0, 0.0),
                )
                for (s in listOf(-1.0, 1.0)) {
                    add(Mesh(Primitives.cone(0.068, 0.28, 6), patDark).at(s * 0.08, 0.16, 0.09, -0.58, 0.0, -s * 0.34))
                }
            }
            val flower = Node().at(0.24, 0.055, -0.06, 0.0, 0.0, -0.52)
            val leafMat = flatMat(0x5cc828)
            for (a in listOf(0.6, 2.6)) {
                flower.add(sphere(0.075, leafMat, 1.7, 0.35, 0.85).at(cos(a) * 0.12, -0.015, sin(a) * 0.12, 0.0, -a, 0.0))
            }
            for (i in 0 until 5) {
                val a = i / 5.0 * PI * 2
                flower.add(
                    sphere(0.095, flatMat(0xffffff), 1.1, 0.45, 0.95)
                        .at(cos(a) * 0.125, 0.02, sin(a) * 0.125, 0.0, -a, 0.0),
                )
            }
            flower.add(sphere(0.075, flatMat(0xffc93c)).at(0.0, 0.05, 0.0))
            hat["flower"] = head().apply { add(flower) }
            hat["party"] = head().apply {
                val tilted = Node().at(0.0, 0.0, 0.0, 0.0, 0.0, 0.14).apply {
                    add(
                        Mesh(Primitives.cone(0.21, 0.52, 10), flatMat(0x5ad1ff)).at(0.0, 0.25, 0.0),
                        Mesh(Primitives.torus(0.215, 0.034, 6, 12), flatMat(0xffd84a)).at(0.0, 0.01, 0.0, PI / 2),
                        sphere(0.078, flatMat(0xff5a8a)).at(0.0, 0.52, 0.0),
                    )
                    val dotColors = listOf(flatMat(0xff5a8a), flatMat(0xffd84a), flatMat(0xffffff))
                    for (i in 0 until 6) {
                        val y = 0.12 + (i % 3) * 0.105
                        val r = 0.21 * (0.51 - y) / 0.52
                        val a = i / 6.0 * PI * 2 + 0.3
                        add(sphere(0.036, dotColors[i % dotColors.size]).at(cos(a) * r, y, sin(a) * r))
                    }
                }
                add(tilted)
            }
            val propeller = Node().at(0.0, 0.4, 0.0)
            propeller.add(
                sphere(0.06, flatMat(0xffd84a), 3.2, 0.35, 1.0).at(0.17, 0.0, 0.0),
                sphere(0.06, flatMat(0x5ad1ff), 3.2, 0.35, 1.0).at(-0.17, 0.0, 0.0),
                sphere(0.045, flatMat(0xffd84a)).at(0.0, 0.02, 0.0),
            )
            hat["cap"] = head().apply {
                add(
                    Mesh(Primitives.sphere(0.31, 12, 6, 0.0, PI * 2, 0.0, PI / 2), flatMat(0xe8453c)).at(0.0, -0.02, 0.0),
                    Mesh(Primitives.torus(0.305, 0.024, 6, 14), flatMat(0xffd84a)).at(0.0, -0.01, 0.0, PI / 2),
                    Mesh(Primitives.cylinder(0.23, 0.23, 0.034, 12, 1, false, -PI / 2, PI), flatMat(0x2f86d0))
                        .at(0.0, -0.01, -0.18, 0.0, PI),
                    Mesh(Primitives.cylinder(0.02, 0.02, 0.14, 6), flatMat(0x555555)).at(0.0, 0.33, 0.0),
                    propeller,
                )
            }
            hat["tophat"] = head().apply {
                add(
                    Mesh(Primitives.cylinder(0.38, 0.38, 0.045, 14), dark).at(0.0, 0.0, 0.0),
                    Mesh(Primitives.cylinder(0.25, 0.21, 0.44, 14), dark).at(0.0, 0.23, 0.0),
                    Mesh(Primitives.cylinder(0.228, 0.22, 0.085, 14), red).at(0.0, 0.08, 0.0),
                    Mesh(Primitives.box(0.085, 0.075, 0.03), gold).at(0.0, 0.08, -0.225),
                )
            }
            val steel = StandardMaterial().apply {
                color.setHex(0xa9b3bd); roughness = 0.38f; metalness = 0.35f; flatShading = true
            }
            val ivory = flatMat(0xfff3d6)
            hat["viking"] = head().apply {
                add(
                    Mesh(Primitives.sphere(0.36, 12, 6, 0.0, PI * 2, 0.0, PI / 2), steel).at(0.0, -0.1, 0.0),
                    Mesh(Primitives.torus(0.365, 0.028, 5, 12, PI), steel).at(0.0, -0.1, 0.0, 0.0, PI / 2, 0.0),
                    Mesh(Primitives.cylinder(0.37, 0.37, 0.075, 14), gold).at(0.0, -0.08, 0.0),
                )
                for (i in 0 until 4) {
                    val a = (i + 0.5) / 4.0 * PI * 2
                    add(sphere(0.028, gold).at(cos(a) * 0.372, -0.08, sin(a) * 0.372))
                }
                for (s in listOf(-1.0, 1.0)) {
                    add(
                        Mesh(Primitives.cylinder(0.085, 0.095, 0.07, 8), gold).at(s * 0.33, 0.02, 0.0, 0.0, 0.0, -s * 1.15),
                        Mesh(Primitives.cylinder(0.055, 0.08, 0.20, 8), ivory).at(s * 0.43, 0.08, 0.0, 0.0, 0.0, -s * 1.05),
                        Mesh(Primitives.cone(0.055, 0.24, 8), ivory).at(s * 0.54, 0.24, 0.0, 0.0, 0.0, -s * 0.28),
                    )
                }
            }
            val crownBand = StandardMaterial().apply {
                color.setHex(0xffc629); roughness = 0.3f; metalness = 0.6f; flatShading = true; side = Side.Double
            }
            val velvet = flatMat(0xa81c3a)
            hat["crown"] = head().apply {
                add(
                    Mesh(Primitives.cylinder(0.25, 0.22, 0.15, 10, 1, true), crownBand).at(0.0, 0.02, 0.0),
                    Mesh(Primitives.torus(0.225, 0.024, 6, 14), gold).at(0.0, -0.055, 0.0, PI / 2),
                    Mesh(Primitives.sphere(0.205, 10, 5, 0.0, PI * 2, 0.0, PI / 2), velvet).at(0.0, -0.03, 0.0),
                )
                val blue = flatMat(0x4ab8ff)
                for (i in 0 until 5) {
                    val a = i / 5.0 * PI * 2
                    add(
                        Mesh(Primitives.cone(0.06, 0.15, 4), gold).at(cos(a) * 0.23, 0.155, sin(a) * 0.23),
                        sphere(0.026, gold).at(cos(a) * 0.23, 0.235, sin(a) * 0.23),
                        sphere(0.035, if (i % 2 == 1) red else blue).at(cos(a) * 0.242, 0.02, sin(a) * 0.242),
                    )
                }
            }
            val haloMat = StandardMaterial().apply {
                color.setHex(0xffe066); emissive.setHex(0xffc629); emissiveIntensity = 0.65f; flatShading = true
                userData[OWN_GLOW] = true
            }
            val ring = Mesh(Primitives.torus(0.27, 0.052, 8, 24), haloMat).at(0.0, 0.34, 0.0, PI / 2)
            hat["halo"] = head().apply { add(ring) }

            // Eyes
            val eyes = LinkedHashMap<String, Node>()
            eyes["normal"] = Node()
            eyes["lashes"] = overEyes(0.10f) {
                group(
                    *listOf(-0.095, 0.0, 0.095).map { x ->
                        Mesh(Primitives.box(0.026, 0.13, 0.026), dark).at(x, 0.215, 0.01, 0.22, 0.0, -x * 2.8)
                    }.toTypedArray(),
                )
            }
            eyes["brows"] = overEyes(0.15f) { side ->
                group(Mesh(Primitives.box(0.32, 0.072, 0.075), dark).at(0.0, 0.205, 0.03, 0.0, 0.0, side * -0.35))
            }
            fun discLens(material: Material) = Mesh(disc(0.205).rotateX(PI / 2), material)
            fun bridge(material: Material) = Mesh(Primitives.box(0.86, 0.045, 0.042), material).at(0.0, 0.285, -0.705)
            fun addTemples(parent: Node, material: Material) {
                for (side in listOf(-1.0, 1.0)) {
                    parent.add(Mesh(Primitives.box(0.035, 0.04, 0.42), material).at(side * 0.66, 0.28, -0.24, 0.0, -side * 0.22, 0.0))
                }
            }
            val glintMat = flatMat(0xffffff)
            val shadesMat = StandardMaterial().apply {
                color.setHex(0x161822); roughness = 0.12f; metalness = 0.45f; flatShading = true
            }
            eyes["shades"] = overEyes(0.275f) {
                group(
                    Mesh(Primitives.torus(0.21, 0.026, 6, 16), dark),
                    discLens(shadesMat),
                    Mesh(Primitives.box(0.035, 0.15, 0.012), glintMat).at(-0.06, 0.04, 0.018, 0.0, 0.0, -0.55),
                )
            }.apply {
                add(bridge(dark))
                addTemples(this, dark)
            }
            val heartLensMat = StandardMaterial().apply {
                color.setHex(0xff2e63); roughness = 0.18f; metalness = 0.2f; flatShading = true
            }
            val heartFrameMat = flatMat(0xffe0ec)
            eyes["hearts"] = overEyes(0.275f) {
                group(
                    Mesh(BirdShapes.heartGeometry(0.235), heartFrameMat).scaled(1.0, 1.0, 0.8).at(0.0, 0.0, -0.008),
                    Mesh(BirdShapes.heartGeometry(0.195), heartLensMat).at(0.0, 0.0, 0.004),
                    sphere(0.025, glintMat).at(-0.065, 0.06, 0.022),
                )
            }.apply {
                add(bridge(heartLensMat))
                addTemples(this, heartLensMat)
            }
            val leather = flatMat(0x6b3e1e)
            val goggleGlass = StandardMaterial().apply {
                color.setHex(0x9ce6ff); roughness = 0.12f; metalness = 0.35f; flatShading = true
            }
            val strap = bodyRing(leather, 0.0, 0.06)
            strap.rotation.x = (PI / 2).toFloat()
            strap.scaled(0.53, 0.62, 0.6)
            strap.position.set(0f, 0.3f, 0f)
            eyes["goggles"] = overEyes(0.275f) {
                group(
                    Mesh(Primitives.torus(0.215, 0.05, 6, 16), leather),
                    Mesh(Primitives.torus(0.188, 0.02, 5, 16), gold).at(0.0, 0.0, 0.02),
                    Mesh(disc(0.185).rotateX(PI / 2), goggleGlass),
                    Mesh(Primitives.box(0.03, 0.12, 0.01), glintMat).at(-0.055, 0.045, 0.022, 0.0, 0.0, -0.5),
                )
            }.apply {
                add(bridge(leather))
                add(strap)
            }

            // Beaks (round = the default built by BirdRig)
            val beak = LinkedHashMap<String, Node>()
            beak["round"] = roundBeak
            beak["duck"] = BeakShapes.duck(beakMat, beakLowMat)
            beak["hook"] = BeakShapes.eagle(beakMat, beakLowMat)
            beak["toucan"] = BeakShapes.toucan()
            return BirdParts(pattern, hat, eyes, beak, propeller, ring)
        }

        /** `material.userData.ownGlow`: excluded from the group-wide `setGlow`. */
        const val OWN_GLOW = "ownGlow"
    }
}
