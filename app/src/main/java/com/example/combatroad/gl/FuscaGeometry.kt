package com.example.combatroad.gl

import com.example.combatroad.model.CarBodyStyle
import com.example.combatroad.model.CarSpec
import kotlin.math.*

/**
 * Exterior-only curvy rebuild of the 1980 VW Fusca 1300 (Brazuka class) modeled directly
 * from the generated sky-blue 4-view reference sheet (`img_ref_fusca`).
 * Features the unmistakable domed rounded roofline, smoked opaque glass (no interior),
 * sloped oval trunk hood with chrome center spear & VW crest, sweeping bulging front & rear
 * pontoon fenders, flat black running boards with chrome trim, curved chrome bumpers with
 * black rubber strip & vertical overriders, upright round chrome-ringed headlights, fender-top
 * amber turn signals, louvered rear engine decklid, upright oval taillights, and twin chrome
 * pea-shooter exhausts.
 */
object FuscaGeometry {

    private const val FRONT_AXLE_Z = 1.22f
    private const val REAR_AXLE_Z = -1.22f
    private const val WHEEL_RADIUS = 0.340f
    private const val WHEEL_WIDTH = 0.240f
    private const val WHEEL_TRACK_X = 0.790f

    private const val CHROME = 0xFFE2E8F0.toInt()
    private const val DARK_TRIM = 0xFF161A22.toInt()
    private const val WELL_DARK = 0xFF0A0D12.toInt()
    private const val GLASS_SMOKE = 0xFF16202C.toInt()
    private const val HEAD_WHITE = 0xFFFFF8DC.toInt()
    private const val HEAD_AMBER = 0xFFF59E0B.toInt()
    private const val TAIL_RED = 0xFFD92626.toInt()

