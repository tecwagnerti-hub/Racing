package com.example.combatroad.gl

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.combatroad.game.Catalog
import com.example.combatroad.model.*
import kotlin.math.*

data class CarVisualTemplate(
    val bodyMesh: Mesh,
    val trimMesh: Mesh,
    val chromeMesh: Mesh?,
    val tailEmissiveMesh: Mesh,
    val headEmissiveMesh: Mesh,
    val amberEmissiveMesh: Mesh?,
    val wheelStyle: WheelStyle,
    val wheelRadius: Float,
    val wheelWidth: Float,
    val wheelTrackX: Float,
    val frontAxleZ: Float,
    val rearAxleZ: Float,
    val decalLayers: List<Pair<Int, Mesh>>, // 1 = herbie hood, 2 = racing stripe, 3 = uno grille, 4 = herbie door, 5 = mercosul plate
    val tintedGlassMesh: Mesh? = null,
    val glassMesh: Mesh? = null,
    val clearLensMesh: Mesh? = null,
    val hasBumblebeeRig: Boolean = false,
    val hasParedaoRig: Boolean = false,
    val hasPoliceLightbar: Boolean = false,
    val roofY: Float = 1.38f,
    val hoodY: Float = 0.86f,
    val rearWheelWidth: Float = wheelWidth,
    val isRatRod: Boolean = false,
    val bodyStyle: CarBodyStyle = CarBodyStyle.POPULAR,
    val disableCullFace: Boolean = false
) {
    fun dispose() {
        bodyMesh.dispose()
        trimMesh.dispose()
        chromeMesh?.dispose()
        tailEmissiveMesh.dispose()
        headEmissiveMesh.dispose()
        amberEmissiveMesh?.dispose()
        tintedGlassMesh?.dispose()
        glassMesh?.dispose()
        clearLensMesh?.dispose()
        decalLayers.forEach { it.second.dispose() }
    }
}

class CarBuilder(private val textures: TextureManager) {

    private val templateCache = HashMap<String, CarVisualTemplate>()
    private val wheelMeshes = HashMap<WheelStyle, Pair<Mesh, Mesh>>() // first = matte tire rubber, second = metallic rim

    // Reusable scratch matrices to eliminate per-car / per-submesh GC allocations
    private val scratchModelMat = FloatArray(16)
    private val scratchChassisMat = FloatArray(16)
    private val scratchShadowMat = FloatArray(16)
    private val scratchGlowMat = FloatArray(16)
    private val scratchMvp = FloatArray(16)
    private val scratchNorm3 = FloatArray(9)

    private val lazyMeshes = mutableListOf<Mesh>()
    private fun lazyMesh(builder: () -> Mesh): Lazy<Mesh> = lazy(LazyThreadSafetyMode.NONE) {
        builder().also { lazyMeshes.add(it) }
    }

