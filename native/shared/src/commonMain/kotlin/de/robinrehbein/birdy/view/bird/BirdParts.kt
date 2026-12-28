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
import de.robinrehbein.birdy.view.bird.BirdShapes.domedDecal
import de.robinrehbein.birdy.view.bird.BirdShapes.horizonDecal
import de.robinrehbein.birdy.view.bird.BirdShapes.overEyes
import de.robinrehbein.birdy.view.bird.BirdShapes.overEyesUpright
import de.robinrehbein.birdy.view.bird.BirdShapes.overEyesWrapped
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
        fun build(
            beakMat: Material,
            beakLowMat: Material,
            patDark: Material,
            patLight: Material,
            cheekMat: Material,
            maskMat: Material,
            roundBeak: Node,
        ): BirdParts {
            val dark = flatMat(0x2e2530)
            val eyeDark = flatMat(0x2e2530).apply { userData[OWN_GLOW] = true }
            val red = flatMat(0xff3864)
            val gold = StandardMaterial().apply {
                color.setHex(0xffc629); roughness = 0.3f; metalness = 0.6f; flatShading = true
            }

            // Patterns
            val pattern = LinkedHashMap<String, Node>()
            pattern["plain"] = Node()
            pattern["cheeks"] = group(
                *listOf(-1, 1).map { s ->
                    horizonDecal(0.105, cheekMat, Vec3(s * 0.64f, 0.04f, -0.74f), sx = 1.32, sy = 0.72, sz = 0.24)
                }.toTypedArray(),
            )
            pattern["spots"] = group(
                *listOf(
                    doubleArrayOf(0.32, 0.82, 0.38, 0.105), doubleArrayOf(-0.36, 0.76, 0.42, 0.12),
                    doubleArrayOf(0.0, 0.72, 0.62, 0.115), doubleArrayOf(0.56, 0.42, 0.58, 0.095),
                    doubleArrayOf(-0.58, 0.36, 0.58, 0.10), doubleArrayOf(0.12, 0.94, -0.02, 0.09),
                    doubleArrayOf(-0.46, 0.66, 0.48, 0.09), doubleArrayOf(0.50, 0.60, 0.46, 0.085),
                    doubleArrayOf(-0.68, 0.52, 0.25, 0.085), doubleArrayOf(0.66, 0.56, 0.22, 0.08),
                ).map { (x, y, z, r) ->
                    domedDecal(r, patLight, Vec3(x.toFloat(), y.toFloat(), z.toFloat()), sy = 0.22, sink = 0.004f)
                }.toTypedArray(),
            )
            pattern["stripes"] = group(
                *listOf(0.12, 0.32, 0.50).map { z ->
                    bodyRing(patDark, z, 0.034, PI * 0.86, radialSegments = 8, inset = -0.004, zScale = 0.72)
                        .apply { rotation.z = (PI * 0.07).toFloat() }
                }.toTypedArray(),
            )
            val band = bodyRing(maskMat, 0.0, 0.072, PI * 2, radialSegments = 8)
            band.rotation.x = (PI / 2 - 0.15).toFloat()
            band.scaled(0.49, 0.55, 0.52)
            band.position.set(0f, 0.34f, -0.085f)
            pattern["mask"] = group(
                band,
                // Sleek brow bridge patch across the upper beak.
                horizonDecal(0.105, maskMat, Vec3(0f, 0.31f, -0.88f), sx = 1.95, sy = 0.56, sz = 0.26, sink = 0.003f),
                // Open eye-framing domino rings hugging the base of each eye socket.
                overEyes(0.04f) {
                    Mesh(Primitives.torus(0.215, 0.048, 6, 16), maskMat)
                },
                // Swept outer domino corner tufts.
                overEyesUpright(0.06f, yawOffset = 0.72) { s ->
                    sphere(0.085, maskMat, 1.45, 0.62, 0.34).at(-s * 0.18, 0.01, -0.02, 0.0, 0.0, s * 0.12)
                },
                // Tidy ribbon knot & fluttering tails positioned cleanly above the tail feathers.
                sphere(0.058, maskMat, 1.15, 0.85, 0.95).at(0.0, 0.42, 0.49),
                sphere(0.062, maskMat, 0.68, 0.42, 1.65).at(0.075, 0.42, 0.56, 0.12, 0.45),
                sphere(0.062, maskMat, 0.68, 0.42, 1.65).at(-0.075, 0.42, 0.56, 0.12, -0.45),
            )
            val heart = decal(BirdShapes.heartGeometry(0.25), red, Vec3(0f, 0.84f, 0.52f), lift = 0.016f)
            heart.geometry.rotateX(-PI / 2)
            pattern["heart"] = group(heart)

            // Hats (anchored on the top of the head)
            val hat = LinkedHashMap<String, Node>()
            hat["none"] = Node()
            fun head() = Node().at(0.0, 0.5, -0.12, 0.12)
            hat["crest"] = head().apply {
                add(
                    sphere(0.095, patDark, 1.0, 1.25, 1.25).at(0.0, 0.06, -0.01),
                    sphere(0.085, patDark, 0.72, 2.3, 1.15).at(0.0, 0.21, 0.06, -0.42, 0.0, 0.0),
                    Mesh(Primitives.cone(0.065, 0.22, 7), patDark).at(0.0, 0.32, 0.16, -0.78, 0.0, 0.0),
                )
                for (s in listOf(-1.0, 1.0)) {
                    add(
                        sphere(0.072, patDark, 0.68, 1.9, 1.05).at(s * 0.095, 0.17, 0.09, -0.52, 0.0, -s * 0.36),
                        Mesh(Primitives.cone(0.052, 0.17, 7), patDark).at(s * 0.14, 0.25, 0.18, -0.84, 0.0, -s * 0.44),
                    )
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
                for (i in 0 until 8) {
                    val a = (i + 0.5) / 8.0 * PI * 2
                    add(sphere(0.024, gold).at(cos(a) * 0.376, -0.08, sin(a) * 0.376))
                }
                for (s in listOf(-1.0, 1.0)) {
                    // Smooth 3-segment curved horn (70° -> 45° -> 19°) with blended elbow joints.
                    add(
                        Mesh(Primitives.cylinder(0.082, 0.094, 0.065, 10), gold).at(s * 0.33, 0.01, 0.0, 0.0, 0.0, -s * 1.32),
                        Mesh(Primitives.cylinder(0.068, 0.082, 0.13, 10), ivory).at(s * 0.416, 0.038, 0.0, 0.0, 0.0, -s * 1.22),
                        sphere(0.067, ivory).at(s * 0.474, 0.060, 0.0),
                        Mesh(Primitives.cylinder(0.048, 0.068, 0.14, 10), ivory).at(s * 0.519, 0.108, 0.0, 0.0, 0.0, -s * 0.78),
                        sphere(0.047, ivory).at(s * 0.566, 0.155, 0.0),
                        Mesh(Primitives.cone(0.048, 0.18, 10), ivory).at(s * 0.593, 0.238, 0.0, 0.0, 0.0, -s * 0.34),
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
                color.setHex(0xffe67a); emissive.setHex(0xffc629); emissiveIntensity = 0.75f
                roughness = 0.28f; metalness = 0.35f; flatShading = true
                userData[OWN_GLOW] = true
            }
            val ring = Mesh(Primitives.torus(0.27, 0.042, 10, 28), haloMat).at(0.0, 0.34, 0.0, PI / 2)
            hat["halo"] = head().apply { add(ring) }

            // Eyes
            val eyes = LinkedHashMap<String, Node>()
            eyes["normal"] = Node()
            eyes["lashes"] = overEyesUpright(0.12f, yawOffset = 0.65) { s ->
                group(
                    // Thin eyeliner arc anchoring the fanned lashes to the upper eyelid curve.
                    Mesh(Primitives.torus(0.156, 0.015, 5, 10, PI * 0.66), eyeDark)
                        .at(0.0, 0.0, 0.032, 0.0, 0.0, PI * 0.17),
                    // Three gracefully fanned tapered lashes following the upper eyelid.
                    Mesh(Primitives.cone(0.018, 0.095, 5), eyeDark)
                        .at(s * 0.032, 0.197, 0.049, 0.28, 0.0, s * 0.16),
                    Mesh(Primitives.cone(0.020, 0.12, 5), eyeDark)
                        .at(-s * 0.071, 0.200, 0.051, 0.26, 0.0, s * 0.44),
                    Mesh(Primitives.cone(0.022, 0.14, 5), eyeDark)
                        .at(-s * 0.164, 0.162, 0.046, 0.22, 0.0, s * 0.78),
                )
            }
            eyes["brows"] = overEyesUpright(0.145f, yawOffset = 0.65) { side ->
                group(Mesh(Primitives.box(0.28, 0.062, 0.062), eyeDark).at(0.0, 0.175, 0.025, 0.0, 0.0, side * -0.26))
            }
            fun discLens(material: Material) = Mesh(disc(0.205).rotateX(PI / 2), material)
            // Arched 3-segment bridge raised over the brow so it clears BeakShapes.toucan() (y = 0.31 at z = -0.69).
            fun addBridge(parent: Node, material: Material) {
                parent.add(Mesh(Primitives.box(0.26, 0.034, 0.036), material).at(0.0, 0.362, -0.688))
                for (side in listOf(-1.0, 1.0)) {
                    parent.add(
                        Mesh(Primitives.box(0.179, 0.030, 0.034), material)
                            .at(side * 0.208, 0.346, -0.699, 0.0, side * 0.125, -side * 0.181),
                    )
                }
            }
            // Two-segment temples hugging the head and tucking cleanly behind the eyes (no mouse ears).
            fun addTemples(parent: Node, material: Material) {
                for (side in listOf(-1.0, 1.0)) {
                    parent.add(
                        Mesh(Primitives.box(0.032, 0.034, 0.335), material)
                            .at(side * 0.608, 0.282, -0.398, 0.0, -side * 0.350, 0.0),
                        Mesh(Primitives.box(0.030, 0.032, 0.234), material)
                            .at(side * 0.512, 0.272, -0.130, 0.107, -side * 0.328, 0.0),
                    )
                }
            }
            val glintMat = flatMat(0xffffff)
            val shadesMat = StandardMaterial().apply {
                color.setHex(0x161822); roughness = 0.12f; metalness = 0.45f; flatShading = true
                userData[OWN_GLOW] = true
            }
            eyes["shades"] = overEyesWrapped {
                group(
                    Mesh(Primitives.torus(0.21, 0.026, 6, 16), eyeDark),
                    discLens(shadesMat),
                    Mesh(Primitives.box(0.035, 0.15, 0.012), glintMat).at(-0.06, 0.04, 0.018, 0.0, 0.0, -0.55),
                )
            }.apply {
                addBridge(this, eyeDark)
                addTemples(this, eyeDark)
            }
            val heartLensMat = StandardMaterial().apply {
                color.setHex(0xff2e63); roughness = 0.18f; metalness = 0.2f; flatShading = true
            }
            val heartFrameMat = flatMat(0xffe0ec)
            eyes["hearts"] = overEyesWrapped {
                group(
                    Mesh(BirdShapes.heartGeometry(0.235), heartFrameMat).scaled(1.0, 1.0, 0.8).at(0.0, 0.0, -0.008),
                    Mesh(BirdShapes.heartGeometry(0.195), heartLensMat).at(0.0, 0.0, 0.004),
                    sphere(0.025, glintMat).at(-0.065, 0.06, 0.022),
                )
            }.apply {
                addBridge(this, heartLensMat)
                addTemples(this, heartLensMat)
            }
            val leather = flatMat(0x6b3e1e)
            val goggleGlass = StandardMaterial().apply {
                color.setHex(0x9ce6ff); roughness = 0.12f; metalness = 0.35f; flatShading = true
            }
            val strap = bodyRing(leather, 0.0, 0.072, arc = PI * 1.24, radialSegments = 8, inset = 0.0, zScale = 1.0)
            strap.rotation.set((PI / 2).toFloat(), 0f, (-PI * 0.12).toFloat())
            strap.scaled(0.555, 0.645, 0.6)
            strap.position.set(0f, 0.315f, 0f)
            eyes["goggles"] = overEyesWrapped {
                group(
                    Mesh(Primitives.torus(0.215, 0.05, 6, 16), leather),
                    Mesh(Primitives.torus(0.188, 0.02, 5, 16), gold).at(0.0, 0.0, 0.02),
                    Mesh(disc(0.185).rotateX(PI / 2), goggleGlass),
                    Mesh(Primitives.box(0.03, 0.12, 0.01), glintMat).at(-0.055, 0.045, 0.022, 0.0, 0.0, -0.5),
                )
            }.apply {
                addBridge(this, leather)
                add(strap)
                for (side in listOf(-1.0, 1.0)) {
                    add(
                        Mesh(Primitives.box(0.034, 0.046, 0.356), leather)
                            .at(side * 0.608, 0.296, -0.388, -0.090, -side * 0.331, 0.0),
                    )
                }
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