    fun assemble(
        spec: CarSpec,
        bodyParts: MutableList<MeshData>,
        trimParts: MutableList<MeshData>,
        headParts: MutableList<MeshData>,
        tailParts: MutableList<MeshData>,
        chromeParts: MutableList<MeshData>,
        amberParts: MutableList<MeshData>,
        extraDecals: MutableList<Pair<Int, MeshData>>,
        glassParts: MutableList<MeshData>,
        clearLensParts: MutableList<MeshData>
    ): CarBlueprint {
        val p = spec.primaryHex
        val c = CarMeshCollector(
            bodyParts, trimParts, headParts, tailParts, chromeParts, amberParts,
            p, DARK_TRIM, CHROME,
            defaultTail = TAIL_RED, defaultAmber = HEAD_AMBER,
            glassParts = glassParts, clearLensParts = clearLensParts
        )

        // 1. Sculpted rounded central Beetle tub & sloped oval front/rear hoods
        val lowerRibs = listOf(
            MeshBuilder.FuselageRib(-1.86f, 0.30f, 0.54f, 0.60f, 0.39f, 0.47f, 0.35f),
            MeshBuilder.FuselageRib(-1.68f, 0.28f, 0.72f, 0.85f, 0.49f, 0.59f, 0.47f),
            MeshBuilder.FuselageRib(-1.38f, 0.26f, 0.83f, 1.05f, 0.56f, 0.64f, 0.50f),
            MeshBuilder.FuselageRib(-1.12f, 0.26f, 0.96f, 1.12f, 0.58f, 0.66f, 0.50f),
            MeshBuilder.FuselageRib(-0.86f, 0.25f, 0.91f, 0.93f, 0.60f, 0.67f, 0.54f),
            MeshBuilder.FuselageRib(-0.34f, 0.25f, 0.88f, 0.88f, 0.60f, 0.67f, 0.55f),
            MeshBuilder.FuselageRib(0.36f, 0.25f, 0.88f, 0.88f, 0.59f, 0.66f, 0.54f),
            MeshBuilder.FuselageRib(0.58f, 0.26f, 0.87f, 0.94f, 0.58f, 0.64f, 0.53f),
            MeshBuilder.FuselageRib(0.76f, 0.26f, 0.86f, 0.945f, 0.56f, 0.62f, 0.51f),
            MeshBuilder.FuselageRib(1.04f, 0.26f, 0.80f, 0.895f, 0.52f, 0.58f, 0.45f),
            MeshBuilder.FuselageRib(1.38f, 0.27f, 0.68f, 0.775f, 0.46f, 0.52f, 0.37f),
            MeshBuilder.FuselageRib(1.68f, 0.29f, 0.54f, 0.615f, 0.38f, 0.43f, 0.28f),
            MeshBuilder.FuselageRib(1.88f, 0.32f, 0.42f, 0.47f, 0.30f, 0.34f, 0.20f)
        )
        c.addBody(MeshBuilder.createLoftedRibs(lowerRibs), p)

        // Inner dark underbody floor & inner arch backing
        c.addTrim(
            MeshBuilder.createSlopedUnderbodyTub(
                width = 1.00f, yBottom = 0.27f,
                zRear = -1.64f, yRearTop = 0.54f, zRearTop = -1.10f,
                yBeltMid = 0.64f, zCowl = 0.58f, yCowlTop = 0.62f,
                zFront = 1.64f, yFrontTop = 0.42f, topTaperX = 0.16f
            ),
            WELL_DARK
        )

        // 2. Iconic sweeping curved front & rear standalone pontoon fenders
        val sortedTubRibs = lowerRibs.sortedBy { it.z }
        val tubWidthAtZ: (Float) -> Float = { qz ->
            when {
                qz <= sortedTubRibs.first().z -> sortedTubRibs.first().hwBelt
                qz >= sortedTubRibs.last().z -> sortedTubRibs.last().hwBelt
                else -> {
                    var w = sortedTubRibs.first().hwBelt
                    for (ri in 0 until sortedTubRibs.size - 1) {
                        val r0 = sortedTubRibs[ri]
                        val r1 = sortedTubRibs[ri + 1]
                        if (qz in r0.z..r1.z) {
                            val f = (qz - r0.z) / max(0.001f, r1.z - r0.z)
                            w = r0.hwBelt + (r1.hwBelt - r0.hwBelt) * f
                            break
                        }
                    }
                    w
                }
            }
        }
        for (side in floatArrayOf(-1f, 1f)) {
            c.addBody(
                MeshBuilder.createBeetlePontoonFender(
                    sideSign = side, isFront = true,
                    centerZ = FRONT_AXLE_Z, wheelY = WHEEL_RADIUS, archRadius = 0.408f,
                    tubWidthAtZ = tubWidthAtZ, segs = 28
                ), p
            )
            c.addBody(
                MeshBuilder.createBeetlePontoonFender(
                    sideSign = side, isFront = false,
                    centerZ = REAR_AXLE_Z, wheelY = WHEEL_RADIUS, archRadius = 0.408f,
                    tubWidthAtZ = tubWidthAtZ, segs = 28
                ), p
            )
            for (wz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
                c.addTrim(
                    MeshBuilder.createCylinder(0.382f, 0.382f, 0.14f, 16),
                    WELL_DARK, tx = side * 0.56f, ty = WHEEL_RADIUS, tz = wz, rz = PI.toFloat() * 0.5f
                )
            }
            // Flat black running boards (estribos) with crisp chrome outer trim strip
            c.addTrim(MeshBuilder.createBox(0.33f, 0.064f, 1.70f), DARK_TRIM, tx = side * 0.715f, ty = 0.268f, tz = 0f)
            c.addChrome(MeshBuilder.createBox(0.028f, 0.030f, 1.68f), CHROME, tx = side * 0.882f, ty = 0.278f, tz = 0f)
        }

        // 3. Domed rounded Fusca greenhouse with opaque smoked glass & chrome belt/window trim
        addDomedCabin(c, p)

        // 4. Exterior chrome details: hood spear, VW crest, side belt molding, door handles, round wing mirrors
        c.addChrome(MeshBuilder.createBox(0.026f, 0.018f, 0.76f), CHROME, ty = 0.80f, tz = 1.26f, rx = 0.29f)
        c.addChrome(MeshBuilder.createCylinder(0.056f, 0.056f, 0.018f, 16), CHROME, ty = 0.695f, tz = 1.56f, rx = 0.44f)
        c.addTrim(MeshBuilder.createCylinder(0.044f, 0.044f, 0.020f, 14), DARK_TRIM, ty = 0.695f, tz = 1.56f, rx = 0.44f)
        c.addChrome(MeshBuilder.createBox(0.036f, 0.062f, 0.072f), CHROME, ty = 0.575f, tz = 1.74f, rx = 0.48f)

        // Windshield wipers tucked cleanly at cowl base
        for (wx in floatArrayOf(-0.20f, 0.16f)) {
            c.addTrim(MeshBuilder.createBox(0.26f, 0.014f, 0.018f), DARK_TRIM, tx = wx, ty = 0.945f, tz = 0.585f, rz = 0.12f)
        }
        for (side in floatArrayOf(-1f, 1f)) {
            // Classic side chrome molding spear + door seams + chrome handle
            c.addChrome(MeshBuilder.createBox(0.026f, 0.022f, 1.52f), CHROME, tx = side * 0.658f, ty = 0.850f, tz = -0.06f)
            c.addChrome(MeshBuilder.createBox(0.040f, 0.028f, 0.135f), CHROME, tx = side * 0.678f, ty = 0.785f, tz = -0.14f)
            c.addTrim(MeshBuilder.createBox(0.018f, 0.46f, 0.012f), DARK_TRIM, tx = side * 0.630f, ty = 0.59f, tz = 0.44f, rz = -side * 0.11f)
            c.addTrim(MeshBuilder.createBox(0.018f, 0.46f, 0.012f), DARK_TRIM, tx = side * 0.650f, ty = 0.59f, tz = -0.28f, rz = -side * 0.11f)
            // Classic round chrome wing mirror on slim angled stalk
            c.addChrome(MeshBuilder.createCylinder(0.014f, 0.014f, 0.15f, 8), CHROME, tx = side * 0.68f, ty = 0.935f, tz = 0.42f, rz = -side * 0.72f)
            c.addChrome(MeshBuilder.createCylinder(0.066f, 0.066f, 0.040f, 14), CHROME, tx = side * 0.75f, ty = 0.985f, tz = 0.42f, rx = PI.toFloat() * 0.5f)
        }

        // 5. Rear louvered engine decklid + chrome T-handle
        for (i in 0..4) {
            val lz = -1.24f - i * 0.052f
            val ly = 1.07f - i * 0.029f
            c.addTrim(MeshBuilder.createBox(0.50f, 0.014f, 0.018f), DARK_TRIM, ty = ly, tz = lz)
        }
        c.addChrome(MeshBuilder.createBox(0.048f, 0.048f, 0.072f), CHROME, ty = 0.735f, tz = -1.78f)

        // 6. Iconic curved chrome bumpers with rubber insert strip & vertical overriders
        for (endSign in floatArrayOf(1f, -1f)) {
            val bz = endSign * 1.94f
            c.addChrome(MeshBuilder.createBox(1.48f, 0.105f, 0.076f), CHROME, ty = 0.355f, tz = bz)
            c.addTrim(MeshBuilder.createBox(1.49f, 0.030f, 0.082f), DARK_TRIM, ty = 0.355f, tz = bz)
            for (side in floatArrayOf(-1f, 1f)) {
                c.addChrome(
                    MeshBuilder.createBox(0.24f, 0.100f, 0.072f), CHROME,
                    tx = side * 0.840f, ty = 0.355f, tz = bz - endSign * 0.046f, ry = side * endSign * 0.42f
                )
                // Twin vertical chrome bumper overriders + upper guard tube matching `img_ref_fusca`
                c.addChrome(MeshBuilder.createCapsule(0.038f, 0.21f), CHROME, tx = side * 0.41f, ty = 0.415f, tz = bz + endSign * 0.022f)
                c.addChrome(MeshBuilder.createCylinder(0.018f, 0.018f, 0.17f, 8), CHROME, tx = side * 0.80f, ty = 0.445f, tz = bz - endSign * 0.008f)
            }
            c.addChrome(MeshBuilder.createCylinder(0.020f, 0.020f, 1.62f, 10), CHROME, ty = 0.525f, tz = bz + endSign * 0.022f, rz = PI.toFloat() * 0.5f)
        }

        // 7. Upright round chrome-ringed headlights, fender-top amber turn signals & oval taillights
        for (side in floatArrayOf(-1f, 1f)) {
            // Front fender "Olho de Boi" round headlight
            c.addTrim(MeshBuilder.createCylinder(0.138f, 0.138f, 0.13f, 16), DARK_TRIM, tx = side * 0.710f, ty = 0.620f, tz = 1.69f, rx = PI.toFloat() * 0.5f - 0.22f)
            c.addChrome(MeshBuilder.createCylinder(0.154f, 0.154f, 0.15f, 18), CHROME, tx = side * 0.710f, ty = 0.620f, tz = 1.68f, rx = PI.toFloat() * 0.5f - 0.22f)
            c.addHead(MeshBuilder.createCylinder(0.124f, 0.124f, 0.06f, 18), HEAD_WHITE, tx = side * 0.710f, ty = 0.630f, tz = 1.755f, rx = PI.toFloat() * 0.5f - 0.22f)
            c.addClearLens(MeshBuilder.createCylinder(0.132f, 0.132f, 0.030f, 18), 0xFFE6F3FF.toInt(), tx = side * 0.710f, ty = 0.635f, tz = 1.785f, rx = PI.toFloat() * 0.5f - 0.22f)

            // Fender-top bullet amber turn signal
            c.addChrome(MeshBuilder.createCylinder(0.042f, 0.056f, 0.13f, 10), CHROME, tx = side * 0.720f, ty = 0.870f, tz = 1.38f, rx = PI.toFloat() * 0.5f)
            c.addAmber(MeshBuilder.createSphere(0.046f, 10, 8), HEAD_AMBER, tx = side * 0.720f, ty = 0.875f, tz = 1.445f)

            // Iconic upright oval Fusca rear taillight ("Fafá") set into curved rear fender
            c.addChrome(MeshBuilder.createCapsule(0.072f, 0.092f), CHROME, tx = side * 0.718f, ty = 0.590f, tz = -1.72f)
            c.addTail(MeshBuilder.createCapsule(0.058f, 0.070f), TAIL_RED, tx = side * 0.718f, ty = 0.562f, tz = -1.748f)
            c.addAmber(MeshBuilder.createCylinder(0.048f, 0.052f, 0.042f, 12), HEAD_AMBER, tx = side * 0.718f, ty = 0.638f, tz = -1.748f, rx = PI.toFloat() * 0.5f)
            c.addClearLens(MeshBuilder.createCapsule(0.060f, 0.076f), 0xFFFFEEEE.toInt(), tx = side * 0.718f, ty = 0.592f, tz = -1.770f)
        }

        // 8. Twin chrome pea-shooter exhaust pipes + rear plate
        for (side in floatArrayOf(-1f, 1f)) {
            c.addChrome(MeshBuilder.createCylinder(0.036f, 0.036f, 0.24f, 12), CHROME, tx = side * 0.30f, ty = 0.255f, tz = -1.92f, rx = PI.toFloat() * 0.5f)
            c.addTrim(MeshBuilder.createCylinder(0.022f, 0.022f, 0.25f, 10), WELL_DARK, tx = side * 0.30f, ty = 0.255f, tz = -1.925f, rx = PI.toFloat() * 0.5f)
        }
        val rearPlate = MeshBuilder.transformMesh(MeshBuilder.createPlaneXY(0.38f, 0.12f), ty = 0.635f, tz = -1.825f, ry = PI.toFloat(), rx = -0.32f)
        extraDecals.add(5 to rearPlate)

        return CarBlueprint(
            style = CarBodyStyle.BEETLE,
            wheelStyle = WheelStyle.BABY_MOON,
            wheelRadius = WHEEL_RADIUS,
            wheelWidth = WHEEL_WIDTH,
            wheelTrackX = WHEEL_TRACK_X,
            frontAxleZ = FRONT_AXLE_Z,
            rearAxleZ = REAR_AXLE_Z,
            roofY = 1.49f,
            hoodY = 0.94f,
            lengthZ = 3.86f
        )
    }