    val shadowQuadMesh: Mesh = MeshBuilder.createPlaneXZ(2.9f, 5.4f).toMesh()
    val headlightPoolMesh: Mesh by lazyMesh { MeshBuilder.createPlaneXZ(7.4f, 22.0f).toMesh() }
    val tailGlowPoolMesh: Mesh by lazyMesh { MeshBuilder.createPlaneXZ(3.4f, 3.0f).toMesh() }
    private fun buildBrakeCaliperMesh(calColor: Int): Mesh {
        val calSilver = 0xFFE2E8F0.toInt()
        val calBracket = 0xFF1E293B.toInt()
        return MeshBuilder.merge(
            listOf(
                // Inner steel mounting bracket
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(MeshBuilder.createBox(0.098f, 0.064f, 0.052f), ty = 0.072f, tz = -0.098f, rx = -0.62f),
                    calBracket
                ),
                // Curved 6-piston caliper body segments hugging rotor arc
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.108f, 0.056f, 0.064f, 0.90f, 0.85f), ty = 0.128f, tz = -0.082f, rx = -0.52f),
                    calColor
                ),
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(MeshBuilder.createBox(0.112f, 0.060f, 0.074f), ty = 0.096f, tz = -0.118f, rx = -0.82f),
                    calColor
                ),
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.108f, 0.054f, 0.062f, 0.90f, 0.85f), ty = 0.054f, tz = -0.144f, rx = -1.12f),
                    calColor
                ),
                // Silver cooling bridge ribs & bleed valve
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(MeshBuilder.createBox(0.116f, 0.014f, 0.024f), ty = 0.106f, tz = -0.114f, rx = -0.82f),
                    calSilver
                ),
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(MeshBuilder.createBox(0.116f, 0.014f, 0.024f), ty = 0.082f, tz = -0.130f, rx = -0.82f),
                    calSilver
                ),
                MeshBuilder.colorize(
                    MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.010f, 0.012f, 0.022f, 8), ty = 0.145f, tz = -0.076f, rx = -0.45f),
                    calSilver
                )
            ),
            forceColors = true
        ).toMesh()
    }
    val brakeCaliperMesh: Mesh by lazyMesh { buildBrakeCaliperMesh(0xFFDC2626.toInt()) }
    val brakeCaliperYellowMesh: Mesh by lazyMesh { buildBrakeCaliperMesh(0xFFFACC15.toInt()) }
    val brakeCaliperAmberMesh: Mesh by lazyMesh { buildBrakeCaliperMesh(0xFFF97316.toInt()) }
    val shieldSphereMesh: Mesh by lazyMesh { MeshBuilder.createSphere(1.0f, 18, 12).toMesh() }
    val shieldRingMesh: Mesh by lazyMesh {
        MeshBuilder.transformMesh(
            MeshBuilder.createTorus(1.0f, 0.036f, 8, 28),
            rx = PI.toFloat() * 0.5f
        ).toMesh()
    }
    val flameOuterMesh: Mesh by lazyMesh {
        MeshBuilder.transformMesh(MeshBuilder.createCone(0.20f, 1.15f, 10), rx = -PI.toFloat() * 0.5f).toMesh()
    }
    val flameCoreMesh: Mesh by lazyMesh {
        MeshBuilder.transformMesh(MeshBuilder.createCone(0.11f, 0.72f, 8), rx = -PI.toFloat() * 0.5f).toMesh()
    }

    // Bumblebee articulated robot parts (lazy, inspired by classic VW Beetle Bumblebee movie/toy silhouette)
    val botTorsoCoreMesh: Mesh by lazyMesh {
        val beeYellow = 0xFFFACC15.toInt()
        val mechDark = 0xFF1A1F28.toInt()
        val mechSteel = 0xFF475569.toInt()
        val chrome = 0xFFE2E8F0.toInt()
        val parts = mutableListOf<MeshData>()
        // Mechanical spine & vented chest collar
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.58f, 0.44f, 0.52f), ty = 0.10f, tz = -0.02f), mechDark))
        // Abdomen mechanical piston ribs & pelvis armor
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.54f, 0.34f, 0.44f, 0.90f, 0.90f), ty = -0.28f), mechSteel))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.66f, 0.24f, 0.48f, 1.05f, 0.95f), ty = -0.50f), mechDark))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.24f, 0.22f, 0.26f), ty = -0.54f, tz = 0.16f), beeYellow))
        for (side in floatArrayOf(-1f, 1f)) {
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.18f, 0.18f, 0.38f), tx = side * 0.28f, ty = -0.46f, rz = side * 0.22f), beeYellow))
        }
        // Center Beetle hood sternum plate + twin matte-black racing stripes + radiator vents
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.42f, 0.56f, 0.22f, 1.24f, 0.78f), ty = 0.08f, tz = 0.22f, rx = -0.14f), beeYellow))
        for (side in floatArrayOf(-1f, 1f)) {
            // Twin racing stripes on chest matching Bumblebee Fusca car mode
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.088f, 0.53f, 0.032f), tx = side * 0.072f, ty = 0.08f, tz = 0.318f, rx = -0.14f), mechDark))
        }
        for (vx in -3..3) {
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.018f, 0.065f, 0.03f), tx = vx * 0.042f, ty = 0.28f, tz = 0.328f), mechDark))
        }
        // Neck hydraulic collar & back spine pack frame with twin racing stripes
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.15f, 0.18f, 0.18f, 12), ty = 0.42f, tz = 0.02f), mechDark))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.70f, 0.62f, 0.32f, 0.88f, 0.85f), ty = 0.08f, tz = -0.26f), beeYellow))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.48f, 0.42f, 0.18f), ty = 0.06f, tz = -0.38f), mechSteel))
        for (side in floatArrayOf(-1f, 1f)) {
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.085f, 0.56f, 0.036f), tx = side * 0.075f, ty = 0.09f, tz = -0.455f), mechDark))
            // Twin tucked upper back exhaust/rollbar pipes
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.042f, 0.042f, 0.28f, 8), tx = side * 0.22f, ty = 0.44f, tz = -0.18f, rx = -0.35f), chrome))
        }
        MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    val botChestHalfMesh: Mesh by lazyMesh {
        // Sculpted Beetle front fender pectoral half (angled yellow fender + chrome bezel + chrome VW bumper rail)
        val beeYellow = 0xFFFACC15.toInt()
        val mechDark = 0xFF1A1F28.toInt()
        val chrome = 0xFFE2E8F0.toInt()
        val parts = mutableListOf<MeshData>()
        parts.add(MeshBuilder.colorize(MeshBuilder.createTaperedBox(0.36f, 0.50f, 0.34f, 0.92f, 0.82f), beeYellow))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.32f, 0.16f, 0.28f), ty = 0.25f, tz = -0.04f, rx = 0.28f), beeYellow))
        // Inner dark housing + chrome headlight bezel ring
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.125f, 0.125f, 0.08f, 16), ty = 0.07f, tz = 0.16f, rx = PI.toFloat() * 0.5f), mechDark))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(0.122f, 0.018f, 8, 18), ty = 0.07f, tz = 0.19f), chrome))
        // Iconic split VW tubular chrome bumper rib wrapping under each chest fender
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.022f, 0.022f, 0.34f, 10), ty = -0.12f, tz = 0.20f, rz = PI.toFloat() * 0.5f), chrome))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.018f, 0.018f, 0.32f, 8), ty = -0.19f, tz = 0.18f, rz = PI.toFloat() * 0.5f), chrome))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCapsule(0.028f, 0.12f), ty = -0.15f, tz = 0.21f), chrome))
        MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    val botChestHeadlightLensMesh: Mesh by lazyMesh {
        MeshBuilder.colorize(
            MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.105f, 0.105f, 0.04f, 16), ty = 0.07f, tz = 0.195f, rx = PI.toFloat() * 0.5f),
            0xFFFFF8DC.toInt()
        ).toMesh()
    }

    val botAutobotCrestQuad: Mesh by lazyMesh {
        MeshBuilder.createPlaneXY(0.18f, 0.18f).toMesh()
    }

    val botHeadMesh: Mesh by lazyMesh {
        val beeYellow = 0xFFFACC15.toInt()
        val mechDark = 0xFF1A1F28.toInt()
        val silver = 0xFFCBD5E1.toInt()
        val parts = mutableListOf<MeshData>()
        // Helmeted head dome + brow ridge
        parts.add(MeshBuilder.colorize(MeshBuilder.createTaperedBox(0.36f, 0.36f, 0.36f, 0.86f, 0.86f), beeYellow))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.38f, 0.08f, 0.20f), ty = 0.15f, tz = 0.08f), beeYellow))
        // Twin swept Bumblebee horn fins
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.075f, 0.18f, 0.13f, 0.55f, 0.7f), tx = -0.16f, ty = 0.19f, rz = 0.42f, rx = -0.18f), beeYellow))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.075f, 0.18f, 0.13f, 0.55f, 0.7f), tx = 0.16f, ty = 0.19f, rz = -0.42f, rx = -0.18f), beeYellow))
        // Side round ear pods
        for (side in floatArrayOf(-1f, 1f)) {
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.085f, 0.085f, 0.06f, 12), tx = side * 0.19f, ty = -0.02f, rz = PI.toFloat() * 0.5f), beeYellow))
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.055f, 0.055f, 0.07f, 10), tx = side * 0.195f, ty = -0.02f, rz = PI.toFloat() * 0.5f), silver))
        }
        // Dark eye-socket face plate + silver vented respirator mouthplate
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.27f, 0.12f, 0.06f), ty = 0.03f, tz = 0.16f), mechDark))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.22f, 0.13f, 0.11f, 0.88f, 0.82f), ty = -0.10f, tz = 0.15f), silver))
        for (gx in -1..1) {
            parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.018f, 0.065f, 0.03f), tx = gx * 0.042f, ty = -0.10f, tz = 0.20f), mechDark))
        }
        MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    val botVisorMesh: Mesh by lazyMesh {
        // Twin glowing blue circular optics
        val cyanEye = 0xFF38BDF8.toInt()
        MeshBuilder.merge(
            listOf(
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.042f, 0.042f, 0.04f, 12), tx = -0.068f, ty = 0.035f, tz = 0.185f, rx = PI.toFloat() * 0.5f), cyanEye),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.042f, 0.042f, 0.04f, 12), tx = 0.068f, ty = 0.035f, tz = 0.185f, rx = PI.toFloat() * 0.5f), cyanEye)
            ),
            forceColors = true
        ).toMesh()
    }

    val botShoulderWheelMesh: Mesh by lazyMesh {
        // Compact shoulder tire & forged spoke hub
        val tire = MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(0.16f, 0.065f, 10, 18), ry = PI.toFloat() * 0.5f), 0xFF13161C.toInt())
        val hub = MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.11f, 0.11f, 0.10f, 14), rz = PI.toFloat() * 0.5f), 0xFFCBD5E1.toInt())
        MeshBuilder.merge(listOf(tire, hub), forceColors = true).toMesh()
    }

    val botArmCannonMesh: Mesh by lazyMesh {
        val beeYellow = 0xFFFACC15.toInt()
        val mechDark = 0xFF1A1F28.toInt()
        val silver = 0xFFCBD5E1.toInt()
        val parts = mutableListOf<MeshData>()
        // Yellow shoulder pauldron + dark elbow + forearm Stinger Blaster cannon
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.24f, 0.24f, 0.26f, 0.88f, 0.88f), ty = -0.06f), beeYellow))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.095f, 0.09f, 0.34f, 10), ty = -0.28f), mechDark))
        // Sculpted yellow & titanium cannon housing
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.22f, 0.44f, 0.24f, 0.86f, 0.86f), ty = -0.58f), beeYellow))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.105f, 0.115f, 0.22f, 12), ty = -0.82f), mechDark))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(0.088f, 0.016f, 6, 14), ty = -0.92f, rx = PI.toFloat() * 0.5f), silver))
        MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    val botArmBladeMesh: Mesh by lazyMesh {
        val beeYellow = 0xFFFACC15.toInt()
        val mechDark = 0xFF1A1F28.toInt()
        val silver = 0xFFE2E8F0.toInt()
        val parts = mutableListOf<MeshData>()
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.24f, 0.24f, 0.26f, 0.88f, 0.88f), ty = -0.06f), beeYellow))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.095f, 0.09f, 0.34f, 10), ty = -0.28f), mechDark))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.20f, 0.40f, 0.22f, 0.88f, 0.88f), ty = -0.56f), beeYellow))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.14f, 0.14f, 0.16f), ty = -0.80f), mechDark))
        // Sleek silver wrist-blade along outer forearm
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.03f, 0.46f, 0.11f, 0.4f, 0.5f), tx = -0.12f, ty = -0.64f, tz = 0.04f), silver))
        MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    val botThighMesh: Mesh by lazyMesh {
        val beeYellow = 0xFFFACC15.toInt()
        val mechDark = 0xFF1A1F28.toInt()
        val parts = mutableListOf<MeshData>()
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.11f, 0.10f, 0.44f, 10), ty = -0.22f), mechDark))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.24f, 0.38f, 0.26f, 0.86f, 0.88f), ty = -0.22f, tz = 0.03f), beeYellow))
        MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    val botShinBootMesh: Mesh by lazyMesh {
        val beeYellow = 0xFFFACC15.toInt()
        val mechDark = 0xFF1A1F28.toInt()
        val silver = 0xFFCBD5E1.toInt()
        val parts = mutableListOf<MeshData>()
        // Knee guard + sculpted Beetle rear fender shin armor
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.20f, 0.16f, 0.18f), ty = -0.02f, tz = 0.06f), mechDark))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.30f, 0.48f, 0.34f, 0.88f, 0.85f), ty = -0.26f, tz = 0.02f), beeYellow))
        // Tucked rear wheel tire on outer shin calf
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTorus(0.17f, 0.065f, 10, 18), tx = 0.16f, ty = -0.24f, tz = -0.04f, ry = PI.toFloat() * 0.5f), 0xFF13161C.toInt()))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.115f, 0.115f, 0.11f, 12), tx = 0.16f, ty = -0.24f, tz = -0.04f, rz = PI.toFloat() * 0.5f), silver))
        // Silver ankle cuff + armored yellow/gunmetal boot toe
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.31f, 0.14f, 0.32f), ty = -0.49f, tz = 0.04f), silver))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createTaperedBox(0.32f, 0.16f, 0.46f, 0.84f, 0.82f), ty = -0.58f, tz = 0.11f), beeYellow))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.33f, 0.07f, 0.49f), ty = -0.64f, tz = 0.10f), mechDark))
        // Heel Jet Thruster Nozzle (aimed backward -Z)
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.085f, 0.11f, 0.18f, 12), ty = -0.54f, tz = -0.18f, rx = PI.toFloat() * 0.5f), mechDark))
        MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    val botWingMesh: Mesh by lazyMesh {
        // Authentic Beetle car door back-wing: curved yellow door + framed glass window + chrome handle
        val beeYellow = 0xFFFACC15.toInt()
        val darkGlass = 0xFF1E293B.toInt()
        val chrome = 0xFFE2E8F0.toInt()
        val parts = mutableListOf<MeshData>()
        parts.add(MeshBuilder.colorize(MeshBuilder.createTaperedBox(0.76f, 0.36f, 0.07f, 0.90f, 1f), beeYellow))
        // Upper window frame top bar + front/rear pillars + glass pane
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.62f, 0.045f, 0.055f), tx = 0.04f, ty = 0.38f, rz = -0.12f), beeYellow))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.05f, 0.24f, 0.055f), tx = -0.28f, ty = 0.26f, rz = 0.22f), beeYellow))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.05f, 0.26f, 0.055f), tx = 0.34f, ty = 0.24f), beeYellow))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.54f, 0.21f, 0.028f), tx = 0.03f, ty = 0.26f), darkGlass))
        parts.add(MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.14f, 0.026f, 0.085f), tx = 0.16f, ty = 0.10f), chrome))
        MeshBuilder.merge(parts, forceColors = true).toMesh()
    }

    val botPodMesh: Mesh by lazyMesh {
        // Back jet thruster pod housing + cyan plasma ring
        val mechDark = 0xFF1A1F28.toInt()
        val cyan = 0xFF0EA5E9.toInt()
        MeshBuilder.merge(
            listOf(
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.13f, 0.17f, 0.42f, 12), rx = PI.toFloat() * 0.5f), mechDark),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.115f, 0.115f, 0.06f, 12), tz = -0.20f, rx = PI.toFloat() * 0.5f), cyan)
            ),
            forceColors = true
        ).toMesh()
    }

    val botHeelGlowMesh: Mesh by lazyMesh {
        MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.068f, 0.068f, 0.04f, 12), rx = PI.toFloat() * 0.5f), 0xFF38BDF8.toInt()).toMesh()
    }

    // Saveiro Paredao rig (lazy)
    val paredaoWallMesh: Mesh by lazyMesh { MeshBuilder.colorize(MeshBuilder.createBox(1.56f, 0.88f, 0.52f), 0xFF0F172A.toInt()).toMesh() }
    val paredaoSpeakerConeMesh: Mesh by lazyMesh {
        MeshBuilder.merge(
            listOf(
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createCylinder(0.25f, 0.20f, 0.12f, 14), rx = PI.toFloat() * 0.5f), 0xFF334155.toInt()),
                MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createSphere(0.105f, 10, 8), tz = 0.04f), 0xFF0EA5E9.toInt())
            ),
            forceColors = true
        ).toMesh()
    }
    val paredaoLedBarMesh: Mesh by lazyMesh { MeshBuilder.createBox(1.50f, 0.11f, 0.12f).toMesh() }

    // Police siren lightbar (lazy)
    val policeBarBaseMesh: Mesh by lazyMesh { MeshBuilder.colorize(MeshBuilder.createBox(1.02f, 0.11f, 0.24f), 0xFF1E293B.toInt()).toMesh() }
    val policeBarRedMesh: Mesh by lazyMesh { MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.42f, 0.14f, 0.26f), tx = -0.26f), 0xFFEF4444.toInt()).toMesh() }
    val policeBarBlueMesh: Mesh by lazyMesh { MeshBuilder.colorize(MeshBuilder.transformMesh(MeshBuilder.createBox(0.42f, 0.14f, 0.26f), tx = 0.26f), 0xFF3B82F6.toInt()).toMesh() }

    fun getTemplate(spec: CarSpec): CarVisualTemplate {
        val key = "${spec.id}_${spec.bodyStyle.name}_${spec.primaryHex}_${spec.secondaryHex}_${spec.accentHex}_${spec.paletteId ?: ""}"
        return templateCache.getOrPut(key) { buildCarTemplate(spec) }
    }

    fun clearTemplateCache() {
        templateCache.values.forEach { it.dispose() }
        templateCache.clear()
    }

    private fun buildCarTemplate(spec: CarSpec): CarVisualTemplate {
        val bodyParts = mutableListOf<MeshData>()
        val trimParts = mutableListOf<MeshData>()
        val chromeParts = mutableListOf<MeshData>()
        val headParts = mutableListOf<MeshData>()
        val tailParts = mutableListOf<MeshData>()
        val amberParts = mutableListOf<MeshData>()
        val extraDecalData = mutableListOf<Pair<Int, MeshData>>()
        val tintedGlassParts = mutableListOf<MeshData>()
        val glassParts = mutableListOf<MeshData>()
        val clearLensParts = mutableListOf<MeshData>()

        val bp = CarBodyParts.assembleCarGeometry(
            spec, bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            extraDecalData, tintedGlassParts, glassParts, clearLensParts
        )

        val beetleSkin = Catalog.getBeetleSkin(spec)
        val isBeetle = spec.bodyStyle == CarBodyStyle.BEETLE
        val isPoliceCar = spec.bodyStyle == CarBodyStyle.RANGER_POLICE || (isBeetle && beetleSkin == BeetleSkin.POLICE)
        val isBumblebee = isBeetle && beetleSkin == BeetleSkin.BUMBLEBEE
        val isParedao = spec.bodyStyle == CarBodyStyle.SAVEIRO_PAREDAO

        // Classic racing stripes are now built conformally inside CarBodyParts / per-car builders
        // (eliminating flat floating PlaneXZ slabs hovering over curved hoods & roofs).
        val decalLayers = extraDecalData.map { (texType, mData) -> texType to mData.toMesh() }.toMutableList()

        return CarVisualTemplate(
            bodyMesh = MeshBuilder.merge(bodyParts, forceColors = true).toMesh(),
            trimMesh = MeshBuilder.merge(trimParts, forceColors = true).toMesh(),
            chromeMesh = if (chromeParts.isNotEmpty()) MeshBuilder.merge(chromeParts, forceColors = true).toMesh() else null,
            tailEmissiveMesh = MeshBuilder.merge(tailParts, forceColors = true).toMesh(),
            headEmissiveMesh = MeshBuilder.merge(headParts, forceColors = true).toMesh(),
            amberEmissiveMesh = if (amberParts.isNotEmpty()) MeshBuilder.merge(amberParts, forceColors = true).toMesh() else null,
            wheelStyle = bp.wheelStyle,
            wheelRadius = bp.wheelRadius,
            wheelWidth = bp.wheelWidth,
            wheelTrackX = bp.wheelTrackX,
            frontAxleZ = bp.frontAxleZ,
            rearAxleZ = bp.rearAxleZ,
            decalLayers = decalLayers,
            tintedGlassMesh = if (tintedGlassParts.isNotEmpty()) MeshBuilder.merge(tintedGlassParts, forceColors = true).toMesh() else null,
            glassMesh = if (glassParts.isNotEmpty()) MeshBuilder.merge(glassParts, forceColors = true).toMesh() else null,
            clearLensMesh = if (clearLensParts.isNotEmpty()) MeshBuilder.merge(clearLensParts, forceColors = true).toMesh() else null,
            hasBumblebeeRig = isBumblebee,
            hasParedaoRig = isParedao,
            hasPoliceLightbar = isPoliceCar,
            roofY = bp.roofY,
            hoodY = bp.hoodY,
            rearWheelWidth = bp.rearWheelWidth,
            isRatRod = isBeetle && beetleSkin == BeetleSkin.RAT_ROD,
            bodyStyle = bp.style,
            disableCullFace = bp.disableCullFace
        )
    }

    fun drawCar(
        lit: ShaderProgram,
        unlit: ShaderProgram,
        racer: RacerState,
        viewProj: FloatArray,
        isBraking: Boolean,
        wheelSpin: Float,
        steerAngle: Float,
        raceTime: Float,
        bumblebeeRatio: Float = racer.bumblebeeBotRatio,
        isInTunnelOrNight: Boolean = false,
        isBumblebeeDashing: Boolean = false,
        headlightFlash: Float = 0f,
        drawGroundGlowPools: Boolean = true,
        sunDirX: Float = 0.32f,
        sunDirZ: Float = -0.42f,
        sunShadowShift: Float = 1f
    ) {
        val tmpl = getTemplate(racer.carSpec)
        val modelMat = scratchModelMat
        var basisRx = 1f; var basisRy = 0f; var basisRz = 0f
        var basisUx = 0f; var basisUy = 1f; var basisUz = 0f
        var basisFx = 0f; var basisFy = 0f; var basisFz = 1f
        val rxPos = racer.displayX
        val ryPos = racer.displayY
        val rzPos = racer.displayZ
        val rHeading = racer.displayHeading
        val rAirH = racer.displayAirHeight
        val rHopY = racer.displayHopY
        val rSuspDip = racer.displaySuspDip
        val rPitch = racer.displayBumpPitchX
        val rRoll = racer.displayBumpTiltZ
        if (racer.useBasis3D) {
            val dFx = racer.displayFwdX; val dFy = racer.displayFwdY; val dFz = racer.displayFwdZ
            val dUx = racer.displayUpX; val dUy = racer.displayUpY; val dUz = racer.displayUpZ
            val fLen = sqrt(dFx * dFx + dFy * dFy + dFz * dFz).coerceAtLeast(0.001f)
            basisFx = dFx / fLen; basisFy = dFy / fLen; basisFz = dFz / fLen
            var rx = dUy * basisFz - dUz * basisFy
            var ry = dUz * basisFx - dUx * basisFz
            var rz = dUx * basisFy - dUy * basisFx
            val rLen = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(0.001f)
            basisRx = rx / rLen; basisRy = ry / rLen; basisRz = rz / rLen
            var ux = basisFy * basisRz - basisFz * basisRy
            var uy = basisFz * basisRx - basisFx * basisRz
            var uz = basisFx * basisRy - basisFy * basisRx
            val uLen = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(0.001f)
            basisUx = ux / uLen; basisUy = uy / uLen; basisUz = uz / uLen
            val lift = rAirH + rHopY + rSuspDip
            modelMat[0] = basisRx; modelMat[1] = basisRy; modelMat[2] = basisRz; modelMat[3] = 0f
            modelMat[4] = basisUx; modelMat[5] = basisUy; modelMat[6] = basisUz; modelMat[7] = 0f
            modelMat[8] = basisFx; modelMat[9] = basisFy; modelMat[10] = basisFz; modelMat[11] = 0f
            modelMat[12] = rxPos + basisUx * lift
            modelMat[13] = ryPos + basisUy * lift
            modelMat[14] = rzPos + basisUz * lift
            modelMat[15] = 1f
        } else {
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, rxPos, ryPos + rAirH + rHopY + rSuspDip, rzPos)
            Matrix.rotateM(modelMat, 0, rHeading * 57.29578f, 0f, 1f, 0f)
            if (racer.slopeGrade != 0f) {
                Matrix.rotateM(modelMat, 0, (-asin(racer.slopeGrade.coerceIn(-0.45f, 0.45f))) * 57.29578f, 1f, 0f, 0f)
            }
        }
        val rollDeg = (rRoll + racer.rolloverAngleZ) * 57.29578f
        val pitchDeg = (rPitch + racer.rolloverAngleX) * 57.29578f
        if (rollDeg != 0f) Matrix.rotateM(modelMat, 0, rollDeg, 0f, 0f, 1f)
        if (pitchDeg != 0f) Matrix.rotateM(modelMat, 0, pitchDeg, 1f, 0f, 0f)

        // Sculpted contact shadow aligned to road slope, per-car footprint, and sun direction
        if (rAirH < 4.5f) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glDepthMask(false)
            unlit.use()
            val shMat = scratchShadowMat
            val carWidth = (tmpl.wheelTrackX * 2f + tmpl.wheelWidth * 1.45f).coerceIn(1.9f, 3.0f)
            val carLength = ((tmpl.frontAxleZ - tmpl.rearAxleZ) + tmpl.wheelRadius * 3.8f + 1.15f).coerceIn(3.8f, 6.2f)
            val airExpand = 1f + rAirH * 0.08f
            val shScaleX = (carWidth * 1.18f / 2.9f) * airExpand
            val shScaleZ = (carLength * 1.09f / 5.4f) * airExpand
            val shCenterZ = (tmpl.frontAxleZ + tmpl.rearAxleZ) * 0.5f
            // Keep tight underbody AO + tire contact shadow CENTERED directly beneath the car when grounded;
            // only drift slightly along sun vector while airborne on jumps!
            val sunShift = (rAirH * 0.14f) * sunShadowShift.coerceIn(0f, 1.25f)
            val shWorldX = rxPos - sunDirX * sunShift
            val shWorldZ = rzPos - sunDirZ * sunShift
            // Road mesh sits at s.y + 0.02f; place contact AO flush at +0.028f with polygon offset for zero gap & zero z-fighting
            val groundClearance = 0.028f
            if (racer.useBasis3D) {
                val shiftRight = -(sunDirX * basisRx + sunDirZ * basisRz) * sunShift
                val shiftFwd = -(sunDirX * basisFx + sunDirZ * basisFz) * sunShift
                shMat[0] = basisRx; shMat[1] = basisRy; shMat[2] = basisRz; shMat[3] = 0f
                shMat[4] = basisUx; shMat[5] = basisUy; shMat[6] = basisUz; shMat[7] = 0f
                shMat[8] = basisFx; shMat[9] = basisFy; shMat[10] = basisFz; shMat[11] = 0f
                shMat[12] = rxPos + basisUx * groundClearance + basisRx * shiftRight + basisFx * shiftFwd
                shMat[13] = ryPos + basisUy * groundClearance + basisRy * shiftRight + basisFy * shiftFwd
                shMat[14] = rzPos + basisUz * groundClearance + basisRz * shiftRight + basisFz * shiftFwd
                shMat[15] = 1f
                if (shCenterZ != 0f) Matrix.translateM(shMat, 0, 0f, 0f, shCenterZ)
                Matrix.scaleM(shMat, 0, shScaleX, 1f, shScaleZ)
            } else {
                Matrix.setIdentityM(shMat, 0)
                Matrix.translateM(shMat, 0, shWorldX, ryPos + groundClearance, shWorldZ)
                Matrix.rotateM(shMat, 0, rHeading * 57.29578f, 0f, 1f, 0f)
                if (racer.slopeGrade != 0f) {
                    Matrix.rotateM(shMat, 0, (-asin(racer.slopeGrade.coerceIn(-0.45f, 0.45f))) * 57.29578f, 1f, 0f, 0f)
                }
                if (shCenterZ != 0f) Matrix.translateM(shMat, 0, 0f, 0f, shCenterZ)
                Matrix.scaleM(shMat, 0, shScaleX, 1f, shScaleZ)
            }
            Matrix.multiplyMM(scratchMvp, 0, viewProj, 0, shMat, 0)
            unlit.setMat4("uMvpMatrix", scratchMvp)
            unlit.setVec2("uUvScale", 1f, 1f)
            unlit.setInt("uUseTexture", 1)
            unlit.setInt("uUseVertexColor", 0)
            val shAlpha = (0.94f * (1f - racer.airHeight * 0.18f)).coerceIn(0.12f, 0.95f)
            unlit.setVec4("uColor", 1f, 1f, 1f, shAlpha)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.shadowTexId)
            unlit.setInt("uTexture", 0)
            GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL)
            GLES30.glPolygonOffset(-3f, -3f)
            shadowQuadMesh.draw()
            GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)

            if (drawGroundGlowPools && isInTunnelOrNight && racer.wreckTimer <= 0f) {
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                // Headlight beams are rendered per-pixel in the world shader (no fake geometric ground cones).
                val tlMat = scratchGlowMat
                if (racer.useBasis3D) {
                    tlMat[0] = basisRx; tlMat[1] = basisRy; tlMat[2] = basisRz; tlMat[3] = 0f
                    tlMat[4] = basisUx; tlMat[5] = basisUy; tlMat[6] = basisUz; tlMat[7] = 0f
                    tlMat[8] = basisFx; tlMat[9] = basisFy; tlMat[10] = basisFz; tlMat[11] = 0f
                    tlMat[12] = rxPos + basisUx * 0.060f - basisFx * 2.8f
                    tlMat[13] = ryPos + basisUy * 0.060f - basisFy * 2.8f
                    tlMat[14] = rzPos + basisUz * 0.060f - basisFz * 2.8f
                    tlMat[15] = 1f
                } else {
                    Matrix.setIdentityM(tlMat, 0)
                    Matrix.translateM(tlMat, 0, rxPos, ryPos + 0.060f, rzPos)
                    Matrix.rotateM(tlMat, 0, rHeading * 57.29578f, 0f, 1f, 0f)
                    Matrix.translateM(tlMat, 0, 0f, 0f, -2.8f)
                }
                Matrix.multiplyMM(scratchMvp, 0, viewProj, 0, tlMat, 0)
                unlit.setMat4("uMvpMatrix", scratchMvp)
                unlit.setVec4("uColor", 1f, 0.14f, 0.12f, if (isBraking) 0.56f else 0.28f)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.glowDiscTexId)
                tailGlowPoolMesh.draw()

                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            }
            GLES30.glDepthMask(true)
        }

        lit.use()
        val hitFlash = (racer.hitFlashTimer / 0.14f).coerceIn(0f, 1f)
        // Smooth choreographed collapse: car stays solid briefly while panels split, then tucks smoothly into robot core
        val collapseT = ((bumblebeeRatio - 0.15f) / 0.65f).coerceIn(0f, 1f)
        val carScale = 1f - collapseT * collapseT * 0.94f

        if (carScale > 0.08f) {
            val chassisMat = scratchChassisMat
            System.arraycopy(modelMat, 0, chassisMat, 0, 16)
            if (bumblebeeRatio > 0.01f && tmpl.hasBumblebeeRig) {
                // Slight mechanical lift & rumble as Beetle splits open into Bumblebee
                Matrix.translateM(chassisMat, 0, 0f, bumblebeeRatio * 0.36f, 0f)
            }
            Matrix.scaleM(chassisMat, 0, carScale, carScale, carScale)

            // Rich clearcoat automotive paint (or matte textured rusted steel for Rat Rod!), rubber trim, glass & chrome
            if (tmpl.disableCullFace) {
                GLES30.glDisable(GLES30.GL_CULL_FACE)
            }
            if (tmpl.isRatRod) {
                GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.rustPatinaTexId)
                drawLitMesh(
                    lit, tmpl.bodyMesh, chassisMat, viewProj,
                    useTexture = true, useVertexColor = true,
                    roughness = 0.94f, metalness = 0.06f, hitFlash = hitFlash,
                    uvScaleX = 2.8f, uvScaleY = 2.4f
                )
                drawLitMesh(
                    lit, tmpl.trimMesh, chassisMat, viewProj,
                    useTexture = true, useVertexColor = true,
                    roughness = 0.92f, metalness = 0.08f, hitFlash = hitFlash,
                    uvScaleX = 2.4f, uvScaleY = 2.4f
                )
            } else {
                drawLitMesh(lit, tmpl.bodyMesh, chassisMat, viewProj, roughness = 0.12f, metalness = 0.44f, hitFlash = hitFlash, carPaintBoost = 1.0f)
                drawLitMesh(lit, tmpl.trimMesh, chassisMat, viewProj, roughness = 0.78f, metalness = 0.08f, hitFlash = hitFlash)
            }
            tmpl.glassMesh?.let { gm ->
                drawLitMesh(lit, gm, chassisMat, viewProj, roughness = 0.03f, metalness = 0.18f, hitFlash = hitFlash, carPaintBoost = 1.25f)
            }
            tmpl.chromeMesh?.let { cm ->
                if (tmpl.isRatRod) {
                    drawLitMesh(lit, cm, chassisMat, viewProj, roughness = 0.32f, metalness = 0.74f, hitFlash = hitFlash, carPaintBoost = 0.42f)
                } else {
                    drawLitMesh(lit, cm, chassisMat, viewProj, roughness = 0.05f, metalness = 0.96f, hitFlash = hitFlash, carPaintBoost = 1.12f)
                }
            }
            val headGlow = max(if (isInTunnelOrNight) 1.38f else 0.62f, headlightFlash * 2.1f)
            drawLitMesh(
                lit, tmpl.headEmissiveMesh, chassisMat, viewProj,
                emissiveX = headGlow, emissiveY = headGlow * 0.95f, emissiveZ = headGlow * 0.85f,
                roughness = 0.08f, metalness = 0.22f, hitFlash = hitFlash
            )
            val tailBoost = if (isBraking) 2.40f else if (isInTunnelOrNight) 1.40f else 1.08f
            drawLitMesh(
                lit, tmpl.tailEmissiveMesh, chassisMat, viewProj,
                emissiveX = tailBoost, emissiveY = 0.10f, emissiveZ = 0.06f,
                roughness = 0.10f, metalness = 0.16f, hitFlash = hitFlash
            )
            tmpl.amberEmissiveMesh?.let { am ->
                drawLitMesh(
                    lit, am, chassisMat, viewProj,
                    emissiveX = 0.30f, emissiveY = 0.16f, emissiveZ = 0.02f,
                    roughness = 0.14f, metalness = 0.12f, hitFlash = hitFlash
                )
            }
            if (tmpl.disableCullFace) {
                GLES30.glEnable(GLES30.GL_CULL_FACE)
            }

            // Optional roof/hood/door/plate decals
            if (tmpl.decalLayers.isNotEmpty()) {
                GLES30.glEnable(GLES30.GL_BLEND)
                GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                for ((texType, dMesh) in tmpl.decalLayers) {
                    val texId = when (texType) {
                        1 -> textures.herbieDecalTexId
                        2 -> textures.racingStripeTexId
                        3 -> textures.unoGrilleTexId
                        4 -> textures.herbieDoorTexId
                        5 -> textures.fuscaPlateTexId
                        6 -> textures.mysteryMachineSideTexId
                        7 -> textures.raceTaxiDoorTexId
                        8 -> textures.astraTribalSideTexId
                        9 -> textures.kombosaPlateTexId
                        10 -> textures.golfNextLevelSideTexId
                        11 -> textures.golfDarkShineSideTexId
                        12 -> textures.golfNextLevelHoodTexId
                        13 -> textures.golfDarkShineHoodTexId
                        14 -> textures.celtaRollCageRearTexId
                        15 -> textures.streetPlateTexId
                        16 -> textures.autobotEmblemTexId
                        17 -> textures.ratPlateTexId
                        18 -> textures.bmwGtrSideLiveryTexId
                        19 -> textures.bmwGtrHoodLiveryTexId
                        20 -> textures.subaruWrcSideTexId
                        21 -> textures.skylineR34PlateTexId
                        22 -> textures.audiRingsBadgeTexId
                        23 -> textures.subaruPlateTexId
                        24 -> textures.nsxTenseiPlateTexId
                        25 -> textures.ogroHoodTexId
                        26 -> textures.ogroDoorTexId
                        else -> continue
                    }
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
                    drawLitMesh(
                        lit, dMesh, chassisMat, viewProj,
                        useTexture = true, useVertexColor = false,
                        roughness = 0.36f, metalness = 0.10f, hitFlash = hitFlash
                    )
                }
                GLES30.glDisable(GLES30.GL_BLEND)
            }

            // Optional translucent tinted cabin glass (e.g., over interior roll cages)
            tmpl.tintedGlassMesh?.let { tgMesh ->
                GLES30.glEnable(GLES30.GL_BLEND)
                GLES30.glDepthMask(false)
                drawLitMesh(
                    lit, tgMesh, chassisMat, viewProj,
                    roughness = 0.04f, metalness = 0.18f, hitFlash = hitFlash, opacity = 0.56f, carPaintBoost = 1.22f
                )
                GLES30.glDepthMask(true)
                GLES30.glDisable(GLES30.GL_BLEND)
            }

            // Optional crystal-clear glossy glass headlight lens covers
            tmpl.clearLensMesh?.let { clMesh ->
                GLES30.glEnable(GLES30.GL_BLEND)
                GLES30.glDepthMask(false)
                drawLitMesh(
                    lit, clMesh, chassisMat, viewProj,
                    roughness = 0.025f, metalness = 0.22f, hitFlash = hitFlash, opacity = 0.30f, carPaintBoost = 1.24f
                )
                GLES30.glDepthMask(true)
                GLES30.glDisable(GLES30.GL_BLEND)
            }

            // 4 Wheels matching authentic WheelStyle: split matte rubber tire + metallic rim (dirty for RAT_LUG)
            val (activeTireMesh, activeRimMesh) = wheelMeshes.getOrPut(tmpl.wheelStyle) {
                val split = CarBodyParts.buildSplitWheelMesh(tmpl.wheelStyle)
                split.tire.toMesh() to split.rim.toMesh()
            }
            val isRatWheel = tmpl.wheelStyle == WheelStyle.RAT_LUG
            val wheelPositions = arrayOf(
                floatArrayOf(-tmpl.wheelTrackX, tmpl.wheelRadius, tmpl.frontAxleZ, 1f),
                floatArrayOf(tmpl.wheelTrackX, tmpl.wheelRadius, tmpl.frontAxleZ, 1f),
                floatArrayOf(-tmpl.wheelTrackX, tmpl.wheelRadius, tmpl.rearAxleZ, 0f),
                floatArrayOf(tmpl.wheelTrackX, tmpl.wheelRadius, tmpl.rearAxleZ, 0f)
            )
            val wMat = FloatArray(16)
            val cMat = FloatArray(16)
            val idMat = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
            val wRadiusScale = tmpl.wheelRadius / 0.36f
            val showCaliper = tmpl.wheelStyle != WheelStyle.BABY_MOON &&
                tmpl.wheelStyle != WheelStyle.WHITEWALL &&
                tmpl.wheelStyle != WheelStyle.STEELIE &&
                tmpl.wheelStyle != WheelStyle.RAT_LUG &&
                tmpl.wheelStyle != WheelStyle.WIRE_LOWRIDER &&
                tmpl.wheelStyle != WheelStyle.MYSTERY_FLOWER
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            for (wp in wheelPositions) {
                val isFront = wp[3] > 0.5f
                val wWidthScale = (if (isFront) tmpl.wheelWidth else tmpl.rearWheelWidth) / 0.28f
                Matrix.setIdentityM(wMat, 0)
                Matrix.multiplyMM(wMat, 0, chassisMat, 0, idMat, 0)
                Matrix.translateM(wMat, 0, wp[0], wp[1], wp[2])
                if (isFront && steerAngle != 0f) {
                    Matrix.rotateM(wMat, 0, steerAngle * 57.29578f, 0f, 1f, 0f)
                }
                Matrix.rotateM(wMat, 0, wheelSpin * 57.29578f, 1f, 0f, 0f)
                Matrix.scaleM(wMat, 0, wWidthScale, wRadiusScale, wRadiusScale)

                // Tire rubber: strictly matte vulcanized rubber grain texture, ZERO shine
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.rubberGrainTexId)
                drawLitMesh(
                    lit, activeTireMesh, wMat, viewProj,
                    useTexture = true, useVertexColor = true,
                    roughness = 0.96f, metalness = 0.0f, hitFlash = hitFlash,
                    uvScaleX = 3.2f, uvScaleY = 2.2f
                )

                // Wheel rim: crisp shiny metallic alloy/chrome (or lightly stained/dirty steelie for Rat Rod)
                if (isRatWheel) {
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.ratRimDirtTexId)
                    drawLitMesh(
                        lit, activeRimMesh, wMat, viewProj,
                        useTexture = true, useVertexColor = true,
                        roughness = 0.68f, metalness = 0.32f, hitFlash = hitFlash,
                        uvScaleX = 1.6f, uvScaleY = 1.6f
                    )
                } else {
                    drawLitMesh(
                        lit, activeRimMesh, wMat, viewProj,
                        useTexture = false, useVertexColor = true,
                        roughness = 0.11f, metalness = 0.92f, hitFlash = hitFlash,
                        carPaintBoost = 0.96f
                    )
                }

                if (showCaliper) {
                    // Stationary brake caliper anchored to suspension knuckle (steers on front, NEVER spins!)
                    Matrix.setIdentityM(cMat, 0)
                    Matrix.multiplyMM(cMat, 0, chassisMat, 0, idMat, 0)
                    Matrix.translateM(cMat, 0, wp[0], wp[1], wp[2])
                    if (isFront && steerAngle != 0f) {
                        Matrix.rotateM(cMat, 0, steerAngle * 57.29578f, 0f, 1f, 0f)
                    }
                    if (!isFront) {
                        Matrix.rotateM(cMat, 0, 180f, 0f, 1f, 0f)
                    }
                    Matrix.scaleM(cMat, 0, wWidthScale, wRadiusScale, wRadiusScale)
                    val activeCaliperMesh = when (tmpl.bodyStyle) {
                        CarBodyStyle.FORDGT, CarBodyStyle.SPORT, CarBodyStyle.GT, CarBodyStyle.TRACKCAR -> brakeCaliperYellowMesh
                        CarBodyStyle.WINGCAR, CarBodyStyle.CAMARORAT, CarBodyStyle.MUSCLE, CarBodyStyle.MUSTANG60 -> brakeCaliperAmberMesh
                        else -> brakeCaliperMesh
                    }
                    drawLitMesh(lit, activeCaliperMesh, cMat, viewProj, roughness = 0.22f, metalness = 0.54f, hitFlash = hitFlash, carPaintBoost = 0.78f)
                }
            }

            // Police siren lightbar
            if (tmpl.hasPoliceLightbar) {
                val barMat = FloatArray(16)
                Matrix.setIdentityM(barMat, 0)
                Matrix.multiplyMM(barMat, 0, chassisMat, 0, FloatArray(16).apply { Matrix.setIdentityM(this, 0) }, 0)
                Matrix.translateM(barMat, 0, 0f, tmpl.roofY + 0.1f, -0.15f)
                drawLitMesh(lit, policeBarBaseMesh, barMat, viewProj, roughness = 0.35f, metalness = 0.4f)
                val pulse = sin(raceTime * 16f)
                val redE = if (pulse >= 0f) 1.7f else 0.18f
                val blueE = if (pulse < 0f) 1.7f else 0.18f
                drawLitMesh(lit, policeBarRedMesh, barMat, viewProj, emissiveX = redE, emissiveY = 0.08f, emissiveZ = 0.08f)
                drawLitMesh(lit, policeBarBlueMesh, barMat, viewProj, emissiveX = 0.1f, emissiveY = 0.38f, emissiveZ = blueE)
            }

            // Saveiro Paredao animated speakers & RGB bar aligned to SaveiroParedaoGeometry cabinet
            if (tmpl.hasParedaoRig) {
                val beat = 0.5f + 0.5f * sin(raceTime * 15f)
                val bassScale = 1f + beat * 0.16f
                val wallMat = FloatArray(16)
                Matrix.setIdentityM(wallMat, 0)
                Matrix.multiplyMM(wallMat, 0, chassisMat, 0, FloatArray(16).apply { Matrix.setIdentityM(this, 0) }, 0)
                Matrix.translateM(wallMat, 0, 0f, 1.24f, -1.25f)
                for (sx in floatArrayOf(-0.35f, 0.35f)) {
                    for (sy in floatArrayOf(-0.32f, 0.20f)) {
                        val spMat = FloatArray(16)
                        Matrix.setIdentityM(spMat, 0)
                        Matrix.multiplyMM(spMat, 0, wallMat, 0, FloatArray(16).apply { Matrix.setIdentityM(this, 0) }, 0)
                        Matrix.translateM(spMat, 0, sx, sy, -0.64f)
                        Matrix.rotateM(spMat, 0, 180f, 0f, 1f, 0f)
                        Matrix.scaleM(spMat, 0, bassScale * 0.90f, bassScale * 0.90f, bassScale)
                        drawLitMesh(lit, paredaoSpeakerConeMesh, spMat, viewProj, emissiveX = 0.10f, emissiveY = 0.28f * beat, emissiveZ = 0.44f * beat)
                    }
                }
                val ledMat = FloatArray(16)
                Matrix.setIdentityM(ledMat, 0)
                Matrix.multiplyMM(ledMat, 0, wallMat, 0, FloatArray(16).apply { Matrix.setIdentityM(this, 0) }, 0)
                Matrix.translateM(ledMat, 0, 0f, 0.72f, -0.58f)
                Matrix.scaleM(ledMat, 0, 0.92f, 0.34f, 0.65f)
                val lr = 0.5f + 0.5f * sin(raceTime * 5f)
                val lg = 0.5f + 0.5f * sin(raceTime * 5f + 2.1f)
                val lb = 0.5f + 0.5f * sin(raceTime * 5f + 4.2f)
                drawLitMesh(lit, paredaoLedBarMesh, ledMat, viewProj, emissiveX = lr * 1.4f, emissiveY = lg * 1.4f, emissiveZ = lb * 1.4f, useVertexColor = false, baseR = lr, baseG = lg, baseB = lb)
            }
        }

        // Headlight flash halo beams + ground splash (used for Bumblebee 2x headlight blink after detransforming!)
        if (headlightFlash > 0.05f && bumblebeeRatio < 0.25f) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glDepthMask(false)
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            unlit.use()
            unlit.setVec2("uUvScale", 1f, 1f)
            unlit.setInt("uUseTexture", 1)
            unlit.setInt("uUseVertexColor", 0)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            val idM = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.glowDiscTexId)
            unlit.setInt("uTexture", 0)
            for (side in floatArrayOf(-1f, 1f)) {
                val fM = FloatArray(16)
                Matrix.multiplyMM(fM, 0, modelMat, 0, idM, 0)
                Matrix.translateM(fM, 0, side * 0.74f, 0.66f, 1.94f)
                Matrix.rotateM(fM, 0, 90f, 1f, 0f, 0f)
                Matrix.scaleM(fM, 0, 0.30f * headlightFlash, 0.30f * headlightFlash, 0.30f * headlightFlash)
                val mvpF = FloatArray(16)
                Matrix.multiplyMM(mvpF, 0, viewProj, 0, fM, 0)
                unlit.setMat4("uMvpMatrix", mvpF)
                unlit.setVec4("uColor", 1f, 0.94f, 0.76f, (0.46f * headlightFlash).coerceIn(0f, 0.65f))
                tailGlowPoolMesh.draw()
            }
            // Forward ground headlight cone splash
            val beamM = FloatArray(16)
            Matrix.multiplyMM(beamM, 0, modelMat, 0, idM, 0)
            Matrix.translateM(beamM, 0, 0f, 0.055f, 7.2f)
            Matrix.scaleM(beamM, 0, 0.72f, 1f, 0.48f)
            val mvpB = FloatArray(16)
            Matrix.multiplyMM(mvpB, 0, viewProj, 0, beamM, 0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.headlightPoolTexId)
            unlit.setMat4("uMvpMatrix", mvpB)
            unlit.setVec4("uColor", 1f, 0.94f, 0.78f, (0.38f * headlightFlash).coerceIn(0f, 0.55f))
            headlightPoolMesh.draw()

            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDepthMask(true)
            lit.use()
        }

        // Bumblebee articulated robot rig when transformed
        if (tmpl.hasBumblebeeRig && bumblebeeRatio > 0.04f) {
            drawBumblebeeRig(lit, modelMat, viewProj, bumblebeeRatio, raceTime, hitFlash, isBumblebeeDashing)
        }

        // Vivid twin orange-gold-white arcade exhaust flames on car rear (matching reference image!)
        val carFlameAlpha = if (tmpl.hasBumblebeeRig) (1f - bumblebeeRatio * 2.2f).coerceIn(0f, 1f) else 1f
        if (racer.boostTimer > 0f && racer.wreckTimer <= 0f && carFlameAlpha > 0.05f) {
            val flicker = (0.90f + 0.44f * sin(raceTime * 46f)) * carFlameAlpha
            GLES30.glEnable(GLES30.GL_BLEND)
            for (ex in floatArrayOf(-0.46f, 0.46f)) {
                val fMat = FloatArray(16)
                Matrix.setIdentityM(fMat, 0)
                Matrix.multiplyMM(fMat, 0, modelMat, 0, FloatArray(16).apply { Matrix.setIdentityM(this, 0) }, 0)
                Matrix.translateM(fMat, 0, ex, 0.34f, -2.35f)
                Matrix.scaleM(fMat, 0, flicker * 1.12f, flicker * 1.12f, (1.25f + flicker * 0.55f))
                drawLitMesh(
                    lit, flameOuterMesh, fMat, viewProj,
                    useVertexColor = false,
                    baseR = 1.0f, baseG = 0.42f, baseB = 0.06f,
                    emissiveX = 1.65f, emissiveY = 0.68f, emissiveZ = 0.08f,
                    opacity = 0.88f * carFlameAlpha
                )
                drawLitMesh(
                    lit, flameCoreMesh, fMat, viewProj,
                    useVertexColor = false,
                    baseR = 1.0f, baseG = 0.96f, baseB = 0.62f,
                    emissiveX = 1.7f, emissiveY = 1.48f, emissiveZ = 0.65f,
                    opacity = carFlameAlpha
                )
            }
        }

        // Compact aerodynamic shield cocoon hugging the car body (no hit counter/indicator)
        if (racer.shieldTimer > 0f) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glDepthMask(false)
            val sMat = FloatArray(16)
            Matrix.setIdentityM(sMat, 0)
            Matrix.multiplyMM(sMat, 0, modelMat, 0, FloatArray(16).apply { Matrix.setIdentityM(this, 0) }, 0)
            Matrix.translateM(sMat, 0, 0f, 0.68f, 0f)
            val pulse = 1f + 0.025f * sin(raceTime * 8f)
            Matrix.scaleM(sMat, 0, pulse * 1.24f, pulse * 0.92f, pulse * 2.48f)
            drawLitMesh(
                lit, shieldSphereMesh, sMat, viewProj,
                useVertexColor = false,
                baseR = 0.25f, baseG = 0.58f, baseB = 1f,
                emissiveX = 0.16f, emissiveY = 0.48f, emissiveZ = 0.95f,
                opacity = 0.24f
            )
            val ringGlow = 0.72f + 0.28f * sin(raceTime * 7f)
            drawLitMesh(
                lit, shieldRingMesh, sMat, viewProj,
                useVertexColor = false,
                baseR = 0.48f, baseG = 0.88f, baseB = 1f,
                emissiveX = 0.40f * ringGlow, emissiveY = 0.86f * ringGlow, emissiveZ = 1.2f * ringGlow,
                opacity = 0.72f
            )
            GLES30.glDepthMask(true)
        }
    }

    private fun smoothStep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun drawBumblebeeRig(
        lit: ShaderProgram,
        carModel: FloatArray,
        viewProj: FloatArray,
        ratio: Float,
        time: Float,
        hitFlash: Float,
        isDashing: Boolean
    ) {
        val idMat = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
        val pRise = smoothStep(0.08f, 0.72f, ratio)
        val pChest = smoothStep(0.18f, 0.76f, ratio)
        val pArms = smoothStep(0.28f, 0.86f, ratio)
        val pWings = smoothStep(0.24f, 0.90f, ratio)
        val pHead = smoothStep(0.48f, 1.00f, ratio)

        val hoverOffset = if (isDashing) (0.28f + sin(time * 9f) * 0.06f) * pRise else 0f
        val torsoBaseY = 0.56f + pRise * 0.88f + hoverOffset
        val dashPitchDeg = if (isDashing) 32f * pRise else 4f * pRise

        val robotBase = FloatArray(16)
        Matrix.multiplyMM(robotBase, 0, carModel, 0, idMat, 0)
        Matrix.translateM(robotBase, 0, 0f, torsoBaseY, 0f)
        Matrix.rotateM(robotBase, 0, dashPitchDeg, 1f, 0f, 0f)
        val rigScale = 0.28f + pRise * 0.72f
        Matrix.scaleM(robotBase, 0, rigScale, rigScale, rigScale)

        // 1. Torso Core + Beetle Fender Chest Halves + Glowing Round Headlights + Autobot Crest
        drawLitMesh(lit, botTorsoCoreMesh, robotBase, viewProj, roughness = 0.22f, metalness = 0.55f, hitFlash = hitFlash)

        val chestSpread = (1f - pChest) * 0.22f
        val chestYaw = (1f - pChest) * 26f
        for (side in floatArrayOf(-1f, 1f)) {
            val cM = FloatArray(16)
            Matrix.multiplyMM(cM, 0, robotBase, 0, idMat, 0)
            Matrix.translateM(cM, 0, side * (0.31f + chestSpread), 0.12f, 0.16f)
            Matrix.rotateM(cM, 0, side * (10f + chestYaw), 0f, 1f, 0f)
            Matrix.rotateM(cM, 0, -8f, 1f, 0f, 0f)
            drawLitMesh(lit, botChestHalfMesh, cM, viewProj, roughness = 0.20f, metalness = 0.38f, hitFlash = hitFlash)
            drawLitMesh(
                lit, botChestHeadlightLensMesh, cM, viewProj,
                emissiveX = 1.95f * pChest, emissiveY = 1.90f * pChest, emissiveZ = 1.65f * pChest,
                roughness = 0.12f, metalness = 0.2f, hitFlash = hitFlash
            )
        }

        // Autobot crest badge centered on chest sternum
        if (pChest > 0.25f) {
            val crestM = FloatArray(16)
            Matrix.multiplyMM(crestM, 0, robotBase, 0, idMat, 0)
            Matrix.translateM(crestM, 0, 0f, 0.10f, 0.342f)
            Matrix.rotateM(crestM, 0, -8f, 1f, 0f, 0f)
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.autobotEmblemTexId)
            drawLitMesh(
                lit, botAutobotCrestQuad, crestM, viewProj,
                useTexture = true, useVertexColor = false,
                roughness = 0.26f, metalness = 0.45f, hitFlash = hitFlash, opacity = pChest
            )
            GLES30.glDisable(GLES30.GL_BLEND)
        }

        // 2. Horned Head & Glowing Cyan Eyes (rises & snaps forward cleanly near end of transform)
        if (pHead > 0.05f) {
            val headM = FloatArray(16)
            Matrix.multiplyMM(headM, 0, robotBase, 0, idMat, 0)
            Matrix.translateM(headM, 0, 0f, 0.62f - (1f - pHead) * 0.28f, 0.04f)
            Matrix.rotateM(headM, 0, -dashPitchDeg * 0.72f, 1f, 0f, 0f)
            if (!isDashing) {
                Matrix.rotateM(headM, 0, sin(time * 1.4f) * 12f, 0f, 1f, 0f)
            }
            Matrix.scaleM(headM, 0, 0.55f + 0.45f * pHead, 0.55f + 0.45f * pHead, 0.55f + 0.45f * pHead)
            drawLitMesh(lit, botHeadMesh, headM, viewProj, roughness = 0.20f, metalness = 0.48f, hitFlash = hitFlash)
            drawLitMesh(
                lit, botVisorMesh, headM, viewProj,
                emissiveX = 0.28f, emissiveY = 1.25f, emissiveZ = 1.85f
            )
        }

        // 3. Articulated Arms (Showroom: heroic poised cannon/blade | Race Dash: swept back aerodynamically!)
        val armFoldX = (1f - pArms) * -72f
        for (side in floatArrayOf(-1f, 1f)) {
            val swM = FloatArray(16)
            Matrix.multiplyMM(swM, 0, robotBase, 0, idMat, 0)
            Matrix.translateM(swM, 0, side * 0.62f, 0.30f, -0.06f)
            Matrix.rotateM(swM, 0, side * -12f, 0f, 0f, 1f)
            drawLitMesh(lit, botShoulderWheelMesh, swM, viewProj, roughness = 0.34f, metalness = 0.38f, hitFlash = hitFlash)

            val aM = FloatArray(16)
            Matrix.multiplyMM(aM, 0, robotBase, 0, idMat, 0)
            Matrix.translateM(aM, 0, side * (0.64f + (1f - pArms) * -0.18f), 0.22f, 0.02f)
            if (isDashing) {
                // Aerodynamic swept-back jet dash pose
                Matrix.rotateM(aM, 0, -56f + armFoldX * 0.4f + sin(time * 8f) * 3f, 1f, 0f, 0f)
                Matrix.rotateM(aM, 0, side * 24f, 0f, 0f, 1f)
            } else {
                // Heroic showroom stance (right arm cannon slightly angled forward, left arm poised)
                val pitch = if (side < 0f) 42f else 12f
                Matrix.rotateM(aM, 0, pitch + armFoldX, 1f, 0f, 0f)
                Matrix.rotateM(aM, 0, side * 14f, 0f, 0f, 1f)
            }
            val armMesh = if (side < 0f) botArmCannonMesh else botArmBladeMesh
            drawLitMesh(lit, armMesh, aM, viewProj, roughness = 0.24f, metalness = 0.48f, hitFlash = hitFlash)
        }

        // 4. Articulated Thighs + Bending Knees + Boots + Heel Thruster Nozzles
        val legCycle = if (isDashing) sin(time * 8f) * 5f else 0f
        val dashFlameFlicker = 0.88f + 0.38f * sin(time * 44f)
        for (side in floatArrayOf(-1f, 1f)) {
            val tM = FloatArray(16)
            Matrix.multiplyMM(tM, 0, robotBase, 0, idMat, 0)
            Matrix.translateM(tM, 0, side * 0.23f, -0.52f, 0.02f)
            if (isDashing) {
                // Forward-tilted torso counter-rotated legs trailing cleanly back for Dash!
                val thighAngle = -14f + (if (side < 0f) 6f else -8f) + legCycle * side
                Matrix.rotateM(tM, 0, thighAngle, 1f, 0f, 0f)
                Matrix.rotateM(tM, 0, side * 7f, 0f, 0f, 1f)
            } else {
                Matrix.rotateM(tM, 0, -dashPitchDeg + (if (side < 0f) 8f else -8f), 1f, 0f, 0f)
                Matrix.rotateM(tM, 0, side * 9f, 0f, 0f, 1f)
            }
            drawLitMesh(lit, botThighMesh, tM, viewProj, roughness = 0.26f, metalness = 0.45f, hitFlash = hitFlash)

            // Knee -> Shin/Boot articulation
            val sM = FloatArray(16)
            Matrix.multiplyMM(sM, 0, tM, 0, idMat, 0)
            Matrix.translateM(sM, 0, 0f, -0.44f, 0f)
            if (isDashing) {
                // Knees bent backwards so heel thrusters point cleanly backward (-Z)!
                Matrix.rotateM(sM, 0, -34f, 1f, 0f, 0f)
            } else {
                Matrix.rotateM(sM, 0, if (side < 0f) -8f else 8f, 1f, 0f, 0f)
            }
            drawLitMesh(lit, botShinBootMesh, sM, viewProj, roughness = 0.24f, metalness = 0.48f, hitFlash = hitFlash)

            // Heel thruster cyan inner ring & active jet flame during Dash!
            val hGlowM = FloatArray(16)
            Matrix.multiplyMM(hGlowM, 0, sM, 0, idMat, 0)
            Matrix.translateM(hGlowM, 0, 0f, -0.54f, -0.27f)
            drawLitMesh(
                lit, botHeelGlowMesh, hGlowM, viewProj,
                emissiveX = 0.25f, emissiveY = 1.1f * pRise, emissiveZ = 1.6f * pRise
            )

            if (isDashing && ratio > 0.35f) {
                val jetStrength = ((ratio - 0.35f) / 0.65f).coerceIn(0f, 1f)
                val fM = FloatArray(16)
                Matrix.multiplyMM(fM, 0, hGlowM, 0, idMat, 0)
                Matrix.translateM(fM, 0, 0f, 0f, -0.48f * jetStrength)
                Matrix.scaleM(fM, 0, 0.56f * dashFlameFlicker, 0.56f * dashFlameFlicker, (0.85f + 0.55f * dashFlameFlicker) * jetStrength)
                GLES30.glEnable(GLES30.GL_BLEND)
                drawLitMesh(
                    lit, flameOuterMesh, fM, viewProj,
                    useVertexColor = false,
                    baseR = 0.14f, baseG = 0.80f, baseB = 1f,
                    emissiveX = 0.25f, emissiveY = 1.15f, emissiveZ = 1.75f,
                    opacity = 0.86f * jetStrength
                )
                drawLitMesh(
                    lit, flameCoreMesh, fM, viewProj,
                    useVertexColor = false,
                    baseR = 0.94f, baseG = 0.98f, baseB = 1f,
                    emissiveX = 1.2f, emissiveY = 1.4f, emissiveZ = 1.7f,
                    opacity = jetStrength
                )
            }
        }

        // 5. Iconic Beetle Door Wings + Back Jet Thruster Pods (and dual Back Jet Flames during Dash!)
        val wingFlareYaw = if (isDashing) 48f * pWings else 28f * pWings
        val wingLiftRoll = if (isDashing) 18f * pWings else 26f * pWings
        for (side in floatArrayOf(-1f, 1f)) {
            val wM = FloatArray(16)
            Matrix.multiplyMM(wM, 0, robotBase, 0, idMat, 0)
            Matrix.translateM(wM, 0, side * (0.48f + pWings * 0.26f), 0.26f, -0.28f)
            Matrix.rotateM(wM, 0, side * -wingFlareYaw, 0f, 1f, 0f)
            Matrix.rotateM(wM, 0, side * wingLiftRoll, 0f, 0f, 1f)
            if (side < 0f) Matrix.rotateM(wM, 0, 180f, 0f, 1f, 0f)
            drawLitMesh(lit, botWingMesh, wM, viewProj, roughness = 0.20f, metalness = 0.42f, hitFlash = hitFlash)

            val pM = FloatArray(16)
            Matrix.multiplyMM(pM, 0, robotBase, 0, idMat, 0)
            Matrix.translateM(pM, 0, side * 0.26f, 0.06f, -0.44f)
            Matrix.rotateM(pM, 0, if (isDashing) -14f else -8f, 1f, 0f, 0f)
            drawLitMesh(
                lit, botPodMesh, pM, viewProj,
                emissiveX = 0.20f, emissiveY = 0.78f * pRise, emissiveZ = 1.35f * pRise,
                roughness = 0.24f, metalness = 0.55f, hitFlash = hitFlash
            )

            if (isDashing && ratio > 0.35f) {
                val jetStrength = ((ratio - 0.35f) / 0.65f).coerceIn(0f, 1f)
                val bfM = FloatArray(16)
                Matrix.multiplyMM(bfM, 0, pM, 0, idMat, 0)
                Matrix.translateM(bfM, 0, 0f, 0f, -0.74f * jetStrength)
                Matrix.scaleM(bfM, 0, 0.85f * dashFlameFlicker, 0.85f * dashFlameFlicker, (1.15f + 0.65f * dashFlameFlicker) * jetStrength)
                GLES30.glEnable(GLES30.GL_BLEND)
                drawLitMesh(
                    lit, flameOuterMesh, bfM, viewProj,
                    useVertexColor = false,
                    baseR = 0.14f, baseG = 0.82f, baseB = 1f,
                    emissiveX = 0.28f, emissiveY = 1.25f, emissiveZ = 1.85f,
                    opacity = 0.88f * jetStrength
                )
                drawLitMesh(
                    lit, flameCoreMesh, bfM, viewProj,
                    useVertexColor = false,
                    baseR = 0.94f, baseG = 0.98f, baseB = 1f,
                    emissiveX = 1.25f, emissiveY = 1.45f, emissiveZ = 1.75f,
                    opacity = jetStrength
                )
            }
        }
    }

    fun drawCarShadow(
        shadowShader: ShaderProgram,
        racer: RacerState,
        lightViewProj: FloatArray
    ) {
        val tmpl = getTemplate(racer.carSpec)
        val modelMat = scratchModelMat
        val rxPos = racer.displayX
        val ryPos = racer.displayY
        val rzPos = racer.displayZ
        val rHeading = racer.displayHeading
        val rAirH = racer.displayAirHeight
        val rHopY = racer.displayHopY
        val rPitch = racer.displayBumpPitchX
        val rRoll = racer.displayBumpTiltZ
        if (racer.useBasis3D) {
            val dFx = racer.displayFwdX; val dFy = racer.displayFwdY; val dFz = racer.displayFwdZ
            val dUx = racer.displayUpX; val dUy = racer.displayUpY; val dUz = racer.displayUpZ
            val fLen = sqrt(dFx * dFx + dFy * dFy + dFz * dFz).coerceAtLeast(0.001f)
            val basisFx = dFx / fLen; val basisFy = dFy / fLen; val basisFz = dFz / fLen
            var rx = dUy * basisFz - dUz * basisFy
            var ry = dUz * basisFx - dUx * basisFz
            var rz = dUx * basisFy - dUy * basisFx
            val rLen = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(0.001f)
            val basisRx = rx / rLen; val basisRy = ry / rLen; val basisRz = rz / rLen
            var ux = basisFy * basisRz - basisFz * basisRy
            var uy = basisFz * basisRx - basisFx * basisRz
            var uz = basisFx * basisRy - basisFy * basisRx
            val uLen = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(0.001f)
            val basisUx = ux / uLen; val basisUy = uy / uLen; val basisUz = uz / uLen
            val lift = rAirH + rHopY
            modelMat[0] = basisRx; modelMat[1] = basisRy; modelMat[2] = basisRz; modelMat[3] = 0f
            modelMat[4] = basisUx; modelMat[5] = basisUy; modelMat[6] = basisUz; modelMat[7] = 0f
            modelMat[8] = basisFx; modelMat[9] = basisFy; modelMat[10] = basisFz; modelMat[11] = 0f
            modelMat[12] = rxPos + basisUx * lift
            modelMat[13] = ryPos + basisUy * lift
            modelMat[14] = rzPos + basisUz * lift
            modelMat[15] = 1f
        } else {
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, rxPos, ryPos + rAirH + rHopY, rzPos)
            Matrix.rotateM(modelMat, 0, rHeading * 57.29578f, 0f, 1f, 0f)
            if (racer.slopeGrade != 0f) {
                Matrix.rotateM(modelMat, 0, (-asin(racer.slopeGrade.coerceIn(-0.45f, 0.45f))) * 57.29578f, 1f, 0f, 0f)
            }
        }
        val rollDeg = (rRoll + racer.rolloverAngleZ) * 57.29578f
        val pitchDeg = (rPitch + racer.rolloverAngleX) * 57.29578f
        if (rollDeg != 0f) Matrix.rotateM(modelMat, 0, rollDeg, 0f, 0f, 1f)
        if (pitchDeg != 0f) Matrix.rotateM(modelMat, 0, pitchDeg, 1f, 0f, 0f)

        Matrix.multiplyMM(scratchMvp, 0, lightViewProj, 0, modelMat, 0)
        shadowShader.setMat4("uLightMvpMatrix", scratchMvp)
        tmpl.bodyMesh.draw()

        // Cast all 4 tire meshes into the directional shadow map so shadows physically connect to the asphalt!
        val tireMesh = wheelMeshes.getOrPut(tmpl.wheelStyle) {
            val split = CarBodyParts.buildSplitWheelMesh(tmpl.wheelStyle)
            split.tire.toMesh() to split.rim.toMesh()
        }.first
        val wRadiusScale = tmpl.wheelRadius / 0.36f
        val wheelXs = floatArrayOf(-tmpl.wheelTrackX, tmpl.wheelTrackX, -tmpl.wheelTrackX, tmpl.wheelTrackX)
        val wheelZs = floatArrayOf(tmpl.frontAxleZ, tmpl.frontAxleZ, tmpl.rearAxleZ, tmpl.rearAxleZ)
        for (i in 0..3) {
            val isFront = i < 2
            val wWidthScale = (if (isFront) tmpl.wheelWidth else tmpl.rearWheelWidth) / 0.28f
            System.arraycopy(modelMat, 0, scratchChassisMat, 0, 16)
            Matrix.translateM(scratchChassisMat, 0, wheelXs[i], tmpl.wheelRadius, wheelZs[i])
            Matrix.scaleM(scratchChassisMat, 0, wWidthScale, wRadiusScale, wRadiusScale)
            Matrix.multiplyMM(scratchMvp, 0, lightViewProj, 0, scratchChassisMat, 0)
            shadowShader.setMat4("uLightMvpMatrix", scratchMvp)
            tireMesh.draw()
        }
    }

    private fun drawLitMesh(
        lit: ShaderProgram,
        mesh: Mesh,
        modelMat: FloatArray,
        viewProj: FloatArray,
        useTexture: Boolean = false,
        useVertexColor: Boolean = true,
        baseR: Float = 1f,
        baseG: Float = 1f,
        baseB: Float = 1f,
        emissiveX: Float = 0f,
        emissiveY: Float = 0f,
        emissiveZ: Float = 0f,
        roughness: Float = 0.32f,
        metalness: Float = 0.35f,
        hitFlash: Float = 0f,
        opacity: Float = 1f,
        uvScaleX: Float = 1f,
        uvScaleY: Float = 1f,
        carPaintBoost: Float = 0f
    ) {
        Matrix.multiplyMM(scratchMvp, 0, viewProj, 0, modelMat, 0)
        scratchNorm3[0] = modelMat[0]; scratchNorm3[1] = modelMat[1]; scratchNorm3[2] = modelMat[2]
        scratchNorm3[3] = modelMat[4]; scratchNorm3[4] = modelMat[5]; scratchNorm3[5] = modelMat[6]
        scratchNorm3[6] = modelMat[8]; scratchNorm3[7] = modelMat[9]; scratchNorm3[8] = modelMat[10]
        lit.setMat4("uMvpMatrix", scratchMvp)
        lit.setMat4("uModelMatrix", modelMat)
        lit.setMat3("uNormalMatrix", scratchNorm3)
        lit.setVec2("uUvScale", uvScaleX, uvScaleY)
        lit.setInt("uUseTexture", if (useTexture) 1 else 0)
        lit.setInt("uUseVertexColor", if (useVertexColor && mesh.hasVertexColors) 1 else 0)
        lit.setVec4("uBaseColor", baseR, baseG, baseB, 1f)
        lit.setVec3("uEmissiveColor", emissiveX, emissiveY, emissiveZ)
        lit.setFloat("uRoughness", roughness)
        lit.setFloat("uMetalness", metalness)
        lit.setFloat("uHitFlash", hitFlash)
        lit.setFloat("uOpacity", opacity)
        lit.setFloat("uCarPaintBoost", carPaintBoost)
        if (useTexture) lit.setInt("uTexture", 0)
        mesh.draw()
    }

    fun dispose() {
        templateCache.values.forEach { it.dispose() }
        templateCache.clear()
        wheelMeshes.values.forEach { (tire, rim) ->
            tire.dispose()
            rim.dispose()
        }
        wheelMeshes.clear()
        shadowQuadMesh.dispose()
        lazyMeshes.forEach { it.dispose() }
        lazyMeshes.clear()
    }
}