    private fun addDomedCabin(c: CarMeshCollector, bodyCol: Int) {
        // Solid dark opaque inner core box so zero gaps can ever peek through smoked glass
        c.addTrim(MeshBuilder.createBox(0.84f, 0.40f, 0.92f), WELL_DARK, ty = 1.12f, tz = -0.22f)

        CabinBuilder.assembleCabin(
            CabinSpec(
                zFrontBot = 0.58f, yFrontBot = 0.920f, wFrontBot = 0.586f,
                zFrontTop = 0.30f, yFrontTop = 1.380f, wFrontTop = 0.482f,
                zRearBot = -1.10f, yRearBot = 1.010f, wRearBot = 0.570f,
                zRearTop = -0.76f, yRearTop = 1.360f, wRearTop = 0.476f,
                midRoofZ = -0.18f, midRoofY = 1.445f, midRoofW = 0.500f,
                midBeltZ = -0.74f, midBeltY = 0.892f, midBeltW = 0.620f,
                roofCrownY = 0.062f,
                windshieldCrownZ = 0.044f,
                rearGlassCrownZ = 0.036f,
                aPillarWidthZ = 0.046f,
                bPillarZ = -0.20f,
                bPillarWidthZ = 0.062f,
                cPillarBotWidthZ = 0.145f,
                cPillarTopWidthZ = 0.115f,
                ventPostZ = 0.16f,
                roofColor = bodyCol,
                pillarColor = bodyCol,
                bPillarColor = bodyCol,
                trimColor = DARK_TRIM,
                chromeColor = CHROME,
                glassColor = GLASS_SMOKE,
                useChromeBeltTrim = true
            ),
            c
        )
    }
}
