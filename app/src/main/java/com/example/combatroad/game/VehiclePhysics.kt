package com.example.combatroad.game

import com.example.combatroad.model.*
import kotlin.math.*
import kotlin.random.Random

data class EnvironmentForces(
    val windX: Float = 0f,
    val windZ: Float = 0f,
    val inDraft: Boolean = false,
    val trackGripMult: Float = 1f,
    val weatherGripMult: Float = 1f,
    val terrainSpeedMult: Float = 1f
)

data class StyleHandlingProfile(
    val steerMult: Float,
    val gripMult: Float,
    val yawStiffness: Float,
    val rearSlipBias: Float,
    val shoulderPenalty: Float,
    val rollScale: Float,
    val highSpeedDownforce: Float
)

data class StepPhysicsResult(
    val wallImpact: Float = 0f,
    val pillarImpact: Float = 0f,
    val pillarGrazing: Boolean = false,
    val pillarContactX: Float = 0f,
    val pillarContactZ: Float = 0f,
    val obstacleImpact: Float = 0f,
    val obstacleKind: RoadsideObstacleKind? = null,
    val onCurb: Boolean = false,
    val surfaceType: SurfaceType = SurfaceType.ASPHALT,
    val rolloverTriggered: Boolean = false,
    val rolloverBounce: Boolean = false,
    val slipSpeed: Float = 0f,
    val loopFell: Boolean = false,
    val loopRespawned: Boolean = false,
    val landedImpactStrength: Float = 0f,
    val brokenObstacleHits: List<Int> = emptyList(),
    val brokenSignHits: List<Int> = emptyList()
)

data class SnowballMeltVisualState(
    val isWarning: Boolean,
    val blinkVisible: Boolean,
    val blinkPulse: Float,
    val meltRatio: Float,
    val snowScaleXZ: Float,
    val snowScaleY: Float,
    val iceSinkY: Float,
    val puddleScale: Float,
    val puddleOpacity: Float
)

data class DamageApplyResult(
    val blockedByShield: Boolean,
    val wrecked: Boolean,
    val damageApplied: Int
)

data class PairCollisionResult(
    val collided: Boolean = false,
    val impactSpeed: Float = 0f,
    val rearEndedId: String? = null,
    val attackerId: String? = null,
    val contactX: Float = 0f,
    val contactZ: Float = 0f,
    val rolloverId: String? = null,
    val rolloverAttackerIsA: Boolean = false
)

data class InterpolatedTrackPose(
    val index: Int,
    val progress: Float,
    val x: Float,
    val y: Float,
    val z: Float,
    val tx: Float,
    val ty: Float,
    val tz: Float,
    val rx: Float,
    val ry: Float,
    val rz: Float,
    val ux: Float,
    val uy: Float,
    val uz: Float,
    val inLoop: Boolean
)

data class TrafficRacerCollisionResult(
    val collided: Boolean = false,
    val relSpeed: Float = 0f,
    val trafficWrecked: Boolean = false,
    val contactX: Float = 0f,
    val contactZ: Float = 0f
)

data class PoliceBoostStepResult(
    val triggered: Boolean = false,
    val ended: Boolean = false
)

data class AnimalCrossingPlan(
    val crossWindowSec: Float,
    val leadMeters: Float,
    val startLat: Float,
    val interceptLat: Float,
    val crossingSpeed: Float
)

data class ShuntSpeedProfile(
    val initialSpeed: Float,
    val targetSpeed: Float
)

object VehiclePhysics {

    const val REDLINE_START_RPM = 0.84f
    const val SPEED_UNITS_TO_KMH = 3.45f
    /** Displayed speedometer scale reduced by 20% relative to raw physics units. */
    const val DISPLAY_SPEED_UNITS_TO_KMH = SPEED_UNITS_TO_KMH * 0.80f
    const val SHUNT_MIN_INITIAL_KMH = 80f
    const val SHUNT_LAUNCH_BONUS_KMH = 5f
    const val SHUNT_TARGET_BONUS_KMH = 50f
    const val SHUNT_MAX_LIFE_SEC = 30.0f
    const val SHUNT_PROGRESSIVE_ACCEL_UNITS = 7.8f
    const val BOLT_RACER_DAMAGE = 17
    const val BOLT_TRAFFIC_DAMAGE = 28

    const val SNOWBALL_EXPIRY_SEC = 15.0f
    const val SNOWBALL_HAZARD_LIFE_SEC = 7.0f
    const val SNOWBALL_MELT_WARN_SEC = 2.0f
    const val POLICE_BOOST_COOLDOWN_SEC = 10.0f

    private const val BEETLE_OD_INITIAL_DELAY_SEC = 20.0f
    private const val BEETLE_OD_MAX_BONUS_KMH = 55

    private val policeBoostActiveElapsed = mutableMapOf<String, Float>()

    fun getHandlingStyle(bodyStyle: CarBodyStyle): HandlingStyle {
        val prof = STYLE_HANDLING_PROFILE[bodyStyle] ?: return HandlingStyle.BALANCED
        return when {
            prof.rearSlipBias <= 0.80f -> HandlingStyle.DRIFT
            prof.gripMult >= 1.05f && prof.rearSlipBias >= 0.92f -> HandlingStyle.GRIP
            else -> HandlingStyle.BALANCED
        }
    }

    fun getGroundClearance(bodyStyle: CarBodyStyle): GroundClearance = when (bodyStyle) {
        CarBodyStyle.OFFROAD, CarBodyStyle.PICKUP, CarBodyStyle.SUV,
        CarBodyStyle.RALLY, CarBodyStyle.CROSSFOX, CarBodyStyle.TORO,
        CarBodyStyle.RANGER_POLICE -> GroundClearance.OFFROAD
        CarBodyStyle.LOWRIDER, CarBodyStyle.HYPER, CarBodyStyle.OPENWHEEL,
        CarBodyStyle.TRACKCAR, CarBodyStyle.WINGCAR, CarBodyStyle.FORDGT,
        CarBodyStyle.AGERAR, CarBodyStyle.FUTURE, CarBodyStyle.SPORT,
        CarBodyStyle.GT, CarBodyStyle.NSX, CarBodyStyle.TOURING,
        CarBodyStyle.TESTAROSSA_SPIDER -> GroundClearance.LOW
        else -> GroundClearance.NORMAL
    }

    private val STYLE_DEFAULT_GEARS = mapOf(
        CarBodyStyle.FUTURE to 1,
        CarBodyStyle.BEETLE to 4, CarBodyStyle.KOMBI to 4, CarBodyStyle.LOWRIDER to 4,
        CarBodyStyle.RAT to 4, CarBodyStyle.MUSTANG60 to 4, CarBodyStyle.CAMARORAT to 4,
        CarBodyStyle.MUSCLE to 4, CarBodyStyle.BRASILIA to 4, CarBodyStyle.VARIANT to 4,
        CarBodyStyle.CHEVETTE to 4, CarBodyStyle.FIAT147 to 4, CarBodyStyle.CORCEL to 4,
        CarBodyStyle.VOYAGE to 4,
        CarBodyStyle.UNO to 5, CarBodyStyle.CROSSFOX to 5, CarBodyStyle.ASTRA20 to 5,
        CarBodyStyle.POPULAR to 5, CarBodyStyle.GOL99 to 5, CarBodyStyle.ASTRAGT to 5,
        CarBodyStyle.GOLGL to 5, CarBodyStyle.BMWE30 to 5, CarBodyStyle.NSX to 5,
        CarBodyStyle.SPORT to 5, CarBodyStyle.TESTAROSSA_SPIDER to 5, CarBodyStyle.ELBA to 5, CarBodyStyle.KA_BARATINHA to 5,
        CarBodyStyle.HATCH_BR to 5, CarBodyStyle.SEDAN_BR to 5, CarBodyStyle.GOL_QUADRADO_BR to 5,
        CarBodyStyle.CORSA_WIND to 5, CarBodyStyle.PALIO_BR to 5, CarBodyStyle.FIESTA_CHORAO to 5,
        CarBodyStyle.CLIO_BR to 5, CarBodyStyle.PEUGEOT_206 to 5, CarBodyStyle.CELTA_BR to 5,
        CarBodyStyle.PUNTO_BR to 5, CarBodyStyle.PREMIO_BR to 5, CarBodyStyle.SAVEIRO_PAREDAO to 5,
        CarBodyStyle.OMEGA_V6 to 5,
        CarBodyStyle.TORO to 6, CarBodyStyle.OFFROAD to 6, CarBodyStyle.PICKUP to 6,
        CarBodyStyle.AUDITTS to 6, CarBodyStyle.RALLY to 6, CarBodyStyle.DRIFT to 6,
        CarBodyStyle.TOURING to 6, CarBodyStyle.FORDGT to 6, CarBodyStyle.RANGER_POLICE to 6,
        CarBodyStyle.GT to 7, CarBodyStyle.HYPER to 7, CarBodyStyle.TRACKCAR to 7,
        CarBodyStyle.AGERAR to 7,
        CarBodyStyle.SUV to 8, CarBodyStyle.WAGON to 8, CarBodyStyle.OPENWHEEL to 8,
        CarBodyStyle.WINGCAR to 9
    )

    private val STYLE_BASE_MASS = mapOf(
        CarBodyStyle.POPULAR to 1020f, CarBodyStyle.RAT to 1320f, CarBodyStyle.LOWRIDER to 1580f,
        CarBodyStyle.UNO to 830f, CarBodyStyle.BEETLE to 840f, CarBodyStyle.MUSCLE to 1620f,
        CarBodyStyle.PICKUP to 2450f, CarBodyStyle.SUV to 2180f, CarBodyStyle.WAGON to 1760f,
        CarBodyStyle.OFFROAD to 2050f, CarBodyStyle.GT to 1380f, CarBodyStyle.RALLY to 1310f,
        CarBodyStyle.SPORT to 1220f, CarBodyStyle.TESTAROSSA_SPIDER to 1500f, CarBodyStyle.DRIFT to 1460f, CarBodyStyle.TOURING to 1180f,
        CarBodyStyle.HYPER to 880f, CarBodyStyle.OPENWHEEL to 760f, CarBodyStyle.FUTURE to 2160f,
        CarBodyStyle.TRACKCAR to 1030f, CarBodyStyle.WINGCAR to 1340f, CarBodyStyle.KOMBI to 1220f,
        CarBodyStyle.GOL99 to 940f, CarBodyStyle.GOLGL to 960f, CarBodyStyle.CROSSFOX to 1120f,
        CarBodyStyle.ASTRAGT to 1150f, CarBodyStyle.ASTRA20 to 1180f, CarBodyStyle.TORO to 1700f,
        CarBodyStyle.MUSTANG60 to 1390f, CarBodyStyle.CAMARORAT to 1480f, CarBodyStyle.AUDITTS to 1380f,
        CarBodyStyle.BMWE30 to 1190f, CarBodyStyle.NSX to 1350f, CarBodyStyle.FORDGT to 1390f,
        CarBodyStyle.AGERAR to 1360f, CarBodyStyle.BRASILIA to 910f, CarBodyStyle.VARIANT to 960f,
        CarBodyStyle.CHEVETTE to 920f, CarBodyStyle.FIAT147 to 810f, CarBodyStyle.CORCEL to 980f,
        CarBodyStyle.VOYAGE to 950f, CarBodyStyle.ELBA to 940f, CarBodyStyle.KA_BARATINHA to 870f,
        CarBodyStyle.HATCH_BR to 945f, CarBodyStyle.SEDAN_BR to 990f, CarBodyStyle.GOL_QUADRADO_BR to 920f,
        CarBodyStyle.CORSA_WIND to 915f, CarBodyStyle.PALIO_BR to 950f, CarBodyStyle.FIESTA_CHORAO to 955f,
        CarBodyStyle.CLIO_BR to 910f, CarBodyStyle.PEUGEOT_206 to 960f, CarBodyStyle.CELTA_BR to 845f,
        CarBodyStyle.PUNTO_BR to 1020f, CarBodyStyle.PREMIO_BR to 940f,
        CarBodyStyle.SAVEIRO_PAREDAO to 1220f, CarBodyStyle.RANGER_POLICE to 1760f,
        CarBodyStyle.OMEGA_V6 to 1460f
    )

    private val STYLE_TORQUE_BIAS = mapOf(
        CarBodyStyle.POPULAR to 0.96f, CarBodyStyle.RAT to 1.12f, CarBodyStyle.LOWRIDER to 1.06f,
        CarBodyStyle.UNO to 0.84f, CarBodyStyle.BEETLE to 0.75f, CarBodyStyle.MUSCLE to 1.32f,
        CarBodyStyle.PICKUP to 1.38f, CarBodyStyle.SUV to 1.28f, CarBodyStyle.WAGON to 1.24f,
        CarBodyStyle.OFFROAD to 1.28f, CarBodyStyle.GT to 1.15f, CarBodyStyle.RALLY to 1.18f,
        CarBodyStyle.SPORT to 1.19f, CarBodyStyle.TESTAROSSA_SPIDER to 1.14f, CarBodyStyle.DRIFT to 1.18f, CarBodyStyle.TOURING to 1.16f,
        CarBodyStyle.HYPER to 1.26f, CarBodyStyle.OPENWHEEL to 1.04f, CarBodyStyle.FUTURE to 2.04f,
        CarBodyStyle.TRACKCAR to 1.2f, CarBodyStyle.WINGCAR to 1.28f, CarBodyStyle.KOMBI to 1.03f,
        CarBodyStyle.GOL99 to 1.02f, CarBodyStyle.GOLGL to 1.04f, CarBodyStyle.CROSSFOX to 0.99f,
        CarBodyStyle.ASTRAGT to 1.1f, CarBodyStyle.ASTRA20 to 1.08f, CarBodyStyle.TORO to 1.18f,
        CarBodyStyle.MUSTANG60 to 1.26f, CarBodyStyle.CAMARORAT to 1.34f, CarBodyStyle.AUDITTS to 1.16f,
        CarBodyStyle.BMWE30 to 1.08f, CarBodyStyle.NSX to 1.14f, CarBodyStyle.FORDGT to 1.3f,
        CarBodyStyle.AGERAR to 1.34f, CarBodyStyle.BRASILIA to 1.0f, CarBodyStyle.VARIANT to 1.0f,
        CarBodyStyle.CHEVETTE to 1.03f, CarBodyStyle.FIAT147 to 1.0f, CarBodyStyle.CORCEL to 1.0f,
        CarBodyStyle.VOYAGE to 1.02f, CarBodyStyle.ELBA to 0.99f, CarBodyStyle.KA_BARATINHA to 1.01f,
        CarBodyStyle.HATCH_BR to 1.01f, CarBodyStyle.SEDAN_BR to 1.02f, CarBodyStyle.GOL_QUADRADO_BR to 1.02f,
        CarBodyStyle.CORSA_WIND to 1.0f, CarBodyStyle.PALIO_BR to 1.01f, CarBodyStyle.FIESTA_CHORAO to 1.0f,
        CarBodyStyle.CLIO_BR to 1.02f, CarBodyStyle.PEUGEOT_206 to 1.04f, CarBodyStyle.CELTA_BR to 1.01f,
        CarBodyStyle.PUNTO_BR to 1.04f, CarBodyStyle.PREMIO_BR to 1.0f,
        CarBodyStyle.SAVEIRO_PAREDAO to 1.04f, CarBodyStyle.RANGER_POLICE to 1.16f,
        CarBodyStyle.OMEGA_V6 to 1.18f
    )

    private val STYLE_DRAG_AREA = mapOf(
        CarBodyStyle.POPULAR to 1.0f, CarBodyStyle.RAT to 1.06f, CarBodyStyle.LOWRIDER to 1.01f,
        CarBodyStyle.UNO to 0.96f, CarBodyStyle.BEETLE to 0.99f, CarBodyStyle.MUSCLE to 1.03f,
        CarBodyStyle.PICKUP to 1.08f, CarBodyStyle.SUV to 1.06f, CarBodyStyle.WAGON to 1.0f,
        CarBodyStyle.OFFROAD to 1.08f, CarBodyStyle.GT to 0.94f, CarBodyStyle.RALLY to 0.99f,
        CarBodyStyle.SPORT to 0.92f, CarBodyStyle.TESTAROSSA_SPIDER to 0.95f, CarBodyStyle.DRIFT to 0.96f, CarBodyStyle.TOURING to 0.94f,
        CarBodyStyle.HYPER to 0.9f, CarBodyStyle.OPENWHEEL to 0.92f, CarBodyStyle.FUTURE to 0.89f,
        CarBodyStyle.TRACKCAR to 0.91f, CarBodyStyle.WINGCAR to 0.86f, CarBodyStyle.KOMBI to 1.03f,
        CarBodyStyle.GOL99 to 0.98f, CarBodyStyle.GOLGL to 1.0f, CarBodyStyle.CROSSFOX to 1.04f,
        CarBodyStyle.ASTRAGT to 0.96f, CarBodyStyle.ASTRA20 to 0.98f, CarBodyStyle.TORO to 1.06f,
        CarBodyStyle.MUSTANG60 to 1.01f, CarBodyStyle.CAMARORAT to 1.05f, CarBodyStyle.AUDITTS to 0.93f,
        CarBodyStyle.BMWE30 to 0.97f, CarBodyStyle.NSX to 0.91f, CarBodyStyle.FORDGT to 0.86f,
        CarBodyStyle.AGERAR to 0.88f, CarBodyStyle.BRASILIA to 0.99f, CarBodyStyle.VARIANT to 1.01f,
        CarBodyStyle.CHEVETTE to 0.98f, CarBodyStyle.FIAT147 to 0.97f, CarBodyStyle.CORCEL to 1.0f,
        CarBodyStyle.VOYAGE to 0.98f, CarBodyStyle.ELBA to 1.01f, CarBodyStyle.KA_BARATINHA to 0.96f,
        CarBodyStyle.HATCH_BR to 0.97f, CarBodyStyle.SEDAN_BR to 0.97f, CarBodyStyle.GOL_QUADRADO_BR to 0.99f,
        CarBodyStyle.CORSA_WIND to 0.95f, CarBodyStyle.PALIO_BR to 0.97f, CarBodyStyle.FIESTA_CHORAO to 0.96f,
        CarBodyStyle.CLIO_BR to 0.96f, CarBodyStyle.PEUGEOT_206 to 0.94f, CarBodyStyle.CELTA_BR to 0.95f,
        CarBodyStyle.PUNTO_BR to 0.95f, CarBodyStyle.PREMIO_BR to 0.98f,
        CarBodyStyle.SAVEIRO_PAREDAO to 1.05f, CarBodyStyle.RANGER_POLICE to 1.07f,
        CarBodyStyle.OMEGA_V6 to 0.90f
    )

    private val STYLE_HANDLING_PROFILE = mapOf(
        CarBodyStyle.POPULAR to StyleHandlingProfile(1.08f, 1.07f, 13.4f, 1.04f, 0.98f, 0.030f, 0.04f),
        CarBodyStyle.RAT to StyleHandlingProfile(1.02f, 0.70f, 9.8f, 0.62f, 0.88f, 0.038f, 0.0f),
        CarBodyStyle.LOWRIDER to StyleHandlingProfile(0.99f, 0.70f, 9.2f, 0.64f, 1.06f, 0.044f, 0.02f),
        CarBodyStyle.UNO to StyleHandlingProfile(1.09f, 0.72f, 10.8f, 0.72f, 0.62f, 0.041f, 0.01f),
        CarBodyStyle.BEETLE to StyleHandlingProfile(1.11f, 0.74f, 11.4f, 0.70f, 0.60f, 0.038f, 0.03f),
        CarBodyStyle.MUSCLE to StyleHandlingProfile(1.04f, 0.66f, 9.6f, 0.54f, 0.98f, 0.040f, 0.04f),
        CarBodyStyle.PICKUP to StyleHandlingProfile(0.91f, 0.91f, 9.4f, 0.86f, 0.32f, 0.042f, 0.02f),
        CarBodyStyle.SUV to StyleHandlingProfile(0.93f, 0.93f, 9.8f, 0.95f, 0.36f, 0.04f, 0.04f),
        CarBodyStyle.WAGON to StyleHandlingProfile(1.0f, 1.01f, 12.0f, 0.96f, 0.82f, 0.032f, 0.08f),
        CarBodyStyle.OFFROAD to StyleHandlingProfile(0.99f, 0.96f, 11.4f, 0.86f, 0.18f, 0.042f, 0.02f),
        CarBodyStyle.GT to StyleHandlingProfile(1.07f, 1.09f, 14.2f, 0.94f, 1.08f, 0.026f, 0.16f),
        CarBodyStyle.RALLY to StyleHandlingProfile(1.15f, 0.80f, 14.0f, 0.70f, 0.24f, 0.034f, 0.11f),
        CarBodyStyle.SPORT to StyleHandlingProfile(1.07f, 1.06f, 14.4f, 0.88f, 1.14f, 0.025f, 0.16f),
        CarBodyStyle.TESTAROSSA_SPIDER to StyleHandlingProfile(1.04f, 1.01f, 13.8f, 0.85f, 1.08f, 0.028f, 0.14f),
        CarBodyStyle.DRIFT to StyleHandlingProfile(1.20f, 0.72f, 13.4f, 0.56f, 1.02f, 0.033f, 0.11f),
        CarBodyStyle.TOURING to StyleHandlingProfile(1.11f, 1.14f, 15.8f, 1.02f, 1.06f, 0.024f, 0.22f),
        CarBodyStyle.HYPER to StyleHandlingProfile(1.12f, 1.18f, 16.4f, 1.03f, 1.32f, 0.02f, 0.27f),
        CarBodyStyle.OPENWHEEL to StyleHandlingProfile(1.24f, 1.3f, 18.8f, 1.12f, 1.52f, 0.016f, 0.34f),
        CarBodyStyle.FUTURE to StyleHandlingProfile(1.14f, 1.14f, 16.4f, 0.98f, 1.24f, 0.022f, 0.22f),
        CarBodyStyle.TRACKCAR to StyleHandlingProfile(1.19f, 1.26f, 17.8f, 1.05f, 1.40f, 0.018f, 0.32f),
        CarBodyStyle.WINGCAR to StyleHandlingProfile(1.07f, 1.24f, 16.8f, 1.06f, 1.32f, 0.02f, 0.33f),
        CarBodyStyle.KOMBI to StyleHandlingProfile(1.0f, 0.97f, 11.6f, 0.86f, 0.56f, 0.04f, 0.03f),
        CarBodyStyle.GOL99 to StyleHandlingProfile(1.10f, 1.06f, 13.6f, 1.02f, 0.84f, 0.031f, 0.05f),
        CarBodyStyle.GOLGL to StyleHandlingProfile(1.06f, 0.95f, 12.4f, 0.9f, 0.78f, 0.034f, 0.03f),
        CarBodyStyle.CROSSFOX to StyleHandlingProfile(1.02f, 0.98f, 12.2f, 0.94f, 0.28f, 0.038f, 0.03f),
        CarBodyStyle.ASTRAGT to StyleHandlingProfile(1.06f, 1.08f, 13.8f, 1.01f, 0.94f, 0.029f, 0.08f),
        CarBodyStyle.ASTRA20 to StyleHandlingProfile(1.03f, 1.02f, 13.5f, 0.96f, 0.9f, 0.03f, 0.07f),
        CarBodyStyle.TORO to StyleHandlingProfile(0.96f, 0.96f, 11.0f, 0.96f, 0.28f, 0.038f, 0.03f),
        CarBodyStyle.MUSTANG60 to StyleHandlingProfile(1.07f, 0.68f, 10.2f, 0.56f, 0.94f, 0.039f, 0.04f),
        CarBodyStyle.CAMARORAT to StyleHandlingProfile(1.05f, 0.62f, 9.2f, 0.48f, 0.92f, 0.042f, 0.02f),
        CarBodyStyle.AUDITTS to StyleHandlingProfile(1.12f, 1.12f, 15.2f, 1.06f, 0.86f, 0.026f, 0.14f),
        CarBodyStyle.BMWE30 to StyleHandlingProfile(1.12f, 1.08f, 15.1f, 0.96f, 0.96f, 0.027f, 0.12f),
        CarBodyStyle.NSX to StyleHandlingProfile(1.11f, 1.13f, 15.6f, 0.92f, 1.08f, 0.024f, 0.18f),
        CarBodyStyle.FORDGT to StyleHandlingProfile(1.12f, 1.19f, 16.4f, 0.96f, 1.18f, 0.021f, 0.28f),
        CarBodyStyle.AGERAR to StyleHandlingProfile(1.14f, 1.19f, 16.5f, 0.9f, 1.24f, 0.02f, 0.26f),
        CarBodyStyle.BRASILIA to StyleHandlingProfile(1.11f, 0.74f, 11.6f, 0.68f, 0.62f, 0.040f, 0.03f),
        CarBodyStyle.VARIANT to StyleHandlingProfile(1.07f, 0.76f, 11.2f, 0.72f, 0.64f, 0.040f, 0.04f),
        CarBodyStyle.CHEVETTE to StyleHandlingProfile(1.17f, 0.72f, 12.2f, 0.64f, 0.8f, 0.036f, 0.04f),
        CarBodyStyle.FIAT147 to StyleHandlingProfile(1.15f, 0.76f, 12.6f, 0.72f, 0.66f, 0.039f, 0.02f),
        CarBodyStyle.CORCEL to StyleHandlingProfile(1.05f, 1.04f, 13.3f, 1.08f, 0.74f, 0.035f, 0.06f),
        CarBodyStyle.VOYAGE to StyleHandlingProfile(1.07f, 1.01f, 13.4f, 0.95f, 0.78f, 0.033f, 0.06f),
        CarBodyStyle.ELBA to StyleHandlingProfile(1.05f, 1.0f, 12.7f, 0.96f, 0.68f, 0.037f, 0.03f),
        CarBodyStyle.KA_BARATINHA to StyleHandlingProfile(1.18f, 1.07f, 14.8f, 1.1f, 0.82f, 0.029f, 0.04f),
        CarBodyStyle.HATCH_BR to StyleHandlingProfile(1.09f, 1.01f, 13.4f, 0.98f, 0.8f, 0.032f, 0.05f),
        CarBodyStyle.SEDAN_BR to StyleHandlingProfile(1.06f, 1.05f, 13.7f, 1.08f, 0.82f, 0.031f, 0.07f),
        CarBodyStyle.GOL_QUADRADO_BR to StyleHandlingProfile(1.09f, 1.02f, 13.5f, 0.96f, 0.74f, 0.033f, 0.05f),
        CarBodyStyle.CORSA_WIND to StyleHandlingProfile(1.11f, 1.05f, 13.8f, 1.1f, 0.82f, 0.032f, 0.04f),
        CarBodyStyle.PALIO_BR to StyleHandlingProfile(1.08f, 1.05f, 13.5f, 1.1f, 0.74f, 0.034f, 0.04f),
        CarBodyStyle.FIESTA_CHORAO to StyleHandlingProfile(1.07f, 1.04f, 13.2f, 1.11f, 0.78f, 0.034f, 0.04f),
        CarBodyStyle.CLIO_BR to StyleHandlingProfile(1.14f, 1.03f, 14.0f, 0.95f, 0.8f, 0.03f, 0.06f),
        CarBodyStyle.PEUGEOT_206 to StyleHandlingProfile(1.17f, 0.78f, 13.0f, 0.70f, 0.84f, 0.032f, 0.06f),
        CarBodyStyle.CELTA_BR to StyleHandlingProfile(1.12f, 1.01f, 13.6f, 0.97f, 0.76f, 0.032f, 0.04f),
        CarBodyStyle.PUNTO_BR to StyleHandlingProfile(1.09f, 1.08f, 14.3f, 1.12f, 0.82f, 0.027f, 0.08f),
        CarBodyStyle.PREMIO_BR to StyleHandlingProfile(1.05f, 1.01f, 13.3f, 0.98f, 0.76f, 0.034f, 0.05f),
        CarBodyStyle.SAVEIRO_PAREDAO to StyleHandlingProfile(1.08f, 0.75f, 11.8f, 0.68f, 0.5f, 0.035f, 0.05f),
        CarBodyStyle.RANGER_POLICE to StyleHandlingProfile(1.03f, 1.02f, 12.4f, 0.94f, 0.35f, 0.036f, 0.06f),
        CarBodyStyle.OMEGA_V6 to StyleHandlingProfile(1.09f, 0.88f, 13.6f, 0.82f, 0.96f, 0.030f, 0.09f)
    )

    fun getCarGearCount(car: CarSpec): Int = car.gearCount?.coerceAtLeast(1) ?: (STYLE_DEFAULT_GEARS[car.bodyStyle] ?: 6)

    fun getStyleHandlingProfile(bodyStyle: CarBodyStyle): StyleHandlingProfile =
        STYLE_HANDLING_PROFILE[bodyStyle] ?: STYLE_HANDLING_PROFILE.getValue(CarBodyStyle.GT)

    fun computeGearRedlineBounds(gearCount: Int, dragArea: Float): FloatArray {
        val gears = max(1, gearCount)
        val soloCruiseRatio = (0.835f / max(0.65f, dragArea).pow(0.28f)).coerceIn(0.74f, 0.91f)
        if (gears == 1) return floatArrayOf(soloCruiseRatio * 1.12f)
        val lastShift = soloCruiseRatio * 0.78f
        val topRedline = soloCruiseRatio * 1.11f
        if (gears == 2) return floatArrayOf(lastShift, topRedline)

        val firstFrac = when {
            gears <= 4 -> 0.27f
            gears <= 5 -> 0.23f
            gears <= 6 -> 0.21f
            gears <= 7 -> 0.19f
            gears <= 8 -> 0.175f
            else -> 0.16f
        }
        val firstShift = lastShift * firstFrac
        val bounds = FloatArray(gears)
        for (i in 0 until gears - 1) {
            val t = i.toFloat() / (gears - 2)
            bounds[i] = firstShift + (lastShift - firstShift) * t.pow(1.12f)
        }
        bounds[gears - 1] = topRedline
        return bounds
    }

    fun normalizeSpecForRaceClass(spec: CarSpec, raceCategory: CarCategoryId): CarSpec {
        if (spec.category == raceCategory) return spec
        val (spdMin, spdMax, accMin, accMax) = when (raceCategory) {
            CarCategoryId.D -> intArrayOf(49, 54, 40, 53)
            CarCategoryId.C -> intArrayOf(58, 64, 58, 68)
            CarCategoryId.B -> intArrayOf(75, 82, 77, 86)
            CarCategoryId.A -> intArrayOf(92, 100, 92, 100)
            CarCategoryId.BRAZUKA -> intArrayOf(46, 53, 40, 52)
        }.let { Quad(it[0], it[1], it[2], it[3]) }
        val spdNorm = ((spec.stats.speed - 49f) / 51f).coerceIn(0f, 1f)
        val accNorm = ((spec.stats.acceleration - 39f) / 61f).coerceIn(0f, 1f)
        return spec.copy(
            stats = spec.stats.copy(
                speed = (spdMin + spdNorm * (spdMax - spdMin)).roundToInt(),
                acceleration = (accMin + accNorm * (accMax - accMin)).roundToInt()
            )
        )
    }

    private data class Quad(val a: Int, val b: Int, val c: Int, val d: Int)

    fun computeVehicleMetrics(
        stats: CarStats,
        bodyStyle: CarBodyStyle = CarBodyStyle.GT,
        engineTorqueMult: Float = 1f
    ): PhysicsMetrics {
        val maxSpeedUnits = 34.5f + (stats.speed / 100f) * 82.5f
        val massKg = ((STYLE_BASE_MASS[bodyStyle] ?: 1300f) + stats.armor * 1.4f).roundToInt().toFloat()
        val peakTorqueNm = ((150f + (stats.acceleration / 100f).pow(1.35f) * 650f) *
            (STYLE_TORQUE_BIAS[bodyStyle] ?: 1.1f) * engineTorqueMult).roundToInt().toFloat()
        val powerToWeight = (peakTorqueNm / massKg) * 100f
        val accelUnits = 3.0f + (stats.acceleration / 100f).pow(1.5f) * 12.8f + min(6.5f, powerToWeight * 0.055f)
        val profile = getStyleHandlingProfile(bodyStyle)
        val massNorm = ((massKg - 1100f) / 800f).coerceIn(-0.3f, 1.2f)
        val steerRate = (1.10f + (stats.handling / 100f) * 0.42f - massNorm * 0.08f) * profile.steerMult
        val grip = (4.6f + (stats.handling / 100f) * 3.8f - massNorm * 0.35f) * profile.gripMult
        val yawStiffness = (profile.yawStiffness - massNorm * 1.4f).coerceAtLeast(3.2f)
        val maxHp = (90f + (stats.armor / 100f) * 75f).roundToInt().toFloat()
        val dragArea = STYLE_DRAG_AREA[bodyStyle] ?: 1.0f
        val dragFactor = ((accelUnits * 0.56f) / (maxSpeedUnits * maxSpeedUnits)) * dragArea
        val zeroToHundredSec = (12.8f - max(0.5f, accelUnits - 3.2f).pow(0.78f) * 1.12f).coerceIn(1.8f, 12.8f)

        return PhysicsMetrics(
            maxSpeedUnits = maxSpeedUnits,
            accelUnits = accelUnits,
            steerRate = steerRate,
            grip = grip,
            maxHp = maxHp,
            massKg = massKg,
            peakTorqueNm = peakTorqueNm,
            zeroToHundredSec = ((zeroToHundredSec * 10f).roundToInt() / 10f),
            yawStiffness = yawStiffness,
            dragFactor = dragFactor,
            dragArea = dragArea
        )
    }

    fun computeBeetleOverdriveBonusKmh(cleanRunTime: Float): Int {
        if (!cleanRunTime.isFinite() || cleanRunTime <= BEETLE_OD_INITIAL_DELAY_SEC) return 0
        var remaining = cleanRunTime - BEETLE_OD_INITIAL_DELAY_SEC
        var bonus = 0
        while (bonus < BEETLE_OD_MAX_BONUS_KMH) {
            val stepCostSec = 8.5f + bonus * 0.4f
            if (remaining < stepCostSec) break
            remaining -= stepCostSec
            bonus++
        }
        return bonus
    }

    fun isBumblebeeVictoryRun(racer: RacerState, hasBumblebeeRig: Boolean): Boolean =
        hasBumblebeeRig && racer.finished && racer.rank == 1 && !racer.loopFalling &&
            racer.wreckTimer <= 0f && racer.rolloverTimer <= 0f

    private fun torqueCurveMultiplier(rpmNorm: Float, bodyStyle: CarBodyStyle): Float = when (bodyStyle) {
        CarBodyStyle.MUSCLE, CarBodyStyle.PICKUP, CarBodyStyle.SUV, CarBodyStyle.WAGON,
        CarBodyStyle.OFFROAD, CarBodyStyle.RAT, CarBodyStyle.TORO, CarBodyStyle.MUSTANG60,
        CarBodyStyle.CAMARORAT, CarBodyStyle.KOMBI, CarBodyStyle.SAVEIRO_PAREDAO,
        CarBodyStyle.RANGER_POLICE -> 0.88f + sin(min(1f, rpmNorm * 1.1f) * PI.toFloat()) * 0.34f
        CarBodyStyle.HYPER, CarBodyStyle.OPENWHEEL, CarBodyStyle.FUTURE, CarBodyStyle.TRACKCAR,
        CarBodyStyle.WINGCAR, CarBodyStyle.FORDGT, CarBodyStyle.AGERAR ->
            0.72f + rpmNorm.coerceAtLeast(0f).pow(0.7f) * 0.44f
        else -> 0.78f + sin(rpmNorm * PI.toFloat() * 0.92f) * 0.36f
    }

    fun pickWeightedPowerUpType(allowed: List<PowerUpType>, weather: WeatherType?): PowerUpType {
        if (allowed.isEmpty()) return PowerUpType.NITRO
        val pool = if (weather == WeatherType.SNOW && allowed.contains(PowerUpType.NITRO)) {
            allowed + PowerUpType.SNOWBALL
        } else allowed
        return pool[Random.nextInt(pool.size)]
    }

    private fun preventReverseOnImpact(racer: RacerState, fwdX: Float, fwdZ: Float, prevFwd: Float) {
        if (prevFwd <= 0.5f) return
        val newFwd = racer.vx * fwdX + racer.vz * fwdZ
        if (newFwd < 0f) {
            val minFwd = prevFwd * 0.14f
            val rx = -fwdZ
            val rz = fwdX
            val lat = racer.vx * rx + racer.vz * rz
            racer.vx = fwdX * minFwd + rx * lat
            racer.vz = fwdZ * minFwd + rz * lat
        }
    }

    fun triggerBump(racer: RacerState, lateralSign: Float, strength: Float = 0.7f) {
        if (racer.rolloverTimer > 0f || racer.wreckTimer > 0f) return
        val clamped = strength.coerceIn(0.25f, 1.5f)
        // Suspension roll tilt only — no vertical hops ("pulinhos") on impacts
        val s = if (lateralSign == 0f) 1f else sign(lateralSign)
        racer.bumpRollVel += s * (2.1f + clamped * 2.8f)
    }

    fun triggerPitch(racer: RacerState, pitchSign: Float, strength: Float = 0.85f) {
        if (racer.rolloverTimer > 0f || racer.wreckTimer > 0f) return
        val dir = if (pitchSign == 0f) 1f else sign(pitchSign)
        val clamped = strength.coerceIn(0.25f, 1.6f)
        racer.bumpPitchVel += dir * (2.4f + clamped * 2.6f)
        racer.bumpPitchX = (racer.bumpPitchX + dir * clamped * 0.045f).coerceIn(-0.24f, 0.28f)
    }

    fun triggerRollover(racer: RacerState, rollSign: Float, impactSpeed: Float): Boolean {
        if (racer.rolloverTimer > 0f || racer.wreckTimer > 0f) return false
        val dir = if (rollSign == 0f) (if (Random.nextFloat() < 0.5f) -1f else 1f) else sign(rollSign)
        val intensity = (impactSpeed / 32f).coerceIn(0.7f, 1.5f)
        racer.rolloverTimer = 1.25f + intensity * 0.25f
        racer.rolloverSpinZ = dir * (8.4f + intensity * 3.0f)
        racer.rolloverSpinX = 2.8f + intensity * 1.9f
        racer.verticalVel = 7.2f + intensity * 2.6f
        racer.airHeight = max(0.15f, racer.airHeight)
        racer.hopY = 0f
        racer.hopVel = 0f
        racer.bumpTiltZ = 0f
        racer.bumpRollVel = 0f
        racer.bumpPitchX = 0f
        racer.bumpPitchVel = 0f
        racer.drifting = false
        racer.boostTimer = 0f
        racer.cleanRunTime = 0f
        return true
    }

    private fun sanitizeRacerFiniteState(racer: RacerState) {
        if (!racer.x.isFinite()) racer.x = 0f
        if (!racer.y.isFinite()) racer.y = 0f
        if (!racer.z.isFinite()) racer.z = 0f
        if (!racer.vx.isFinite()) racer.vx = 0f
        if (!racer.vz.isFinite()) racer.vz = 0f
        if (!racer.heading.isFinite()) racer.heading = 0f
        if (!racer.angularVel.isFinite()) racer.angularVel = 0f
        if (!racer.steerAngle.isFinite()) racer.steerAngle = 0f
        if (!racer.airHeight.isFinite()) racer.airHeight = 0f
        if (!racer.verticalVel.isFinite()) racer.verticalVel = 0f
        if (!racer.speed.isFinite()) racer.speed = 0f
        racer.airHeight = racer.airHeight.coerceIn(0f, 22f)
        racer.verticalVel = racer.verticalVel.coerceIn(-38f, 28f)
        racer.angularVel = racer.angularVel.coerceIn(-12f, 12f)
        val spdSq = racer.vx * racer.vx + racer.vz * racer.vz
        val maxAbsSpd = 180f
        if (spdSq > maxAbsSpd * maxAbsSpd) {
            val scale = maxAbsSpd / sqrt(spdSq)
            racer.vx *= scale
            racer.vz *= scale
        }
        racer.speed = hypot(racer.vx, racer.vz)
    }

    fun applyWeaponImpactToRacer(
        racer: RacerState,
        kind: PowerUpType,
        pushDirX: Float? = null,
        pushDirZ: Float? = null,
        pushStrength: Float = 30f,
        lateralSign: Float? = null,
        impactSpeedUnits: Float = 45f
    ) {
        if (racer.wreckTimer > 0f) return
        sanitizeRacerFiniteState(racer)
        racer.cleanRunTime = 0f
        val safeLateralSign = if (lateralSign != null && lateralSign.isFinite() && lateralSign != 0f) sign(lateralSign) else (if (Random.nextFloat() < 0.5f) -1f else 1f)
        val latSign = safeLateralSign
        val safePushDirX = if (pushDirX != null && pushDirX.isFinite()) pushDirX else null
        val safePushDirZ = if (pushDirZ != null && pushDirZ.isFinite()) pushDirZ else null
        val safePushStrength = if (pushStrength.isFinite()) pushStrength.coerceIn(0f, 80f) else 30f
        val safeImpactSpd = if (impactSpeedUnits.isFinite()) impactSpeedUnits.coerceIn(0f, 160f) else 45f
        val rx = cos(racer.heading)
        val rz = -sin(racer.heading)
        val impactRatio = ((safeImpactSpd + racer.speed * 0.35f) / 68f).coerceIn(0.18f, 1.35f)

        when (kind) {
            PowerUpType.MINE -> {
                val liftVel = (3.4f + impactRatio * 7.4f).coerceIn(3.4f, 11.4f)
                racer.vx *= 0.42f; racer.vz *= 0.42f
                racer.vx += rx * latSign * (8.5f + impactRatio * 3.5f)
                racer.vz += rz * latSign * (8.5f + impactRatio * 3.5f)
                racer.angularVel += latSign * 1.55f
                racer.hitStunTimer = max(racer.hitStunTimer, 1.15f)
                racer.verticalVel = max(racer.verticalVel, liftVel)
                racer.airHeight = max(racer.airHeight, 0.22f)
                racer.fireEffectTimer = max(racer.fireEffectTimer, 1.2f)
                racer.radioactiveTimer = max(racer.radioactiveTimer, 1.3f)
                triggerBump(racer, latSign, 1.48f)
                triggerPitch(racer, -1f, 1.55f)
            }
            PowerUpType.SNOWBALL -> {
                // Soft big powder-snow impact inspired by Blur's Bolt: clean slowdown & wobble, no rock bounce
                racer.vx *= 0.62f; racer.vz *= 0.62f
                racer.angularVel += latSign * 0.22f
                racer.snowSlowTimer = max(racer.snowSlowTimer, 0.55f)
                racer.hitStunTimer = max(racer.hitStunTimer, 0.16f)
                triggerBump(racer, latSign, 0.55f)
                triggerPitch(racer, 1f, 0.45f)
            }
            PowerUpType.SHUNT -> {
                val liftVel = (2.8f + impactRatio * 7.2f).coerceIn(2.8f, 10.8f)
                racer.vx *= 0.44f; racer.vz *= 0.44f
                racer.vx += rx * latSign * (7.2f + impactRatio * 3.2f)
                racer.vz += rz * latSign * (7.2f + impactRatio * 3.2f)
                racer.angularVel += latSign * 1.22f
                racer.hitStunTimer = max(racer.hitStunTimer, 1.05f)
                racer.verticalVel = max(racer.verticalVel, liftVel)
                racer.airHeight = max(racer.airHeight, 0.16f)
                racer.fireEffectTimer = max(racer.fireEffectTimer, 1.0f)
                racer.radioactiveTimer = max(racer.radioactiveTimer, 1.1f)
                triggerBump(racer, latSign, 1.42f)
                triggerPitch(racer, 1f, 1.45f)
            }
            PowerUpType.BOLT -> {
                val scale = 2f / 3f
                val retain = 1f - (1f - 0.74f) * scale
                racer.vx *= retain; racer.vz *= retain
                racer.vx += rx * latSign * (6.4f * scale); racer.vz += rz * latSign * (6.4f * scale)
                racer.angularVel += latSign * (0.72f * scale)
                racer.hitStunTimer = max(racer.hitStunTimer, 0.45f * scale)
                triggerBump(racer, latSign, 0.82f * scale)
                triggerPitch(racer, 1f, 0.65f * scale)
            }
            PowerUpType.BARGE -> {
                val dx = safePushDirX ?: (rx * latSign)
                val dz = safePushDirZ ?: (rz * latSign)
                racer.vx *= 0.48f; racer.vz *= 0.48f
                racer.vx += dx * safePushStrength
                racer.vz += dz * safePushStrength
                racer.angularVel += latSign * 1.65f
                racer.hitStunTimer = max(racer.hitStunTimer, 1.12f)
                racer.verticalVel = max(racer.verticalVel, 5.6f)
                racer.airHeight = max(racer.airHeight, 0.18f)
                triggerBump(racer, latSign, 1.55f)
                triggerPitch(racer, -1f, 1.38f)
            }
            else -> {
                racer.vx *= 0.5f; racer.vz *= 0.5f
                val dx = safePushDirX ?: (rx * latSign)
                val dz = safePushDirZ ?: (rz * latSign)
                racer.vx += dx * safePushStrength; racer.vz += dz * safePushStrength
                racer.angularVel += latSign * 1.05f
                racer.hitStunTimer = max(racer.hitStunTimer, 0.85f)
                triggerBump(racer, latSign, 1.38f)
                triggerPitch(racer, 1f, 0.95f)
            }
        }
        sanitizeRacerFiniteState(racer)
    }

    fun applyDamageToRacer(target: RacerState, rawDamage: Float): DamageApplyResult {
        target.cleanRunTime = 0f
        if (target.wreckTimer > 0f) return DamageApplyResult(false, false, 0)
        if (target.shieldTimer > 0f) {
            target.hitFlashTimer = 0.12f
            target.shieldHitsRemaining = max(0, target.shieldHitsRemaining - 1)
            if (target.shieldHitsRemaining <= 0) {
                target.shieldTimer = 0f
            }
            return DamageApplyResult(true, false, 0)
        }
        val mitigation = 1f - (target.carSpec.stats.armor / 100f) * 0.25f
        val dmg = (rawDamage * mitigation).roundToInt()
        target.hp = max(0f, target.hp - dmg)
        target.damageTaken += dmg
        target.hitFlashTimer = 0.14f
        if (target.hp == 0f) {
            target.wreckTimer = 1.85f
            target.boostTimer = 0f
            target.verticalVel = 9.2f
            target.airHeight = 0.25f
            target.rolloverSpinZ = (if (Random.nextFloat() < 0.5f) -1f else 1f) * 11f
            target.rolloverSpinX = 5.5f
            return DamageApplyResult(false, true, dmg)
        }
        return DamageApplyResult(false, false, dmg)
    }

    fun computeEffectiveCornerGrip(
        metrics: PhysicsMetrics,
        profile: StyleHandlingProfile,
        forwardSpeed: Float,
        steerInput: Float,
        drifting: Boolean,
        surfaceGripMult: Float = 1.0f
    ): Float {
        val absSpeed = abs(forwardSpeed)
        val highSpeedFactor = ((absSpeed - 22f) / 86f).coerceIn(0f, 1.0f)
        val aeroMitigation = profile.highSpeedDownforce * 0.42f
        val speedGripMult = max(0.62f, 1f - highSpeedFactor * (0.28f - aeroMitigation))
        val steerAmt = ((abs(steerInput) - 0.14f) / 0.86f).coerceIn(0f, 1f)
        val speedSlipFactor = ((absSpeed - 18f) / 30f).coerceIn(0f, 1f)
        val isLooseRear = profile.rearSlipBias <= 0.80f
        val loadOversteer = if (steerAmt > 0f && speedSlipFactor > 0f) {
            // Blur/PGR duality: grippy cars carve cleanly; loose cars step the rear out on committed entry
            val looseTarget = if (isLooseRear) {
                (profile.rearSlipBias * 0.68f).coerceIn(0.44f, 0.64f)
            } else {
                min(1.0f, profile.rearSlipBias * 0.99f)
            }
            1f + (looseTarget - 1f) * (steerAmt * speedSlipFactor)
        } else 1.0f
        val driftGripMult = if (drifting) {
            val driftBase = if (isLooseRear) 0.50f else 0.58f
            driftBase * min(1f, profile.rearSlipBias + 0.12f)
        } else 1.0f
        return max(2.1f, metrics.grip * speedGripMult * loadOversteer * driftGripMult * surfaceGripMult)
    }

    fun sampleTrackAtArcDistance(
        track: BuiltTrack,
        arcDistance: Float,
        hintIndex: Int = 0
    ): InterpolatedTrackPose {
        val samples = track.samples
        val n = samples.size
        val totalLen = max(1f, track.totalLength)
        val clampedArc = if (track.isPointToPoint) arcDistance.coerceIn(0f, totalLen)
        else ((arcDistance % totalLen) + totalLen) % totalLen

        var idx = ((hintIndex % n) + n) % n
        if (idx >= n - 1 || samples[idx].arcLength > clampedArc) {
            var lo = 0
            var hi = n - 1
            while (lo < hi) {
                val mid = (lo + hi + 1) ushr 1
                if (samples[mid].arcLength <= clampedArc) lo = mid else hi = mid - 1
            }
            idx = lo
        } else {
            while (idx + 1 < n && samples[idx + 1].arcLength <= clampedArc) idx++
        }

        val nextIdx = if (track.isPointToPoint) min(n - 1, idx + 1) else (idx + 1) % n
        val sa = samples[idx]
        val sb = samples[nextIdx]
        val segArc = when {
            nextIdx == idx -> 1f
            nextIdx == 0 && !track.isPointToPoint -> max(0.01f, totalLen - sa.arcLength)
            else -> max(0.01f, sb.arcLength - sa.arcLength)
        }
        val alpha = if (nextIdx == idx) 0f else ((clampedArc - sa.arcLength) / segArc).coerceIn(0f, 1f)
        val inLoop = sa.inLoop || sb.inLoop
        val txRaw = sa.tx + (sb.tx - sa.tx) * alpha
        val tyRaw = sa.ty + (sb.ty - sa.ty) * alpha
        val tzRaw = sa.tz + (sb.tz - sa.tz) * alpha

        val tx: Float; val ty: Float; val tz: Float
        var ux = 0f; var uy = 1f; var uz = 0f
        val rx: Float; var ry = 0f; val rz: Float

        if (inLoop) {
            val t3Len = sqrt(txRaw * txRaw + tyRaw * tyRaw + tzRaw * tzRaw).let { if (it > 1e-4f) it else 1f }
            tx = txRaw / t3Len; ty = tyRaw / t3Len; tz = tzRaw / t3Len
            val uxRaw = sa.ux + (sb.ux - sa.ux) * alpha
            val uyRaw = sa.uy + (sb.uy - sa.uy) * alpha
            val uzRaw = sa.uz + (sb.uz - sa.uz) * alpha
            val uLen = sqrt(uxRaw * uxRaw + uyRaw * uyRaw + uzRaw * uzRaw).let { if (it > 1e-4f) it else 1f }
            ux = uxRaw / uLen; uy = uyRaw / uLen; uz = uzRaw / uLen
            val rxRaw = uy * tz - uz * ty
            val ryRaw = uz * tx - ux * tz
            val rzRaw = ux * ty - uy * tx
            val rLen = sqrt(rxRaw * rxRaw + ryRaw * ryRaw + rzRaw * rzRaw).let { if (it > 1e-4f) it else 1f }
            rx = rxRaw / rLen; ry = ryRaw / rLen; rz = rzRaw / rLen
        } else {
            val tPlanar = hypot(txRaw, tzRaw).let { if (it > 1e-4f) it else 1f }
            tx = txRaw / tPlanar; ty = tyRaw; tz = tzRaw / tPlanar
            rx = tz; rz = -tx
        }

        return InterpolatedTrackPose(
            index = idx,
            progress = clampedArc / totalLen,
            x = sa.x + (sb.x - sa.x) * alpha,
            y = sa.y + (sb.y - sa.y) * alpha,
            z = sa.z + (sb.z - sa.z) * alpha,
            tx = tx, ty = ty, tz = tz,
            rx = rx, ry = ry, rz = rz,
            ux = ux, uy = uy, uz = uz,
            inLoop = inLoop
        )
    }

    fun stepRacerPhysics(
        racer: RacerState,
        input: DriverInput,
        track: BuiltTrack,
        dt: Float,
        totalLaps: Int,
        raceTime: Float,
        env: EnvironmentForces = EnvironmentForces(),
        brokenObstacles: Set<Int> = emptySet(),
        brokenSigns: Set<Int> = emptySet()
    ): StepPhysicsResult {
        sanitizeRacerFiniteState(racer)
        val profile = getStyleHandlingProfile(racer.carSpec.bodyStyle)
        val metrics = computeVehicleMetrics(racer.carSpec.stats, racer.carSpec.bodyStyle, racer.carSpec.engineTorqueMult)
        racer.massKg = metrics.massKg

        var wallImpact = 0f
        var pillarImpact = 0f
        var pillarGrazing = false
        var pillarContactX = 0f
        var pillarContactZ = 0f
        var obstacleImpact = 0f
        var obstacleKind: RoadsideObstacleKind? = null
        var rolloverTriggered = false
        var rolloverBounce = false
        var landedImpactStrength = 0f
        var brokenObstacleHits: MutableList<Int>? = null
        var brokenSignHits: MutableList<Int>? = null

        if (racer.boostTimer > 0f) racer.boostTimer = max(0f, racer.boostTimer - dt)
        if (racer.shieldTimer > 0f) {
            racer.shieldTimer = max(0f, racer.shieldTimer - dt)
            if (racer.shieldTimer == 0f) racer.shieldHitsRemaining = 0
        }
        if (racer.snowSlowTimer > 0f) racer.snowSlowTimer = max(0f, racer.snowSlowTimer - dt)
        if (racer.hitFlashTimer > 0f) racer.hitFlashTimer = max(0f, racer.hitFlashTimer - dt)
        if (racer.fireEffectTimer > 0f) racer.fireEffectTimer = max(0f, racer.fireEffectTimer - dt)
        if (racer.radioactiveTimer > 0f) racer.radioactiveTimer = max(0f, racer.radioactiveTimer - dt)
        if (racer.hitStunTimer > 0f) {
            racer.hitStunTimer = max(0f, racer.hitStunTimer - dt)
            racer.cleanRunTime = 0f
        }
        if (racer.bumpCooldown > 0f) racer.bumpCooldown = max(0f, racer.bumpCooldown - dt)

        if (racer.hopY > 0f || racer.hopVel != 0f) {
            racer.hopVel -= 28f * dt
            racer.hopY += racer.hopVel * dt
            if (racer.hopY <= 0f) {
                racer.hopY = 0f
                racer.hopVel = 0f
            }
        }
        if (abs(racer.bumpTiltZ) > 0.001f || abs(racer.bumpRollVel) > 0.001f) {
            val springAcc = -95f * racer.bumpTiltZ - 12f * racer.bumpRollVel
            racer.bumpRollVel += springAcc * dt
            racer.bumpTiltZ = (racer.bumpTiltZ + racer.bumpRollVel * dt).coerceIn(-0.22f, 0.22f)
        } else {
            racer.bumpTiltZ = 0f; racer.bumpRollVel = 0f
        }
        if (abs(racer.bumpPitchX) > 0.001f || abs(racer.bumpPitchVel) > 0.001f) {
            val pitchAcc = -72f * racer.bumpPitchX - 10.5f * racer.bumpPitchVel
            racer.bumpPitchVel += pitchAcc * dt
            racer.bumpPitchX = (racer.bumpPitchX + racer.bumpPitchVel * dt).coerceIn(-0.24f, 0.28f)
        } else {
            racer.bumpPitchX = 0f; racer.bumpPitchVel = 0f
        }
        // Heavy damped suspension vertical compression spring for realistic ramp landings
        if (abs(racer.suspDip) > 0.001f || abs(racer.suspDipVel) > 0.001f) {
            val dipAcc = -115f * racer.suspDip - 11.5f * racer.suspDipVel
            racer.suspDipVel += dipAcc * dt
            racer.suspDip = (racer.suspDip + racer.suspDipVel * dt).coerceIn(-0.34f, 0.12f)
        } else {
            racer.suspDip = 0f; racer.suspDipVel = 0f
        }

        // Wrecked state
        if (racer.wreckTimer > 0f) {
            racer.cleanRunTime = 0f
            if (racer.isPolice && racer.hp <= 0f) {
                if (racer.wreckTimer > 0.02f) {
                    racer.wreckTimer = max(0.01f, racer.wreckTimer - dt)
                    val damp = exp(-3.6f * dt)
                    racer.vx *= damp; racer.vz *= damp
                    racer.x += racer.vx * dt; racer.z += racer.vz * dt
                    val pw = TrackMath.projectPointToTrack(track, racer.x, racer.z, racer.trackIndex)
                    racer.y = pw.nearestY; racer.trackIndex = pw.index; racer.slopeGrade = pw.ty
                    racer.speed = hypot(racer.vx, racer.vz)
                    racer.rpmRatio = max(0.15f, racer.rpmRatio - dt * 1.8f)
                    racer.verticalVel -= 24f * dt
                    racer.airHeight += racer.verticalVel * dt
                    if (racer.airHeight < 0f) {
                        racer.airHeight = 0f
                        if (racer.verticalVel < -3.5f) {
                            racer.verticalVel = -racer.verticalVel * 0.42f
                            rolloverBounce = true
                        } else racer.verticalVel = 0f
                    }
                    racer.rolloverAngleZ += racer.rolloverSpinZ * dt
                    racer.rolloverAngleX += racer.rolloverSpinX * dt
                } else {
                    racer.wreckTimer = 0.01f; racer.vx = 0f; racer.vz = 0f; racer.speed = 0f; racer.rpmRatio = 0.15f
                }
                return StepPhysicsResult(surfaceType = racer.surfaceType, rolloverBounce = rolloverBounce)
            }

            racer.wreckTimer = max(0f, racer.wreckTimer - dt)
            val damp = exp(-3.6f * dt)
            racer.vx *= damp; racer.vz *= damp
            racer.x += racer.vx * dt; racer.z += racer.vz * dt
            val pw = TrackMath.projectPointToTrack(track, racer.x, racer.z, racer.trackIndex, racer.y)
            racer.inLoop = false
            racer.y = pw.nearestY; racer.trackIndex = pw.index; racer.slopeGrade = pw.ty
            racer.speed = hypot(racer.vx, racer.vz)
            racer.rpmRatio = max(0.15f, racer.rpmRatio - dt * 1.8f)
            racer.longitudinalG *= exp(-8f * dt); racer.lateralG *= exp(-8f * dt)
            racer.verticalVel -= 24f * dt
            racer.airHeight += racer.verticalVel * dt
            if (racer.airHeight < 0f) {
                racer.airHeight = 0f
                if (racer.verticalVel < -3.5f) {
                    racer.verticalVel = -racer.verticalVel * 0.42f
                    rolloverBounce = true
                } else racer.verticalVel = 0f
            }
            racer.rolloverAngleZ += racer.rolloverSpinZ * dt
            racer.rolloverAngleX += racer.rolloverSpinX * dt

            if (racer.wreckTimer == 0f) {
                val sample = track.samples[racer.trackIndex]
                racer.x = sample.x; racer.y = sample.y; racer.z = sample.z
                racer.heading = atan2(sample.tx, sample.tz)
                racer.vx = sample.tx * 28f; racer.vz = sample.tz * 28f
                racer.angularVel = 0f
                racer.rolloverTimer = 0f; racer.rolloverAngleZ = 0f; racer.rolloverAngleX = 0f
                racer.rolloverSpinZ = 0f; racer.rolloverSpinX = 0f
                racer.airHeight = 0f; racer.verticalVel = 0f
                racer.hopY = 0f; racer.hopVel = 0f
                racer.bumpTiltZ = 0f; racer.bumpRollVel = 0f; racer.bumpPitchX = 0f; racer.bumpPitchVel = 0f
                racer.hp = racer.maxHp
                racer.hitStunTimer = 0f
                racer.shieldTimer = 2.2f
                racer.shieldHitsRemaining = max(racer.shieldHitsRemaining, 1)
            }
            return StepPhysicsResult(surfaceType = racer.surfaceType, rolloverBounce = rolloverBounce)
        }

        // Active rollover recovery
        if (racer.rolloverTimer > 0f) {
            racer.rolloverTimer = max(0f, racer.rolloverTimer - dt)
            racer.inDraft = false; racer.drifting = false
            val damp = exp(-1.15f * dt)
            racer.vx *= damp; racer.vz *= damp
            racer.x += racer.vx * dt; racer.z += racer.vz * dt
            racer.verticalVel -= 24f * dt
            racer.airHeight += racer.verticalVel * dt
            if (racer.airHeight <= 0f) {
                racer.airHeight = 0f
                if (racer.verticalVel < -3.0f && racer.rolloverTimer > 0.25f) {
                    racer.verticalVel = -racer.verticalVel * 0.45f
                    rolloverBounce = true
                } else racer.verticalVel = 0f
            }
            racer.rolloverAngleZ += racer.rolloverSpinZ * dt
            racer.rolloverAngleX += racer.rolloverSpinX * dt

            val projRoll = TrackMath.projectPointToTrack(track, racer.x, racer.z, racer.trackIndex, racer.y)
            racer.inLoop = false
            racer.y = projRoll.nearestY; racer.slopeGrade = projRoll.ty
            val barrierLimit = track.roadWidth * 0.5f + 3.25f
            if (abs(projRoll.lateralOffset) > barrierLimit) {
                val sign = sign(projRoll.lateralOffset)
                val excess = abs(projRoll.lateralOffset) - barrierLimit
                racer.x -= projRoll.rx * sign * excess
                racer.z -= projRoll.rz * sign * excess
                val vAlong = racer.vx * projRoll.tx + racer.vz * projRoll.tz
                racer.vx = projRoll.tx * vAlong * 0.92f - projRoll.rx * sign * 3.5f
                racer.vz = projRoll.tz * vAlong * 0.92f - projRoll.rz * sign * 3.5f
            }
            racer.trackIndex = projRoll.index
            racer.progress = projRoll.progress
            racer.speed = hypot(racer.vx, racer.vz)
            racer.rpmRatio = max(0.2f, racer.rpmRatio - dt * 1.4f)

            if (racer.rolloverTimer == 0f) {
                racer.rolloverAngleZ = 0f; racer.rolloverAngleX = 0f
                racer.rolloverSpinZ = 0f; racer.rolloverSpinX = 0f
                racer.airHeight = 0f; racer.verticalVel = 0f
                racer.heading = atan2(projRoll.tx, projRoll.tz)
                racer.useBasis3D = false
                racer.fwdX = sin(racer.heading); racer.fwdY = 0f; racer.fwdZ = cos(racer.heading)
                racer.upX = 0f; racer.upY = 1f; racer.upZ = 0f
                val recoverSpd = min(racer.speed * 0.85f, metrics.maxSpeedUnits * 0.52f).coerceAtLeast(20f)
                racer.vx = projRoll.tx * recoverSpd
                racer.vz = projRoll.tz * recoverSpd
                racer.angularVel = 0f
                racer.shieldTimer = max(racer.shieldTimer, 1.0f)
                racer.shieldHitsRemaining = max(racer.shieldHitsRemaining, 1)
            }
            return StepPhysicsResult(surfaceType = racer.surfaceType, rolloverBounce = rolloverBounce)
        }

        // Stationary parked police
        if (racer.isPolice && racer.policeBehavior == PoliceBehavior.PARKED && racer.hitFlashTimer <= 0f && racer.speed < 2.2f) {
            racer.vx = 0f; racer.vz = 0f; racer.speed = 0f; racer.rpmRatio = 0.18f
            return StepPhysicsResult(surfaceType = SurfaceType.SHOULDER)
        }

        val boostActive = racer.boostTimer > 0f
        racer.inDraft = env.inDraft

        // Free-fall from upside-down 360° loop ceiling + auto respawn
        if (racer.loopFalling && track.loopZones.isNotEmpty()) {
            racer.inLoop = false; racer.drifting = false
            racer.loopFallTimer += dt
            val damp = exp(-0.55f * dt)
            racer.vx *= damp; racer.vz *= damp
            racer.x += racer.vx * dt; racer.z += racer.vz * dt
            racer.verticalVel -= 26f * dt
            racer.y += racer.verticalVel * dt
            racer.rolloverAngleZ += racer.rolloverSpinZ * dt
            racer.rolloverAngleX += racer.rolloverSpinX * dt
            racer.speed = sqrt(racer.vx * racer.vx + racer.vz * racer.vz + racer.verticalVel * racer.verticalVel)
            racer.rpmRatio = max(0.18f, racer.rpmRatio - dt * 1.4f)

            val baseGroundY = racer.loopFallBaseY
            if (racer.loopFallTimer >= 0.92f || racer.y <= baseGroundY + 5.5f) {
                val fallDist = racer.loopFallStartDist
                val fallProg = fallDist / max(1f, track.totalLength)
                val lz = track.loopZones.firstOrNull { fallProg >= it.start - 0.05f && fallProg <= it.end + 0.05f }
                    ?: track.loopZones[0]
                val loopStartDist = lz.start * track.totalLength
                val loopEndDist = lz.end * track.totalLength
                val loopSpan = max(20f, loopEndDist - loopStartDist)
                val targetRespawnDist = max(
                    loopStartDist + loopSpan * 0.22f,
                    min(loopStartDist + loopSpan * 0.38f, fallDist - loopSpan * 0.14f)
                )
                val respawnPose = sampleTrackAtArcDistance(track, targetRespawnDist, racer.trackIndex)
                val launchSpd = max(58f, metrics.maxSpeedUnits * 1.14f)
                racer.loopFalling = false; racer.loopFallTimer = 0f
                racer.inLoop = true; racer.useBasis3D = true
                racer.loopDist = targetRespawnDist
                racer.loopLat = 0f; racer.loopLatSpeed = 0f; racer.loopAlongSpeed = launchSpd
                racer.boostTimer = max(racer.boostTimer, 2.35f)
                racer.shieldTimer = max(racer.shieldTimer, 2.0f)
                racer.shieldHitsRemaining = max(racer.shieldHitsRemaining, 1)
                racer.hitStunTimer = 0f; racer.rolloverTimer = 0f
                racer.rolloverAngleZ = 0f; racer.rolloverAngleX = 0f
                racer.rolloverSpinZ = 0f; racer.rolloverSpinX = 0f
                racer.airHeight = 0f; racer.verticalVel = 0f
                racer.x = respawnPose.x; racer.y = respawnPose.y; racer.z = respawnPose.z
                racer.slopeGrade = respawnPose.ty
                racer.heading = atan2(respawnPose.tx, respawnPose.tz)
                racer.fwdX = respawnPose.tx; racer.fwdY = respawnPose.ty; racer.fwdZ = respawnPose.tz
                racer.upX = respawnPose.ux; racer.upY = respawnPose.uy; racer.upZ = respawnPose.uz
                racer.vx = respawnPose.tx * launchSpd; racer.vz = respawnPose.tz * launchSpd
                racer.speed = launchSpd
                racer.trackIndex = respawnPose.index; racer.progress = respawnPose.progress
                return StepPhysicsResult(surfaceType = SurfaceType.ASPHALT, loopRespawned = true)
            }
            return StepPhysicsResult(surfaceType = SurfaceType.ASPHALT)
        }

        // 360° Vertical Loop Kinematics
        if (track.loopZones.isNotEmpty()) {
            val preLoopProj = TrackMath.projectPointToTrack(track, racer.x, racer.z, racer.trackIndex, racer.y)
            if (racer.inLoop || preLoopProj.inLoop) {
                if (!racer.inLoop) {
                    racer.inLoop = true
                    racer.useBasis3D = true
                    racer.loopDist = preLoopProj.distanceAlong
                    racer.loopLat = preLoopProj.lateralOffset
                    val entryAlong = racer.vx * preLoopProj.tx + racer.vz * preLoopProj.tz
                    val entryLat = racer.vx * preLoopProj.rx + racer.vz * preLoopProj.rz
                    racer.loopAlongSpeed = max(32f, entryAlong)
                    racer.loopLatSpeed = entryLat
                    racer.fwdX = preLoopProj.tx; racer.fwdY = preLoopProj.ty; racer.fwdZ = preLoopProj.tz
                    racer.upX = preLoopProj.ux; racer.upY = preLoopProj.uy; racer.upZ = preLoopProj.uz
                    racer.drifting = false; racer.driftTime = 0f
                    racer.airHeight = 0f; racer.verticalVel = 0f
                }

                val gearCount = getCarGearCount(racer.carSpec)
                val redlineBounds = computeGearRedlineBounds(gearCount, metrics.dragArea)
                racer.gear = racer.gear.coerceIn(1, gearCount)
                var vAlong = if (racer.loopAlongSpeed > 0f) racer.loopAlongSpeed else max(26f, racer.speed)
                val absRatio = abs(vAlong) / metrics.maxSpeedUnits
                fun gearRpmAtSpeed(gearIdx: Int, speedRatio: Float): Float {
                    val vRed = redlineBounds[(gearIdx - 1).coerceIn(0, gearCount - 1)]
                    val idleBase = if (gearIdx == 1) 0.2f + input.throttle * 0.16f else 0.14f
                    if (speedRatio <= 0.008f) return 0.2f + input.throttle * 0.24f
                    val mechRpm = (speedRatio / max(0.08f, vRed)) * REDLINE_START_RPM
                    return min(1.0f, max(idleBase, mechRpm))
                }
                var shiftedUp = false
                while (racer.gear < gearCount && vAlong > 1f && gearRpmAtSpeed(racer.gear, absRatio) >= REDLINE_START_RPM) {
                    racer.gear++
                    shiftedUp = true
                }
                while (racer.gear > 1 && !shiftedUp && absRatio < redlineBounds[racer.gear - 2] * 0.78f) {
                    racer.gear--
                }
                val targetRpm = (gearRpmAtSpeed(racer.gear, absRatio) + if (boostActive) 0.06f else 0f).coerceIn(0.18f, 1.0f)
                racer.rpmRatio = if (shiftedUp) targetRpm else racer.rpmRatio + (targetRpm - racer.rpmRatio) * min(1f, 16f * dt)

                val curPoseSlope = sampleTrackAtArcDistance(track, racer.loopDist, racer.trackIndex)
                val isStunnedLoop = racer.hitStunTimer > 0f
                val magAssist = if (input.throttle > 0.25f && curPoseSlope.ty > 0.1f) 9.5f else 0f
                val drivePush = (if (input.throttle > 0f) {
                    input.throttle * metrics.accelUnits * (if (boostActive) 2.15f else if (isStunnedLoop) 0.48f else 1.18f)
                } else 0f) + magAssist + if (boostActive) metrics.accelUnits * 1.1f else 0f
                val loopDrag = metrics.dragFactor * vAlong * abs(vAlong) * (if (boostActive) 0.3f else 0.65f)
                val climbGravity = curPoseSlope.ty * (if (input.throttle > 0.25f) 7.5f else 13.5f)
                val prevVAlong = vAlong
                vAlong += (drivePush - loopDrag - climbGravity) * dt
                if (input.brake > 0f) vAlong -= input.brake * 34f * dt
                val minLoopSpd = if (boostActive) 46f else if (input.throttle > 0.25f) 29f else 0f
                val maxLoopSpd = metrics.maxSpeedUnits * (if (boostActive) 1.26f else 1.10f)
                vAlong = vAlong.coerceIn(minLoopSpd, maxLoopSpd)
                racer.loopAlongSpeed = vAlong

                val targetSteerAngle = input.steer * 0.44f
                racer.steerAngle += (targetSteerAngle - racer.steerAngle) * min(1f, 10f * dt)
                val targetLatVel = (racer.steerAngle / 0.44f) * 19f
                var vLat = racer.loopLatSpeed
                vLat += (targetLatVel - vLat) * min(1f, 11f * dt)
                var lat = racer.loopLat + vLat * dt

                val halfRoad = track.roadWidth * 0.5f
                val barrierLimit = halfRoad + 3.45f
                if (abs(lat) > barrierLimit) {
                    val sgn = sign(lat)
                    lat = sgn * barrierLimit
                    if (vLat * sgn > 0f) {
                        wallImpact = abs(vLat)
                        vLat = -sgn * min(7.5f, abs(vLat) * 0.36f + 1.2f)
                    }
                }
                racer.loopLatSpeed = vLat
                racer.loopLat = lat

                val absLat = abs(lat)
                when {
                    absLat <= halfRoad -> { racer.surfaceType = SurfaceType.ASPHALT; racer.onCurb = false }
                    absLat <= halfRoad + 1.5f -> { racer.surfaceType = SurfaceType.CURB; racer.onCurb = true }
                    else -> { racer.surfaceType = SurfaceType.SHOULDER; racer.onCurb = false }
                }

                val nextDist = racer.loopDist + vAlong * dt
                racer.loopDist = if (track.isPointToPoint) nextDist.coerceIn(0f, track.totalLength)
                else ((nextDist % track.totalLength) + track.totalLength) % track.totalLength
                val pose = sampleTrackAtArcDistance(track, racer.loopDist, racer.trackIndex)

                racer.x = pose.x + pose.rx * lat
                racer.y = pose.y + pose.ry * lat
                racer.z = pose.z + pose.rz * lat
                racer.slopeGrade = pose.ty
                val horizMag = hypot(pose.tx, pose.tz)
                if (horizMag > 0.25f) {
                    racer.heading = atan2(pose.tx, pose.tz)
                }
                racer.useBasis3D = true
                val visualLat = vLat * 0.42f
                val fwdScale = max(14f, vAlong)
                val rawFx = pose.tx * fwdScale + pose.rx * visualLat
                val rawFy = pose.ty * fwdScale + pose.ry * visualLat
                val rawFz = pose.tz * fwdScale + pose.rz * visualLat
                val fLen = sqrt(rawFx * rawFx + rawFy * rawFy + rawFz * rawFz).coerceAtLeast(0.001f)
                racer.fwdX = rawFx / fLen
                racer.fwdY = rawFy / fLen
                racer.fwdZ = rawFz / fLen
                racer.upX = pose.ux
                racer.upY = pose.uy
                racer.upZ = pose.uz
                racer.angularVel = 0f
                racer.vx = pose.tx * vAlong + pose.rx * vLat
                racer.vz = pose.tz * vAlong + pose.rz * vLat
                racer.speed = hypot(vAlong, vLat)
                racer.longitudinalG = ((vAlong - prevVAlong) / (dt * 28f)).coerceIn(-1.6f, 1.6f)
                racer.lateralG = (vLat / 24f).coerceIn(-1.4f, 1.4f)

                val prevProg = racer.progress
                racer.trackIndex = pose.index
                racer.progress = pose.progress
                if (track.isPointToPoint) {
                    racer.lap = 1
                    racer.totalDistance = racer.progress * track.totalLength
                } else {
                    val dProg = racer.progress - prevProg
                    if (dProg < -0.55f) {
                        val exactCrossTime = max(0.01f, raceTime)
                        if (racer.lap >= 1 && raceTime > 3f) {
                            val lapDuration = exactCrossTime - racer.lapStartTime
                            if (lapDuration > 2f) {
                                racer.lapTimes.add(lapDuration)
                                if (lapDuration > 4f && (racer.bestLapTime == 0f || lapDuration < racer.bestLapTime)) {
                                    racer.bestLapTime = lapDuration
                                }
                            }
                            racer.lapStartTime = exactCrossTime
                        }
                        racer.lap++
                        if (racer.lap > totalLaps && !racer.finished) {
                            racer.finished = true
                            racer.finishTime = exactCrossTime
                            racer.lap = totalLaps
                        }
                    } else if (dProg > 0.55f) {
                        racer.lap = max(0, racer.lap - 1)
                    }
                    racer.totalDistance = (racer.lap - 1 + racer.progress) * track.totalLength
                }

                if (!pose.inLoop) {
                    racer.inLoop = false
                    racer.useBasis3D = false
                    val planarLen = hypot(pose.tx, pose.tz).let { if (it > 1e-4f) it else 1f }
                    val ptx = pose.tx / planarLen; val ptz = pose.tz / planarLen
                    racer.heading = atan2(ptx, ptz)
                    racer.fwdX = ptx; racer.fwdY = 0f; racer.fwdZ = ptz
                    racer.upX = 0f; racer.upY = 1f; racer.upZ = 0f
                    racer.vx = ptx * vAlong + pose.rx * vLat
                    racer.vz = ptz * vAlong + pose.rz * vLat
                    racer.speed = hypot(racer.vx, racer.vz)
                } else if (!boostActive && input.throttle < 0.25f && ((pose.uy < -0.25f && vAlong < 15f) || (pose.uy < 0.35f && pose.ty > 0.4f && vAlong < 10f))) {
                    val baseIdx = ((track.loopZones.firstOrNull()?.start ?: 0.7f) * track.samples.size).toInt().coerceAtLeast(0)
                    val baseSample = track.samples.getOrNull(baseIdx)
                    racer.inLoop = false
                    racer.useBasis3D = false
                    racer.upX = 0f; racer.upY = 1f; racer.upZ = 0f
                    racer.loopFalling = true
                    racer.loopFallTimer = 0f
                    racer.loopFallBaseY = baseSample?.y ?: 1.5f
                    racer.loopFallStartDist = racer.loopDist
                    racer.vx = pose.tx * vAlong + pose.rx * vLat
                    racer.vz = pose.tz * vAlong + pose.rz * vLat
                    racer.verticalVel = pose.ty * vAlong - 4.0f
                    racer.rolloverAngleZ = if (pose.uy < 0f) PI.toFloat() else 0f
                    racer.rolloverAngleX = -asin(pose.ty.coerceIn(-1f, 1f))
                    racer.rolloverSpinZ = (if (lat >= 0f) 1f else -1f) * 3.1f
                    racer.rolloverSpinX = 1.6f
                    return StepPhysicsResult(
                        wallImpact = wallImpact,
                        onCurb = racer.onCurb,
                        surfaceType = racer.surfaceType,
                        slipSpeed = abs(vLat) * 0.25f,
                        loopFell = true
                    )
                }
                racer.wheelSpin = (racer.wheelSpin + (vAlong / 0.36f) * dt) % (PI.toFloat() * 2f)
                return StepPhysicsResult(
                    wallImpact = wallImpact,
                    onCurb = racer.onCurb,
                    surfaceType = racer.surfaceType,
                    slipSpeed = abs(vLat) * 0.25f
                )
            }
        }

        // Standard Road Surface Kinematics
        val fx = sin(racer.heading); val fz = cos(racer.heading)
        val rx = cos(racer.heading); val rz = -sin(racer.heading)

        val prevForwardSpeed = racer.vx * fx + racer.vz * fz
        var forwardSpeed = prevForwardSpeed
        var lateralSpeed = racer.vx * rx + racer.vz * rz

        val canDrift = abs(forwardSpeed) > 16f && abs(input.steer) > 0.14f
        if (input.drift && canDrift) {
            if (!racer.drifting) {
                racer.drifting = true
                racer.driftDir = sign(input.steer)
                racer.driftTime = 0f
            }
            racer.driftTime += dt
            if (!racer.finished && racer.wreckTimer <= 0f) {
                racer.totalDriftTime += dt
            }
        } else {
            racer.drifting = false
            racer.driftTime = 0f
        }

        val gearCount = getCarGearCount(racer.carSpec)
        val redlineBounds = computeGearRedlineBounds(gearCount, metrics.dragArea)
        racer.gear = racer.gear.coerceIn(1, gearCount)
        val absRatio = abs(forwardSpeed) / metrics.maxSpeedUnits
        fun gearRpm(gearIdx: Int, speedRatio: Float): Float {
            val vRed = redlineBounds[(gearIdx - 1).coerceIn(0, gearCount - 1)]
            val idleBase = if (gearIdx == 1) 0.2f + input.throttle * 0.16f else 0.14f
            if (speedRatio <= 0.008f) return 0.2f + input.throttle * 0.24f
            val mechRpm = (speedRatio / max(0.08f, vRed)) * REDLINE_START_RPM
            return min(1.0f, max(idleBase, mechRpm))
        }
        var shiftedUp = false
        while (racer.gear < gearCount && forwardSpeed > 1f && gearRpm(racer.gear, absRatio) >= REDLINE_START_RPM) {
            racer.gear++
            shiftedUp = true
        }
        while (racer.gear > 1 && !shiftedUp && absRatio < redlineBounds[racer.gear - 2] * 0.78f) {
            racer.gear--
        }
        val currentGearRpm = gearRpm(racer.gear, absRatio)
        val boostOverrev = if (boostActive && racer.gear == gearCount) 0.06f else 0f
        val targetRpm = (currentGearRpm + boostOverrev).coerceIn(0.18f, 1.0f)
        if (shiftedUp) {
            racer.rpmRatio = targetRpm
        } else {
            val rpmRate = if (targetRpm < racer.rpmRatio) 20f else 15f
            racer.rpmRatio += (targetRpm - racer.rpmRatio) * min(1f, rpmRate * dt)
        }

        val steeringOutOfShoulder = if (racer.surfaceType == SurfaceType.SHOULDER && abs(input.steer) > 0.08f) {
            val shProj = TrackMath.projectPointToTrack(track, racer.x, racer.z, racer.trackIndex, racer.y)
            val sgn = if (shProj.lateralOffset >= 0f) 1f else -1f
            val inwardCarSide = (-shProj.rx * sgn) * rx + (-shProj.rz * sgn) * rz
            input.steer * inwardCarSide > 0.08f
        } else false

        val surfaceRollMult = when (racer.surfaceType) {
            SurfaceType.SHOULDER -> {
                val penaltyMult = if (steeringOutOfShoulder) 0.35f else 0.72f
                1.0f + penaltyMult * profile.shoulderPenalty
            }
            SurfaceType.CURB -> 1.08f + 0.06f * profile.shoulderPenalty
            SurfaceType.ASPHALT -> 1.0f
        }
        val baseSurfaceGrip = when (racer.surfaceType) {
            SurfaceType.SHOULDER -> {
                if (steeringOutOfShoulder) max(0.84f, 0.96f - 0.10f * profile.shoulderPenalty)
                else max(0.62f, 0.88f - 0.20f * profile.shoulderPenalty)
            }
            SurfaceType.CURB -> 0.95f
            SurfaceType.ASPHALT -> 1.0f
        }
        val isStunned = racer.hitStunTimer > 0f
        val isBeetle = racer.carSpec.bodyStyle == CarBodyStyle.BEETLE
        if (isBeetle) {
            val pushingClean = !isStunned && racer.wreckTimer <= 0f && racer.rolloverTimer <= 0f &&
                !racer.drifting && racer.surfaceType == SurfaceType.ASPHALT &&
                input.throttle >= 0.85f && input.brake < 0.05f && forwardSpeed >= 52f && absRatio >= 0.68f
            if (pushingClean) {
                racer.cleanRunTime = min(720f, racer.cleanRunTime + dt)
            } else if (input.brake > 0.25f || racer.surfaceType == SurfaceType.SHOULDER || forwardSpeed < 44f) {
                racer.cleanRunTime = max(0f, racer.cleanRunTime - dt * 2.5f)
            } else if (racer.cleanRunTime > 0f) {
                racer.cleanRunTime = max(0f, racer.cleanRunTime - dt * 0.45f)
            }
        }
        val beetleBonusKmh = if (isBeetle) computeBeetleOverdriveBonusKmh(racer.cleanRunTime) else 0
        val beetleBonusUnits = beetleBonusKmh / SPEED_UNITS_TO_KMH
        val terrainSpdMult = env.terrainSpeedMult.coerceIn(0.95f, 1.0f)
        val effectiveMaxSpeed = (metrics.maxSpeedUnits + beetleBonusUnits) * terrainSpdMult
        val effectiveAbsRatio = abs(forwardSpeed) / effectiveMaxSpeed
        if (beetleBonusKmh > 0 && racer.gear == gearCount) {
            val odTargetRpm = (0.72f + effectiveAbsRatio * 0.24f).coerceIn(0.58f, 0.97f)
            racer.rpmRatio += (odTargetRpm - racer.rpmRatio) * min(1f, 14f * dt)
        }
        val stunGripMult = if (isStunned) 0.68f else 1.0f
        val surfaceGripMult = baseSurfaceGrip * env.trackGripMult * env.weatherGripMult * stunGripMult

        val gearFrac = if (gearCount <= 1) 0.35f else (racer.gear - 1).toFloat() / (gearCount - 1)
        val gearMult = if (gearCount <= 1) 1.24f - min(0.36f, absRatio * 0.42f) else 1.44f - gearFrac * 0.54f
        val dynoMult = if (boostActive) 1.06f else 0.88f + sin(min(1f, racer.rpmRatio) * PI.toFloat()) * 0.22f
        val beetleTorqueRelief = 1f + min(0.18f, beetleBonusKmh * 0.0025f)
        val isSnowSlowed = racer.snowSlowTimer > 0f
        val driveMult = (if (isSnowSlowed) 0.28f else if (boostActive) 2.75f else if (isStunned) 0.44f else 1.0f) * beetleTorqueRelief
        val highEndFade = if (boostActive) {
            max(0.16f, 1f - min(1.16f, effectiveAbsRatio / 1.16f).pow(3.2f))
        } else {
            max(0.32f, 1f - min(1.12f, effectiveAbsRatio).pow(2.1f) * 0.56f)
        }

        var longitudinalAccel = 0f
        if (input.throttle > 0f) {
            longitudinalAccel += input.throttle * metrics.accelUnits * gearMult * 0.72f * dynoMult * driveMult * highEndFade
        } else if (boostActive) {
            longitudinalAccel += metrics.accelUnits * 1.75f
        }

        val windAlong = env.windX * fx + env.windZ * fz
        val airSpeed = forwardSpeed - windAlong
        val draftDragMult = if (racer.inDraft) 0.54f else 1.0f
        val boostAeroMult = if (boostActive) 0.44f else 1.0f
        val refCruiseUnits = 60.0f
        val beetleAeroMult = if (beetleBonusUnits > 0f) {
            max(0.36f, (refCruiseUnits / (refCruiseUnits + beetleBonusUnits)).pow(2.02f))
        } else 1.0f
        val terrainDragMult = 1f / (terrainSpdMult * terrainSpdMult)
        val aeroDrag = metrics.dragFactor * terrainDragMult * airSpeed * abs(airSpeed) * draftDragMult * boostAeroMult * beetleAeroMult
        val rollingDrag = forwardSpeed * (0.014f * surfaceRollMult * (if (isStunned) 2.1f else 1.0f))
        val grade = racer.slopeGrade
        val slopeGravity = if (grade > 0f) grade * 7.5f else grade * 11.5f
        val isLooseRearCar = profile.rearSlipBias <= 0.80f
        val naturalSlideActive = !racer.drifting && isLooseRearCar && abs(lateralSpeed) > 3.2f && forwardSpeed > 16f
        val driftScrubMult = when {
            racer.drifting -> 0.22f - (racer.carSpec.stats.handling / 100f) * 0.11f
            naturalSlideActive -> 0.42f
            else -> 1.0f
        }
        val cornerScrub = abs(racer.lateralG) * (1.85f - (racer.carSpec.stats.handling / 100f) * 0.55f) *
            min(1.2f, abs(forwardSpeed) / 36f) * driftScrubMult

        longitudinalAccel -= aeroDrag + rollingDrag + slopeGravity + cornerScrub

        if (input.brake > 0f) {
            if (forwardSpeed > 0.8f) {
                // Progressive, weighty braking scaled by vehicle mass (avoids instant halts)
                val baseBrake = 15.5f - min(4.8f, (metrics.massKg - 1050f) * 0.0080f)
                val speedEfficiency = when {
                    forwardSpeed > 55f -> 0.72f
                    forwardSpeed > 18f -> 0.72f + ((55f - forwardSpeed) / 37f) * 0.28f
                    else -> 0.65f + (forwardSpeed / 18f) * 0.35f
                }
                val surfaceBrakeGrip = surfaceGripMult.coerceIn(0.56f, 1.04f)
                val finishBrakeMult = if (racer.finished) 1.65f else 1.0f
                longitudinalAccel -= input.brake * baseBrake * speedEfficiency * surfaceBrakeGrip * finishBrakeMult
            } else if (racer.finished) {
                forwardSpeed = 0f
                longitudinalAccel = 0f
            } else {
                val reverseAccel = 14.5f
                forwardSpeed = max(-18f, forwardSpeed - input.brake * reverseAccel * dt)
            }
        }

        val massNorm = ((metrics.massKg - 1100f) / 700f).coerceIn(-0.25f, 1.3f)
        val rawSpeedRatio = min(1f, abs(forwardSpeed) / 15f)
        // Guarantee crisp low-speed pivot authority when escaping a track edge/barrier or reversing out of a corner
        val escapingEdge = racer.surfaceType == SurfaceType.SHOULDER &&
            abs(forwardSpeed) < 18f && abs(input.steer) > 0.08f && (input.throttle > 0.1f || input.brake > 0.1f)
        val speedRatio = when {
            escapingEdge && steeringOutOfShoulder -> max(rawSpeedRatio, 0.72f)
            escapingEdge -> max(rawSpeedRatio, 0.45f)
            else -> rawSpeedRatio
        }
        val highSpeedStability = 1f - min(0.54f, max(0f, forwardSpeed / 92f) * 0.52f)
        val reverseSign = if (forwardSpeed >= -0.5f) 1f else -1f
        val driftTurnMult = if (racer.drifting) 1.34f else 1.0f

        val isAirborne = racer.airHeight > 0.12f
        val targetSteerAngle = input.steer * 0.41f
        val steerLerpRate = when {
            steeringOutOfShoulder -> 10.5f
            abs(input.steer) > 0.05f -> (5.6f - massNorm * 1.15f).coerceIn(3.6f, 6.2f)
            else -> 9.6f
        }
        racer.steerAngle += (targetSteerAngle - racer.steerAngle) * min(1f, steerLerpRate * dt)

        val nfx: Float; val nfz: Float
        val nrx: Float; val nrz: Float
        val slipSpeed: Float
        if (isAirborne) {
            // True ballistic jump trajectory: NO mid-air steering, NO tire grip turning, NO ground throttle!
            racer.angularVel *= exp(-5.5f * dt)
            racer.heading = TrackMath.normalizeAngle(racer.heading + racer.angularVel * dt * 0.25f)
            nfx = sin(racer.heading); nfz = cos(racer.heading)
            nrx = cos(racer.heading); nrz = -sin(racer.heading)
            val airDrag = exp(-0.18f * dt)
            racer.vx *= airDrag
            racer.vz *= airDrag
            forwardSpeed = racer.vx * nfx + racer.vz * nfz
            lateralSpeed = racer.vx * nrx + racer.vz * nrz
            slipSpeed = 0f
            racer.drifting = false
            racer.longitudinalG *= exp(-6f * dt)
            racer.lateralG *= exp(-6f * dt)
            // Realistic airborne pitch attitude: nose rises on launch, dips subtly descending
            val targetAirPitch = (-racer.verticalVel * 0.012f).coerceIn(-0.16f, 0.18f)
            racer.bumpPitchX += (targetAirPitch - racer.bumpPitchX) * min(1f, 4.2f * dt)
            racer.x += racer.vx * dt
            racer.z += racer.vz * dt
        } else {
            val steerNorm = (racer.steerAngle / 0.41f).coerceIn(-1f, 1f)
            val progressiveSteer = steerNorm * 0.62f + sign(steerNorm) * steerNorm * steerNorm * 0.38f

            val looseOversteerBoost = if (isLooseRearCar && forwardSpeed > 16f && abs(steerNorm) > 0.18f) {
                val looseness = (0.84f - profile.rearSlipBias).coerceIn(0f, 0.34f)
                val powerLoad = 0.45f + input.throttle * 0.55f
                1f + looseness * powerLoad * min(1f, (forwardSpeed - 16f) / 34f) * 0.50f
            } else 1.0f

            // Smooth trail-brake weight shift into corners without instant nose snap
            val brakeLoadTurn = if (input.brake > 0.15f && forwardSpeed > 16f) 1.12f else if (racer.longitudinalG < -0.22f) 1.08f else 1.0f
            val desiredYawRate = progressiveSteer * metrics.steerRate * 0.92f * driftTurnMult * looseOversteerBoost *
                brakeLoadTurn * highSpeedStability * speedRatio * reverseSign
            val yawStiffMult = (0.60f - massNorm * 0.06f).coerceIn(0.46f, 0.64f)
            racer.angularVel += (desiredYawRate - racer.angularVel) * min(1f, metrics.yawStiffness * yawStiffMult * dt)
            racer.heading = TrackMath.normalizeAngle(racer.heading + racer.angularVel * dt)

            val preProj = TrackMath.projectPointToTrack(track, racer.x, racer.z, racer.trackIndex, racer.y)
            if (abs(input.steer) < 0.04f && !racer.drifting && abs(lateralSpeed) < 2.2f && forwardSpeed > 22f) {
                val noseDot = sin(racer.heading) * preProj.tx + cos(racer.heading) * preProj.tz
                if (noseDot > 0.65f) {
                    val roadYaw = atan2(preProj.tx, preProj.tz)
                    val alignErr = TrackMath.normalizeAngle(roadYaw - racer.heading)
                    racer.heading = TrackMath.normalizeAngle(racer.heading + alignErr * min(0.22f, 0.50f * dt))
                }
            }

            nfx = sin(racer.heading); nfz = cos(racer.heading)
            nrx = cos(racer.heading); nrz = -sin(racer.heading)
            if (forwardSpeed > 0.8f || input.brake == 0f) {
                val nextFwd = racer.vx * nfx + racer.vz * nfz + longitudinalAccel * dt
                // Prevent braking from snapping instantaneously into reverse within a single frame
                forwardSpeed = if (input.brake > 0f && prevForwardSpeed > 0.5f && nextFwd < 0f) {
                    0f
                } else {
                    nextFwd
                }
                if (input.throttle == 0f && input.brake == 0f && abs(forwardSpeed) < 0.05f) {
                    forwardSpeed = 0f
                }
            }
            lateralSpeed = racer.vx * nrx + racer.vz * nrz

            val instLongG = ((forwardSpeed - prevForwardSpeed) / (dt * 20f)).coerceIn(-1.6f, 1.6f)
            racer.longitudinalG += (instLongG - racer.longitudinalG) * min(1f, 8.5f * dt)

            val activeGrip = computeEffectiveCornerGrip(metrics, profile, forwardSpeed, input.steer, racer.drifting, surfaceGripMult)
            val prevAbsLat = abs(lateralSpeed)
            val preDecayPlanar = hypot(forwardSpeed, prevAbsLat)
            lateralSpeed *= exp(-activeGrip * dt)
            if (isLooseRearCar && input.throttle > 0.30f && forwardSpeed > 22f && abs(steerNorm) > 0.25f) {
                // Moderate natural tail kick under cornering throttle for predictable controllable slides
                val looseness = (0.82f - profile.rearSlipBias).coerceIn(0f, 0.30f)
                val tailKick = -sign(steerNorm) * looseness * (0.40f + input.throttle * 0.50f) *
                    min(1f, (forwardSpeed - 22f) / 40f) * 7.2f * dt
                lateralSpeed += tailKick
            }
            val latDecay = max(0f, prevAbsLat - abs(lateralSpeed))
            if (latDecay > 0f && forwardSpeed > 12f) {
                val redirectFactor = when {
                    racer.drifting && input.throttle > 0f -> 0.84f
                    isLooseRearCar && input.throttle > 0f && prevAbsLat > 3.2f -> 0.58f
                    else -> 0.22f
                }
                val candidateForward = forwardSpeed + latDecay * redirectFactor
                val energyCap = sqrt(max(0f, preDecayPlanar * preDecayPlanar - lateralSpeed * lateralSpeed))
                forwardSpeed = min(candidateForward, max(forwardSpeed, energyCap))
            }
            slipSpeed = abs(lateralSpeed)
            val instLatG = ((racer.angularVel * abs(forwardSpeed)) / 34f).coerceIn(-1.6f, 1.6f)
            racer.lateralG += (instLatG - racer.lateralG) * min(1f, 8.5f * dt)

            racer.vx = nfx * forwardSpeed + nrx * lateralSpeed
            racer.vz = nfz * forwardSpeed + nrz * lateralSpeed
            racer.x += racer.vx * dt
            racer.z += racer.vz * dt
        }

        // Always integrate airborne gravity & touchdown for normal driving so power-up lifts
        // (Mine, Shunt, Barge) ALWAYS land cleanly even on tracks without jumpZones.
        if (racer.airHeight > 0f || racer.verticalVel > 0f) {
            val prevVerticalVel = racer.verticalVel
            val prevAirH = racer.airHeight
            racer.verticalVel = (racer.verticalVel - 20.5f * dt).coerceIn(-38f, 28f)
            racer.airHeight += racer.verticalVel * dt
            if (racer.airHeight <= 0f) {
                racer.airHeight = 0f
                racer.verticalVel = 0f
                val impactVy = max(abs(prevVerticalVel), prevAirH * 6.5f)
                val landStrength = (impactVy / 16f).coerceIn(0.28f, 1.25f)
                landedImpactStrength = landStrength
                racer.suspDipVel = -(2.2f + landStrength * 3.6f)
                racer.bumpPitchVel += (2.1f + landStrength * 4.0f)
                racer.bumpRollVel += (Random.nextFloat() - 0.5f) * 2.0f * landStrength
                val scrub = 1f - 0.03f * landStrength.coerceAtMost(1f)
                racer.vx *= scrub
                racer.vz *= scrub
            } else if (racer.airHeight > 22f) {
                racer.airHeight = 22f
                racer.verticalVel = min(0f, racer.verticalVel)
            }
        }

        val proj = TrackMath.projectPointToTrack(track, racer.x, racer.z, racer.trackIndex, racer.y)
        racer.slopeGrade = proj.ty
        racer.y = proj.nearestY
        if (proj.inLoop) {
            racer.inLoop = true
            racer.useBasis3D = true
            racer.loopDist = proj.distanceAlong
            racer.loopLat = proj.lateralOffset
            racer.loopAlongSpeed = max(32f, racer.vx * proj.tx + racer.vz * proj.tz)
            racer.loopLatSpeed = racer.vx * proj.rx + racer.vz * proj.rz
            racer.fwdX = proj.tx; racer.fwdY = proj.ty; racer.fwdZ = proj.tz
            racer.upX = proj.ux; racer.upY = proj.uy; racer.upZ = proj.uz
        } else {
            racer.useBasis3D = false
            racer.fwdX = nfx; racer.fwdY = 0f; racer.fwdZ = nfz
            racer.upX = 0f; racer.upY = 1f; racer.upZ = 0f
        }

        val halfRoad = track.roadWidth * 0.5f
        val absLat = abs(proj.lateralOffset)
        when {
            absLat <= halfRoad -> { racer.surfaceType = SurfaceType.ASPHALT; racer.onCurb = false }
            absLat <= halfRoad + 1.5f -> { racer.surfaceType = SurfaceType.CURB; racer.onCurb = true }
            else -> { racer.surfaceType = SurfaceType.SHOULDER; racer.onCurb = false }
        }

        val barrierLimit = halfRoad + 3.65f
        if (absLat > barrierLimit) {
            val sgn = if (proj.lateralOffset >= 0f) 1f else -1f
            val excess = absLat - barrierLimit + 0.08f
            racer.x -= proj.rx * sgn * excess
            racer.z -= proj.rz * sgn * excess
            val vAlong = racer.vx * proj.tx + racer.vz * proj.tz
            val vOut = racer.vx * proj.rx + racer.vz * proj.rz
            val noseOutDot = sin(racer.heading) * proj.rx + cos(racer.heading) * proj.rz
            val inwardCarSide = (-proj.rx * sgn) * nrx + (-proj.rz * sgn) * nrz
            val steeringInward = input.steer * inwardCarSide > 0.08f
            val trackYaw = atan2(proj.tx, proj.tz)
            // When actively steering away from the rail, glance slightly past parallel so the nose clears the wall cleanly
            val escapeTargetYaw = if (steeringInward) TrackMath.normalizeAngle(trackYaw - sgn * 0.24f) else trackYaw
            val yawErr = TrackMath.normalizeAngle(escapeTargetYaw - racer.heading)

            if (vOut * sgn > 0f) {
                val normalImpact = abs(vOut)
                wallImpact = normalImpact
                if (normalImpact > 52f && normalImpact > abs(vAlong) * 1.15f) {
                    rolloverTriggered = triggerRollover(racer, -sgn, normalImpact)
                    racer.vx = proj.tx * (vAlong * 0.58f) - proj.rx * sgn * 8.5f
                    racer.vz = proj.tz * (vAlong * 0.58f) - proj.rz * sgn * 8.5f
                } else {
                    val baseBounce = max(1.8f, min(normalImpact * 0.24f, 4.8f))
                    val inwardBoost = if (steeringInward) 3.4f else 0f
                    val bounceOut = -(baseBounce + inwardBoost) * sgn
                    val impactRatio = if (normalImpact > 9.0f) min(0.10f, ((normalImpact - 9.0f) / max(32f, abs(vAlong))) * 0.10f) else 0f
                    val railScrape = if (steeringInward) 1.0f else exp(-0.22f * dt)
                    var vAlongAfter = vAlong * (1f - impactRatio) * railScrape
                    if (vAlong > 0.5f && vAlongAfter < 0f) vAlongAfter = vAlong * 0.22f
                    racer.vx = proj.tx * vAlongAfter + proj.rx * bounceOut
                    racer.vz = proj.tz * vAlongAfter + proj.rz * bounceOut
                    if (normalImpact > 4.5f && racer.bumpCooldown <= 0f) {
                        triggerBump(racer, -sgn, min(1.0f, normalImpact / 16f))
                        racer.bumpCooldown = 0.18f
                    }
                    if (noseOutDot * sgn > 0f || (steeringInward && yawErr * sgn < 0f)) {
                        val alignRate = if (steeringInward) 15.0f else 10.5f
                        racer.heading = TrackMath.normalizeAngle(racer.heading + yawErr * min(0.68f, alignRate * dt))
                        // Only damp outward nose rotation; preserve player/AI steering turning inward away from the wall
                        if (racer.angularVel * sgn > 0f) racer.angularVel *= 0.22f
                    }
                }
            } else if (steeringInward || (input.throttle > 0.2f && noseOutDot * sgn > 0.08f)) {
                // Prevent sliding/stalling flush along the barrier seam when trying to steer back on track
                val nudge = if (steeringInward) -3.4f * sgn else -1.6f * sgn
                val vIn = racer.vx * proj.rx + racer.vz * proj.rz
                if (vIn * (-sgn) < abs(nudge)) {
                    racer.vx = proj.tx * vAlong + proj.rx * nudge
                    racer.vz = proj.tz * vAlong + proj.rz * nudge
                }
                if (noseOutDot * sgn > 0.05f || (steeringInward && yawErr * sgn < 0f)) {
                    racer.heading = TrackMath.normalizeAngle(racer.heading + yawErr * min(0.58f, 11.0f * dt))
                    if (racer.angularVel * sgn > 0f) racer.angularVel *= 0.35f
                }
            }

            // Anti-stuck corner recovery: never leave a car pinned nose-first against a wall at low speed
            val postSpeed = hypot(racer.vx, racer.vz)
            if (postSpeed < 7.5f && input.throttle > 0.2f && noseOutDot * sgn > 0.10f) {
                racer.x -= proj.rx * sgn * 0.28f
                racer.z -= proj.rz * sgn * 0.28f
                racer.heading = TrackMath.normalizeAngle(racer.heading + yawErr * min(0.62f, 12.0f * dt))
                val escAlong = max(vAlong, 5.5f)
                racer.vx = proj.tx * escAlong - proj.rx * sgn * 3.6f
                racer.vz = proj.tz * escAlong - proj.rz * sgn * 3.6f
            }
        }

        // Gantry & viaduct bridge pillars collision (anti-wedge deflection + low-loss spark grazing)
        if (track.gantryPillars.isNotEmpty() && racer.airHeight < 5.5f) {
            val carRadius = 0.94f
            val carBottomY = racer.y + racer.airHeight
            val carTopY = carBottomY + 1.55f
            for (pillar in track.gantryPillars) {
                if (pillar.baseY != null && pillar.topY != null) {
                    if (carTopY < pillar.baseY || carBottomY > pillar.topY) continue
                } else if (pillar.y != null && abs(pillar.y - carBottomY) > 4.2f) {
                    continue
                }
                val pdx = racer.x - pillar.x
                val pdz = racer.z - pillar.z
                val pDist = hypot(pdx, pdz)
                val minDist = pillar.radius + carRadius
                if (pDist < minDist) {
                    val rawNx = if (pDist > 0.001f) pdx / pDist else -proj.rx
                    val rawNz = if (pDist > 0.001f) pdz / pDist else -proj.rz
                    // If near the outer barrier, bias push-out inward toward the road so cars never wedge behind a pillar
                    val pLatSign = if (proj.lateralOffset >= 0f) 1f else -1f
                    val nearBarrier = absLat > halfRoad + 1.6f
                    val (nx, nz) = if (nearBarrier && (rawNx * proj.rx + rawNz * proj.rz) * pLatSign > -0.25f) {
                        val bx = rawNx * 0.35f - proj.rx * pLatSign * 0.90f
                        val bz = rawNz * 0.35f - proj.rz * pLatSign * 0.90f
                        val bLen = hypot(bx, bz).let { if (it > 0.001f) it else 1f }
                        Pair(bx / bLen, bz / bLen)
                    } else {
                        Pair(rawNx, rawNz)
                    }
                    val overlap = minDist - pDist + 0.06f
                    racer.x += nx * overlap; racer.z += nz * overlap
                    val cX = pillar.x + nx * pillar.radius
                    val cZ = pillar.z + nz * pillar.radius
                    val vn = racer.vx * nx + racer.vz * nz
                    val preSpeed = hypot(racer.vx, racer.vz)
                    val isGraze = vn < 0f && abs(vn) < 12.5f && preSpeed > 4f
                    if (vn < 0f) {
                        val impact = abs(vn)
                        if (impact >= pillarImpact) {
                            pillarImpact = impact
                            pillarGrazing = isGraze
                            pillarContactX = cX
                            pillarContactZ = cZ
                        }
                        val preFwdX = sin(racer.heading)
                        val preFwdZ = cos(racer.heading)
                        val preFwd = racer.vx * preFwdX + racer.vz * preFwdZ
                        if (isGraze) {
                            // Grazing / raspão: slide cleanly off with tiny speed loss & fiery sparks
                            val restitution = 0.20f
                            racer.vx -= (1f + restitution) * vn * nx
                            racer.vz -= (1f + restitution) * vn * nz
                            racer.vx *= 0.96f; racer.vz *= 0.96f
                            preventReverseOnImpact(racer, preFwdX, preFwdZ, preFwd)
                            if (racer.bumpCooldown <= 0f && impact > 1.8f) {
                                val rightX = cos(racer.heading); val rightZ = -sin(racer.heading)
                                val ls = sign(nx * rightX + nz * rightZ).let { if (it == 0f) 1f else it }
                                triggerBump(racer, ls, min(0.55f, 0.2f + impact / 22f))
                                racer.bumpCooldown = 0.14f
                            }
                        } else {
                            // Solid frontal/heavy hit: deflect cleanly sideways around the pillar without stalling dead
                            val restitution = 0.24f
                            racer.vx -= (1f + restitution) * vn * nx
                            racer.vz -= (1f + restitution) * vn * nz
                            racer.vx *= 0.78f; racer.vz *= 0.78f
                            preventReverseOnImpact(racer, preFwdX, preFwdZ, preFwd)
                            // Steer escape velocity away from the pillar center toward open track
                            val slideSpeed = hypot(racer.vx, racer.vz)
                            if (slideSpeed < 6.5f && input.throttle > 0.2f) {
                                val escSign = if ((racer.x - proj.nearestX) * proj.rx + (racer.z - proj.nearestZ) * proj.rz >= 0f) -1f else 1f
                                racer.vx = proj.tx * 5.0f + proj.rx * escSign * 3.8f
                                racer.vz = proj.tz * 5.0f + proj.rz * escSign * 3.8f
                                val escYaw = atan2(racer.vx, racer.vz)
                                racer.heading = TrackMath.normalizeAngle(racer.heading + TrackMath.normalizeAngle(escYaw - racer.heading) * 0.35f)
                            }
                            if (racer.bumpCooldown <= 0f && impact > 2.5f) {
                                val rightX = cos(racer.heading); val rightZ = -sin(racer.heading)
                                val ls = sign(nx * rightX + nz * rightZ).let { if (it == 0f) 1f else it }
                                triggerBump(racer, ls, min(1.1f, 0.45f + impact / 22f))
                                triggerPitch(racer, 1f, min(1.05f, 0.35f + impact / 24f))
                                racer.bumpCooldown = 0.18f
                            }
                            if (impact > 12f) applyDamageToRacer(racer, min(20f, impact * 0.42f))
                        }
                    } else if (preSpeed > 3f) {
                        // Light brushing touch without inward closing speed still sprays sparks
                        if (pillarImpact < 1.5f) {
                            pillarImpact = 1.5f
                            pillarGrazing = true
                            pillarContactX = cX
                            pillarContactZ = cZ
                        }
                    } else if (input.throttle > 0.2f) {
                        // Stalled touching a pillar while holding gas: slide smoothly off toward the track center
                        val escSign = if ((racer.x - proj.nearestX) * proj.rx + (racer.z - proj.nearestZ) * proj.rz >= 0f) -1f else 1f
                        racer.vx += proj.tx * 3.5f + proj.rx * escSign * 2.5f
                        racer.vz += proj.tz * 3.5f + proj.rz * escSign * 2.5f
                    }
                    // Keep the car safely inside the outer barrier so pillar and wall never ping-pong
                    val postProj = TrackMath.projectPointToTrack(track, racer.x, racer.z, racer.trackIndex, racer.y)
                    val postAbsLat = abs(postProj.lateralOffset)
                    if (postAbsLat > barrierLimit - 0.08f) {
                        val psgn = if (postProj.lateralOffset >= 0f) 1f else -1f
                        val pExcess = postAbsLat - (barrierLimit - 0.08f)
                        racer.x -= postProj.rx * psgn * pExcess
                        racer.z -= postProj.rz * psgn * pExcess
                    }
                }
            }
        }

        // Destructible roadside obstacles (poles, orange barriers, small rocks break through cleanly!)
        if (track.roadsideObstacles.isNotEmpty() && absLat > halfRoad + 2.05f && racer.airHeight < 3.5f) {
            val carObsRadius = 0.95f
            for (obsIdx in track.roadsideObstacles.indices) {
                if (obsIdx in brokenObstacles) continue
                val obs = track.roadsideObstacles[obsIdx]
                if (abs(obs.y - racer.y) > 4.5f) continue
                val odx = racer.x - obs.x
                val odz = racer.z - obs.z
                val maxCheck = obs.radius + carObsRadius
                if (abs(odx) > maxCheck || abs(odz) > maxCheck) continue
                val oDist = hypot(odx, odz)
                if (oDist < maxCheck) {
                    val impact = max(4f, hypot(racer.vx, racer.vz))
                    if (brokenObstacleHits == null) brokenObstacleHits = mutableListOf()
                    brokenObstacleHits!!.add(obsIdx)
                    if (impact > obstacleImpact) {
                        obstacleImpact = impact
                        obstacleKind = obs.kind
                    }
                    val retain = when (obs.kind) {
                        RoadsideObstacleKind.PILLAR -> 0.95f
                        RoadsideObstacleKind.BARRIER -> 0.90f
                        RoadsideObstacleKind.ROCK -> 0.86f
                    }
                    racer.vx *= retain
                    racer.vz *= retain
                    val lightDmg = when (obs.kind) {
                        RoadsideObstacleKind.PILLAR -> 0f
                        RoadsideObstacleKind.BARRIER -> 2f
                        RoadsideObstacleKind.ROCK -> 4f
                    }
                    if (lightDmg > 0f) applyDamageToRacer(racer, lightDmg)
                    if (racer.bumpCooldown <= 0f) {
                        val rightX = cos(racer.heading); val rightZ = -sin(racer.heading)
                        val ls = sign(odx * rightX + odz * rightZ).let { if (it == 0f) 1f else it }
                        triggerBump(racer, ls, if (obs.kind == RoadsideObstacleKind.ROCK) 0.50f else 0.32f)
                        triggerPitch(racer, 1f, if (obs.kind == RoadsideObstacleKind.ROCK) 0.42f else 0.28f)
                        racer.bumpCooldown = 0.14f
                    }
                }
            }
        }

        // Destructible curve chevron signs (cars knock them down cleanly with zero bounce)
        if (track.curveSigns.isNotEmpty() && absLat > halfRoad + 1.85f && racer.airHeight < 3.5f) {
            val carSignRadius = 0.95f
            for (csIdx in track.curveSigns.indices) {
                if (csIdx in brokenSigns) continue
                val cs = track.curveSigns[csIdx]
                if (abs(cs.y - racer.y) > 4.0f) continue
                val sdx = racer.x - cs.x
                val sdz = racer.z - cs.z
                val maxCheck = 0.55f + carSignRadius
                if (abs(sdx) > maxCheck || abs(sdz) > maxCheck) continue
                if (hypot(sdx, sdz) < maxCheck) {
                    if (brokenSignHits == null) brokenSignHits = mutableListOf()
                    brokenSignHits!!.add(csIdx)
                    racer.vx *= 0.96f
                    racer.vz *= 0.96f
                    if (racer.bumpCooldown <= 0f) {
                        val rightX = cos(racer.heading); val rightZ = -sin(racer.heading)
                        val ls = sign(sdx * rightX + sdz * rightZ).let { if (it == 0f) 1f else it }
                        triggerBump(racer, ls, 0.25f)
                        racer.bumpCooldown = 0.12f
                    }
                }
            }
        }

        sanitizeRacerFiniteState(racer)
        if (!racer.finished && racer.wreckTimer <= 0f) {
            val kmh = (racer.speed * DISPLAY_SPEED_UNITS_TO_KMH).roundToInt()
            if (kmh in 1..750 && kmh > racer.topSpeedKmh) {
                racer.topSpeedKmh = kmh
            }
            if (kmh >= 220) {
                racer.highSpeedTimeSec += dt
            }
        }
        val signedFwd = racer.vx * sin(racer.heading) + racer.vz * cos(racer.heading)
        val brakeSlip = if (input.brake > 0.6f && signedFwd > 4f) 0.62f else 1f
        racer.wheelSpin = (racer.wheelSpin + (signedFwd * brakeSlip / 0.36f) * dt) % (PI.toFloat() * 2f)

        // Lap & progress
        val prevProgress = racer.progress
        racer.trackIndex = proj.index
        racer.progress = proj.progress

        if (track.isPointToPoint) {
            racer.lap = 1
            val finishProg = TrackMath.getFinishProgress(track)
            if (racer.progress >= finishProg && !racer.finished) {
                val span = racer.progress - prevProgress
                val overshoot = if (span > 1e-6f) ((racer.progress - finishProg) / span).coerceIn(0f, 1f) else 0f
                val exactFinishTime = max(0.01f, raceTime - dt * overshoot)
                val lapDuration = exactFinishTime - racer.lapStartTime
                if (lapDuration > 2f) {
                    racer.lapTimes.add(lapDuration)
                    if (lapDuration > 4f && (racer.bestLapTime == 0f || lapDuration < racer.bestLapTime)) {
                        racer.bestLapTime = lapDuration
                    }
                }
                racer.finished = true
                racer.finishTime = exactFinishTime
            }
            // Keep finished point-to-point cars safely inside the finish zone (never off-map)
            if (racer.finished && racer.progress > 0.962f) {
                val maxArc = track.totalLength * 0.962f
                val clampedPose = sampleTrackAtArcDistance(track, maxArc, racer.trackIndex)
                val latOff = proj.lateralOffset.coerceIn(-(halfRoad * 0.8f), halfRoad * 0.8f)
                racer.x = clampedPose.x + clampedPose.rx * latOff
                racer.y = clampedPose.y + clampedPose.ry * latOff
                racer.z = clampedPose.z + clampedPose.rz * latOff
                val vAlong = max(0f, racer.vx * clampedPose.tx + racer.vz * clampedPose.tz)
                val dampStop = exp(-12f * dt)
                racer.vx = clampedPose.tx * vAlong * dampStop
                racer.vz = clampedPose.tz * vAlong * dampStop
                racer.speed = hypot(racer.vx, racer.vz)
                racer.progress = 0.962f
                racer.trackIndex = clampedPose.index
            }
            racer.totalDistance = racer.progress * track.totalLength
        } else {
            val deltaProg = racer.progress - prevProgress
            if (deltaProg < -0.55f && !racer.finished) {
                val lapSpan = 1f - prevProgress + racer.progress
                val overshoot = if (lapSpan > 1e-6f) (racer.progress / lapSpan).coerceIn(0f, 1f) else 0f
                val exactCrossTime = max(0.01f, raceTime - dt * overshoot)
                if (racer.lap >= 1 && raceTime > 3f) {
                    val lapDuration = exactCrossTime - racer.lapStartTime
                    if (lapDuration > 2f) {
                        racer.lapTimes.add(lapDuration)
                        if (lapDuration > 4f && (racer.bestLapTime == 0f || lapDuration < racer.bestLapTime)) {
                            racer.bestLapTime = lapDuration
                        }
                    }
                    racer.lapStartTime = exactCrossTime
                }
                racer.lap++
                if (racer.lap > totalLaps && !racer.finished) {
                    racer.finished = true
                    racer.finishTime = exactCrossTime
                    racer.lap = totalLaps
                }
            } else if (deltaProg > 0.55f && !racer.finished) {
                racer.lap = max(0, racer.lap - 1)
            }
            racer.totalDistance = if (racer.finished) {
                totalLaps * track.totalLength
            } else {
                (racer.lap - 1 + racer.progress) * track.totalLength
            }
        }

        if (wallImpact > 0.9f || (pillarImpact > 0f && !pillarGrazing) || obstacleImpact > 0f || rolloverTriggered) {
            racer.cleanRunTime = 0f
        }

        return StepPhysicsResult(
            wallImpact = wallImpact,
            pillarImpact = pillarImpact,
            pillarGrazing = pillarGrazing,
            pillarContactX = pillarContactX,
            pillarContactZ = pillarContactZ,
            obstacleImpact = obstacleImpact,
            obstacleKind = obstacleKind,
            onCurb = racer.onCurb,
            surfaceType = racer.surfaceType,
            rolloverTriggered = rolloverTriggered,
            rolloverBounce = rolloverBounce,
            slipSpeed = slipSpeed,
            landedImpactStrength = landedImpactStrength,
            brokenObstacleHits = brokenObstacleHits ?: emptyList(),
            brokenSignHits = brokenSignHits ?: emptyList()
        )
    }

    fun computeSnowballMeltState(lifeRemaining: Float): SnowballMeltVisualState {
        if (lifeRemaining > SNOWBALL_MELT_WARN_SEC) {
            return SnowballMeltVisualState(false, true, 0f, 0f, 1f, 1f, 0f, 0f, 0f)
        }
        val clamped = max(0f, lifeRemaining)
        val warnElapsed = SNOWBALL_MELT_WARN_SEC - clamped
        val meltRatio = (warnElapsed / SNOWBALL_MELT_WARN_SEC).coerceIn(0f, 1f)
        val blinkWave = sin((warnElapsed * 10f + warnElapsed * warnElapsed * 5f) * PI.toFloat())
        val blinkVisible = blinkWave >= -0.22f
        val blinkPulse = 0.5f + 0.5f * blinkWave
        val snowScaleY = max(0.05f, 1f - meltRatio.pow(0.85f) * 0.95f)
        val snowScaleXZ = max(0.16f, 1f + sin(meltRatio * PI.toFloat() * 0.45f) * 0.16f - meltRatio * meltRatio * 0.84f)
        val iceSinkY = -1.28f * meltRatio
        val puddleScale = 0.25f + 1.45f * (1f - (1f - meltRatio).pow(2.2f))
        val puddleOpacity = if (meltRatio < 0.35f) (meltRatio / 0.35f) * 0.68f
        else 0.68f * max(0f, 1f - (meltRatio - 0.35f) / 0.65f)
        return SnowballMeltVisualState(true, blinkVisible, blinkPulse, meltRatio, snowScaleXZ, snowScaleY, iceSinkY, puddleScale, puddleOpacity)
    }

    fun addPowerUpToSlot(racer: RacerState, powerUp: PowerUpType): Boolean {
        val maxSlots = if (racer.isPolice) 1 else 3
        if (racer.isPolice) {
            racer.slots[1] = null; racer.slots[2] = null
            racer.slotCharges[1] = 0; racer.slotCharges[2] = 0
            racer.slotExpireTimers[1] = 0f; racer.slotExpireTimers[2] = 0f
            racer.activeSlot = 0
        }
        // Fill middle slot (1) first for regular racers, then left (0), then right (2)
        val fillOrder = if (racer.isPolice) intArrayOf(0) else intArrayOf(1, 0, 2)
        for (i in fillOrder) {
            if (i >= maxSlots) continue
            if (racer.slots[i] == null) {
                racer.slots[i] = powerUp
                racer.slotCharges[i] = if (powerUp == PowerUpType.BOLT) 3 else 1
                racer.slotExpireTimers[i] = if (powerUp == PowerUpType.SNOWBALL) SNOWBALL_EXPIRY_SEC else 0f
                if (racer.slots[racer.activeSlot] == null) racer.activeSlot = i
                return true
            }
        }
        return false
    }

    fun cycleActiveSlot(racer: RacerState, direction: Int = 1) {
        if (racer.isPolice) {
            racer.activeSlot = 0
            return
        }
        val stepDir = if (direction < 0) -1 else 1
        for (step in 1..3) {
            val next = ((racer.activeSlot + stepDir * step) % 3 + 3) % 3
            if (racer.slots[next] != null) {
                racer.activeSlot = next
                return
            }
        }
        racer.activeSlot = ((racer.activeSlot + stepDir) % 3 + 3) % 3
    }

    fun consumeActiveSlot(racer: RacerState): PowerUpType? {
        val maxSlots = if (racer.isPolice) 1 else 3
        var slotIdx = if (racer.isPolice) 0 else racer.activeSlot
        if (racer.slots[slotIdx] == null) {
            slotIdx = (0 until maxSlots).firstOrNull { racer.slots[it] != null } ?: return null
        }
        val item = racer.slots[slotIdx]!!
        val currentCharges = if (racer.slotCharges[slotIdx] > 0) racer.slotCharges[slotIdx]
        else if (item == PowerUpType.BOLT) 3 else 1
        val remaining = currentCharges - 1
        racer.slotCharges[slotIdx] = max(0, remaining)
        if (remaining <= 0) {
            racer.slots[slotIdx] = null
            racer.slotCharges[slotIdx] = 0
            racer.slotExpireTimers[slotIdx] = 0f
            var foundNext = false
            for (step in 1..maxSlots) {
                val next = (slotIdx + step) % maxSlots
                if (racer.slots[next] != null) {
                    racer.activeSlot = next
                    foundNext = true
                    break
                }
            }
            if (!foundNext) racer.activeSlot = if (racer.isPolice) 0 else 1
        }
        return item
    }

    fun tickRacerSlotTimers(racer: RacerState, dt: Float): List<PowerUpType> {
        val expired = mutableListOf<PowerUpType>()
        val maxSlots = if (racer.isPolice) 1 else 3
        for (i in 0 until maxSlots) {
            val item = racer.slots[i]
            if (item == null || racer.slotExpireTimers[i] <= 0f) {
                if (item == null) racer.slotExpireTimers[i] = 0f
                continue
            }
            racer.slotExpireTimers[i] = max(0f, racer.slotExpireTimers[i] - dt)
            if (racer.slotExpireTimers[i] <= 0f) {
                expired.add(item)
                racer.slots[i] = null
                racer.slotCharges[i] = 0
                racer.slotExpireTimers[i] = 0f
                if (racer.activeSlot == i) {
                    var foundNext = false
                    for (step in 1..maxSlots) {
                        val next = (i + step) % maxSlots
                        if (racer.slots[next] != null) {
                            racer.activeSlot = next
                            foundNext = true
                            break
                        }
                    }
                    if (!foundNext) racer.activeSlot = if (racer.isPolice) 0 else 1
                }
            }
        }
        return expired
    }

    fun resetPoliceBoostState() {
        policeBoostActiveElapsed.clear()
    }

    fun stepPoliceCatchupBoost(police: RacerState, target: RacerState?, dt: Float): PoliceBoostStepResult {
        val safeDt = max(0f, dt)
        police.policeBoostCooldown = max(0f, police.policeBoostCooldown - safeDt)
        val canPursue = police.isPolice && police.policeBehavior == PoliceBehavior.PURSUIT &&
            police.wreckTimer <= 0f && target != null && target.wreckTimer <= 0f && !target.finished
        if (!canPursue || target == null) {
            if (police.policeBoosting) {
                police.policeBoosting = false
                police.policeBoostCooldown = POLICE_BOOST_COOLDOWN_SEC
                policeBoostActiveElapsed.remove(police.id)
                return PoliceBoostStepResult(ended = true)
            }
            return PoliceBoostStepResult()
        }
        val dist = hypot(target.x - police.x, target.z - police.z)
        val alongGap = target.totalDistance - police.totalDistance
        if (police.policeBoosting) {
            val elapsed = (policeBoostActiveElapsed[police.id] ?: 0f) + safeDt
            policeBoostActiveElapsed[police.id] = elapsed
            if ((dist <= 16f && alongGap <= 14f) || elapsed >= 6.5f) {
                police.policeBoosting = false
                police.policeBoostCooldown = POLICE_BOOST_COOLDOWN_SEC
                police.boostTimer = min(police.boostTimer, 0.25f)
                policeBoostActiveElapsed.remove(police.id)
                return PoliceBoostStepResult(ended = true)
            }
            police.boostTimer = max(police.boostTimer, 0.45f)
            return PoliceBoostStepResult()
        }
        if ((alongGap > 28f || (dist > 34f && alongGap > 10f)) && police.policeBoostCooldown <= 0f) {
            police.policeBoosting = true
            police.boostTimer = max(police.boostTimer, 0.7f)
            policeBoostActiveElapsed[police.id] = 0f
            return PoliceBoostStepResult(triggered = true)
        }
        return PoliceBoostStepResult()
    }

    fun canSpawnAnimalOnTrack(spec: TrackSpec, progress: Float, allowExtra: Boolean = false): Boolean {
        if (!allowExtra && spec.theme != TrackTheme.SERRA_RASTRO) return false
        if (progress < 0.08f || progress > 0.88f) return false
        val inTunnel = spec.tunnelZones.any { progress >= it.start - 0.02f && progress <= it.end + 0.02f }
        val inViaduct = spec.viaductZones.any { progress >= it.start - 0.02f && progress <= it.end + 0.02f }
        return !inTunnel && !inViaduct
    }

    fun computeAnimalCrossingPlan(
        playerSpeed: Float,
        roadWidth: Float,
        playerLat: Float,
        lateralDir: Int,
        randWindow: Float = Random.nextFloat(),
        randLat: Float = Random.nextFloat()
    ): AnimalCrossingPlan {
        val halfW = roadWidth * 0.5f
        val crossWindowSec = 2.0f + randWindow.coerceIn(0f, 1f) * 1.15f
        val effectiveSpeed = max(14f, playerSpeed)
        val leadMeters = (effectiveSpeed * crossWindowSec).coerceIn(44f, 185f)
        val startLat = -lateralDir * (halfW + 2.2f)
        val interceptLat = (playerLat + (randLat.coerceIn(0f, 1f) - 0.5f) * 3.4f).coerceIn(-halfW * 0.65f, halfW * 0.65f)
        val crossingSpeed = (abs(interceptLat - startLat) / crossWindowSec).coerceIn(3.2f, 13.5f)
        return AnimalCrossingPlan(crossWindowSec, leadMeters, startLat, interceptLat, crossingSpeed)
    }

    fun launchAnimalFromImpact(animal: RuralAnimalState, carVx: Float, carVz: Float, carSpeed: Float) {
        animal.state = AnimalMotionState.LAUNCHED
        animal.intangible = true
        val spd = max(20f, carSpeed)
        val dirX = if (carSpeed > 0.5f) carVx / carSpeed else sin(animal.heading)
        val dirZ = if (carSpeed > 0.5f) carVz / carSpeed else cos(animal.heading)
        val sideX = -dirZ; val sideZ = dirX
        val sideSign = if (animal.dir != 0) animal.dir.sign else 1
        val launchSpd = max(26f, spd * 0.85f + 14f)
        val sideSpd = 9f + min(8f, spd * 0.16f)
        animal.vx = dirX * launchSpd + sideX * sideSign * sideSpd
        animal.vz = dirZ * launchSpd + sideZ * sideSign * sideSpd
        animal.vy = 11.5f + min(7.5f, spd * 0.14f)
        animal.airY = max(0.2f, animal.airY)
        animal.tumbleVelX = 7.5f
        animal.tumbleVelZ = sideSign * 10.5f
        animal.heading = atan2(animal.vx, animal.vz)
    }

    fun stepLaunchedOrFleeingAnimal(
        animal: RuralAnimalState,
        groundY: Float,
        roadRx: Float,
        roadRz: Float,
        roadLat: Float,
        dt: Float
    ) {
        val safeDt = dt.coerceIn(0.001f, 0.05f)
        if (animal.state == AnimalMotionState.LAUNCHED) {
            animal.vy -= 26f * safeDt
            animal.x += animal.vx * safeDt
            animal.z += animal.vz * safeDt
            val damp = exp(-0.55f * safeDt)
            animal.vx *= damp; animal.vz *= damp
            animal.airY += animal.vy * safeDt
            animal.tumbleX += animal.tumbleVelX * safeDt
            animal.tumbleZ += animal.tumbleVelZ * safeDt
            animal.y = groundY
            if (animal.airY <= 0f) {
                animal.airY = 0f; animal.vy = 0f
                animal.tumbleX = 0f; animal.tumbleZ = 0f
                animal.tumbleVelX = 0f; animal.tumbleVelZ = 0f
                animal.state = AnimalMotionState.FLEEING
                animal.intangible = true
                animal.lat = roadLat
                animal.dir = if (roadLat >= 0f) 1 else -1
                animal.speed = 16.5f
                animal.heading = atan2(roadRx * animal.dir, roadRz * animal.dir)
            }
            return
        }
        if (animal.state == AnimalMotionState.FLEEING) {
            animal.intangible = true; animal.airY = 0f; animal.tumbleX = 0f; animal.tumbleZ = 0f
            val fleeDir = if (animal.dir != 0) animal.dir.sign else 1
            val fleeStep = max(14f, animal.speed) * safeDt
            animal.lat += fleeDir * fleeStep
            animal.x += roadRx * fleeDir * fleeStep
            animal.z += roadRz * fleeDir * fleeStep
            animal.y = groundY
            animal.heading = atan2(roadRx * fleeDir, roadRz * fleeDir)
        }
    }

    fun selectShuntTarget(
        shooter: RacerState,
        racers: List<RacerState>,
        track: BuiltTrack,
        backward: Boolean = false,
        maxRange: Float = 230f,
        maxSightDist: Float = 135f
    ): RacerState? {
        if (shooter.isPolice && shooter.policeTargetId != null) {
            return racers.firstOrNull { it.id == shooter.policeTargetId && it.wreckTimer <= 0f && !it.finished }
        }
        val totalLen = track.totalLength
        val isP2P = track.isPointToPoint
        val sfx = sin(shooter.heading); val sfz = cos(shooter.heading)
        val srx = cos(shooter.heading); val srz = -sin(shooter.heading)
        val sightMaxDist = min(maxRange, maxSightDist)
        val sightHalfWidth = track.roadWidth * 0.65f
        val eligible = racers.filter { it.id != shooter.id && !it.isPolice && it.wreckTimer <= 0f && !it.finished }
        if (eligible.isEmpty()) return null

        fun alongDist(other: RacerState): Float {
            var dProg = other.progress - shooter.progress
            if (!isP2P) {
                if (dProg > 0.5f) dProg -= 1f
                if (dProg < -0.5f) dProg += 1f
            }
            return dProg * totalLen
        }

        if (backward) {
            var bestBack: RacerState? = null
            var bestBackDist = Float.POSITIVE_INFINITY
            for (other in eligible) {
                val ad = alongDist(other)
                if (ad < -2f && -ad < maxRange && -ad < bestBackDist) {
                    bestBackDist = -ad; bestBack = other
                }
            }
            if (bestBack != null) return bestBack
            return eligible.filter { it.rank > shooter.rank }.minByOrNull { it.rank }
        }

        var visibleBest: RacerState? = null
        var visibleBestDist = Float.POSITIVE_INFINITY
        for (other in eligible) {
            val dx = other.x - shooter.x; val dz = other.z - shooter.z
            val dist = hypot(dx, dz)
            if (dist < 1f || dist > sightMaxDist) continue
            val fwdDist = dx * sfx + dz * sfz
            val latOff = abs(dx * srx + dz * srz)
            val dot = fwdDist / dist
            if (dot > 0.68f && fwdDist > 2f && latOff <= sightHalfWidth && dist < visibleBestDist) {
                visibleBestDist = dist; visibleBest = other
            }
        }
        if (visibleBest != null) return visibleBest

        if (shooter.rank > 1) {
            val ahead = eligible.filter { it.rank > 0 && it.rank < shooter.rank }.maxByOrNull { it.rank }
            if (ahead != null) return ahead
        }

        var bestAhead: RacerState? = null
        var bestAheadDist = Float.POSITIVE_INFINITY
        for (other in eligible) {
            val ad = alongDist(other)
            if (ad > 2f && ad < maxRange && ad < bestAheadDist) {
                bestAheadDist = ad; bestAhead = other
            }
        }
        return bestAhead
    }

    fun computeShuntSpeedProfile(shooterSpeedUnits: Float, targetSpeedUnits: Float = shooterSpeedUnits): ShuntSpeedProfile {
        val safeShooter = max(0f, shooterSpeedUnits)
        val safeTarget = max(safeShooter, targetSpeedUnits)
        val minInitial = SHUNT_MIN_INITIAL_KMH / SPEED_UNITS_TO_KMH
        val launchBonus = SHUNT_LAUNCH_BONUS_KMH / SPEED_UNITS_TO_KMH
        val targetBonus = SHUNT_TARGET_BONUS_KMH / SPEED_UNITS_TO_KMH
        val initialSpeed = max(minInitial, safeShooter + launchBonus)
        val targetSpeed = max(initialSpeed + 1f, safeTarget + targetBonus)
        return ShuntSpeedProfile(initialSpeed, targetSpeed)
    }

    fun stepShuntProgressiveSpeed(currentSpeed: Float, targetSpeed: Float, dt: Float): Float {
        if (currentSpeed >= targetSpeed || dt <= 0f) return targetSpeed
        return min(targetSpeed, currentSpeed + SHUNT_PROGRESSIVE_ACCEL_UNITS * dt)
    }

    fun stepStraightProjectile(
        proj: ProjectileState,
        track: BuiltTrack,
        dt: Float,
        hoverHeight: Float = 1.0f
    ): Boolean {
        val len = hypot(proj.dirX, proj.dirZ).let { if (it > 1e-4f) it else 1f }
        val nx = proj.dirX / len; val nz = proj.dirZ / len
        proj.vx = nx * proj.speed; proj.vz = nz * proj.speed
        proj.x += proj.vx * dt; proj.z += proj.vz * dt
        val postProj = TrackMath.projectPointToTrack(track, proj.x, proj.z, proj.trackIndex)
        proj.trackIndex = postProj.index
        proj.y = postProj.nearestY + hoverHeight
        proj.heading = atan2(nx, nz)
        return abs(postProj.lateralOffset) > track.roadWidth * 0.5f + 3.8f
    }

    /**
     * Precision predictive homing for Bolt plasma shots within 150m.
     * Tracks the locked target smoothly around curves and lane changes so shots reliably connect.
     */
    fun stepHomingBoltProjectile(
        proj: ProjectileState,
        track: BuiltTrack,
        target: RacerState?,
        dt: Float,
        hoverHeight: Float = 1.0f
    ): Boolean {
        if (target == null) return stepStraightProjectile(proj, track, dt, hoverHeight)
        val rawDx = target.x - proj.x
        val rawDz = target.z - proj.z
        val dist = hypot(rawDx, rawDz)
        if (dist > 175f) return stepStraightProjectile(proj, track, dt, hoverHeight)
        // Predictive intercept lead capped tightly so agile weaves never shake the Bolt off
        val leadT = (dist / max(proj.speed, 60f)).coerceIn(0f, 0.35f)
        val aimX = target.x + target.vx * leadT
        val aimZ = target.z + target.vz * leadT
        val dx = aimX - proj.x
        val dz = aimZ - proj.z
        val len = hypot(dx, dz).let { if (it > 1e-4f) it else 1f }
        val wantX = dx / len
        val wantZ = dz / len
        // High-gain angular tracking so Bolt curves aggressively onto locked targets within 150m
        val steerBlend = min(1f, 18.0f * dt)
        val mx = proj.dirX + (wantX - proj.dirX) * steerBlend
        val mz = proj.dirZ + (wantZ - proj.dirZ) * steerBlend
        val mLen = hypot(mx, mz).let { if (it > 1e-4f) it else 1f }
        proj.dirX = mx / mLen
        proj.dirZ = mz / mLen
        proj.vx = proj.dirX * proj.speed
        proj.vz = proj.dirZ * proj.speed
        proj.x += proj.vx * dt
        proj.z += proj.vz * dt
        val postProj = TrackMath.projectPointToTrack(track, proj.x, proj.z, proj.trackIndex)
        proj.trackIndex = postProj.index
        val targetY = target.y + target.airHeight + hoverHeight
        val yBlend = min(1f, 12.0f * dt)
        val baseY = postProj.nearestY + hoverHeight
        proj.y = if (dist < 40f) proj.y + (targetY - proj.y) * yBlend else baseY
        proj.heading = atan2(proj.dirX, proj.dirZ)
        return false
    }

    fun stepTrackFollowingProjectile(
        proj: ProjectileState,
        track: BuiltTrack,
        target: RacerState?,
        dt: Float,
        hoverHeight: Float = 1.15f,
        lateralSeekRate: Float = 5.6f
    ) {
        val curProj = TrackMath.projectPointToTrack(track, proj.x, proj.z, proj.trackIndex)
        proj.trackIndex = curProj.index
        val maxOffset = track.roadWidth * 0.48f
        var desiredOffset = curProj.lateralOffset * 0.85f
        if (target != null) {
            val tgtProj = TrackMath.projectPointToTrack(track, target.x, target.z, target.trackIndex)
            desiredOffset = tgtProj.lateralOffset.coerceIn(-maxOffset, maxOffset)
        }
        val clampedOffset = (curProj.lateralOffset + (desiredOffset - curProj.lateralOffset) * min(1f, lateralSeekRate * dt))
            .coerceIn(-maxOffset, maxOffset)
        val dir = if (proj.backward) -1 else 1
        val rawAhead = curProj.index + dir * 3
        val aheadIdx = if (track.isPointToPoint) rawAhead.coerceIn(0, track.samples.size - 1)
        else ((rawAhead % track.samples.size) + track.samples.size) % track.samples.size
        val aheadSample = track.samples[aheadIdx]
        var aimX = aheadSample.x + aheadSample.rx * clampedOffset
        var aimZ = aheadSample.z + aheadSample.rz * clampedOffset

        if (target != null) {
            val tdx = target.x - proj.x; val tdz = target.z - proj.z
            val tDist = hypot(tdx, tdz)
            val curSample = track.samples[curProj.index]
            val curFwdDot = (tdx * curSample.tx + tdz * curSample.tz) * dir
            if (tDist < 24f && curFwdDot > -2.5f) {
                aimX = target.x; aimZ = target.z
            }
        }
        val dx = aimX - proj.x; val dz = aimZ - proj.z
        val len = hypot(dx, dz).let { if (it > 1e-4f) it else 1f }
        val dirX = dx / len; val dirZ = dz / len
        proj.vx = dirX * proj.speed; proj.vz = dirZ * proj.speed
        proj.x += proj.vx * dt; proj.z += proj.vz * dt
        val postProj = TrackMath.projectPointToTrack(track, proj.x, proj.z, curProj.index)
        proj.trackIndex = postProj.index
        proj.y = postProj.nearestY + hoverHeight
        proj.heading = atan2(dirX, dirZ)
    }

    fun segmentPointDistSq(ax: Float, az: Float, bx: Float, bz: Float, px: Float, pz: Float): Float {
        val abx = bx - ax; val abz = bz - az
        val abLenSq = abx * abx + abz * abz
        if (abLenSq <= 0.00001f) {
            val dx = px - ax; val dz = pz - az
            return dx * dx + dz * dz
        }
        val t = (((px - ax) * abx + (pz - az) * abz) / abLenSq).coerceIn(0f, 1f)
        val cx = ax + abx * t; val cz = az + abz * t
        val dx = px - cx; val dz = pz - cz
        return dx * dx + dz * dz
    }

    private data class SpineClosest(val c1x: Float, val c1z: Float, val c2x: Float, val c2z: Float, val s: Float, val t: Float)

    private fun closestPointsBetweenSpines(
        ax: Float, az: Float, aFwdX: Float, aFwdZ: Float,
        bx: Float, bz: Float, bFwdX: Float, bFwdZ: Float,
        halfSpine: Float
    ): SpineClosest {
        val p1x = ax - aFwdX * halfSpine; val p1z = az - aFwdZ * halfSpine
        val d1x = aFwdX * halfSpine * 2f; val d1z = aFwdZ * halfSpine * 2f
        val p2x = bx - bFwdX * halfSpine; val p2z = bz - bFwdZ * halfSpine
        val d2x = bFwdX * halfSpine * 2f; val d2z = bFwdZ * halfSpine * 2f
        val rx = p1x - p2x; val rz = p1z - p2z
        val aLen = d1x * d1x + d1z * d1z
        val eLen = d2x * d2x + d2z * d2z
        val f = d2x * rx + d2z * rz
        val c = d1x * rx + d1z * rz
        val bDot = d1x * d2x + d1z * d2z
        val denom = aLen * eLen - bDot * bDot
        var u = if (denom > 1e-6f) ((bDot * f - c * eLen) / denom).coerceIn(0f, 1f) else 0.5f
        var v = (bDot * u + f) / (if (eLen != 0f) eLen else 1f)
        if (v < 0f) {
            v = 0f; u = (-c / (if (aLen != 0f) aLen else 1f)).coerceIn(0f, 1f)
        } else if (v > 1f) {
            v = 1f; u = ((bDot - c) / (if (aLen != 0f) aLen else 1f)).coerceIn(0f, 1f)
        }
        return SpineClosest(p1x + u * d1x, p1z + u * d1z, p2x + v * d2x, p2z + v * d2z, u * 2f - 1f, v * 2f - 1f)
    }

    fun resolveRacerPairCollision(a: RacerState, b: RacerState): PairCollisionResult {
        if (a.wreckTimer > 0f || b.wreckTimer > 0f || a.loopFalling || b.loopFalling || a.finished || b.finished) return PairCollisionResult()
        val cdx = b.x - a.x; val cdz = b.z - a.z
        val centerDistSq = cdx * cdx + cdz * cdz
        if (centerDistSq > 28f) return PairCollisionResult()
        if (abs(a.airHeight - b.airHeight) > 1.35f) return PairCollisionResult()
        if (abs((a.y + a.airHeight) - (b.y + b.airHeight)) > 3.2f) return PairCollisionResult()

        val radius = 1.05f; val minDist = radius * 2f; val halfSpine = 1.25f
        val aFwdX = sin(a.heading); val aFwdZ = cos(a.heading)
        val bFwdX = sin(b.heading); val bFwdZ = cos(b.heading)
        val spine = closestPointsBetweenSpines(a.x, a.z, aFwdX, aFwdZ, b.x, b.z, bFwdX, bFwdZ, halfSpine)
        val dx = spine.c2x - spine.c1x; val dz = spine.c2z - spine.c1z
        val dist = hypot(dx, dz)
        if (dist >= minDist) return PairCollisionResult()

        val centerDist = sqrt(centerDistSq).let { if (it > 0.001f) it else 0.001f }
        val cNx = cdx / centerDist; val cNz = cdz / centerDist
        var bestNx = cNx; var bestNz = cNz
        if (dist > 0.08f && dx * cNx + dz * cNz > 0.15f) {
            bestNx = dx / dist; bestNz = dz / dist
        }
        val mA = if (a.massKg > 0f) a.massKg else 1300f
        val mB = if (b.massKg > 0f) b.massKg else 1300f
        val invA = 1f / mA; val invB = 1f / mB; val invSum = invA + invB
        val overlap = max(0.05f, minDist - dist)
        a.x -= bestNx * overlap * (invA / invSum)
        a.z -= bestNz * overlap * (invA / invSum)
        b.x += bestNx * overlap * (invB / invSum)
        b.z += bestNz * overlap * (invB / invSum)

        val rvx = b.vx - a.vx; val rvz = b.vz - a.vz
        val velAlongNormal = rvx * bestNx + rvz * bestNz
        val velAlongCenter = rvx * cNx + rvz * cNz
        val closingNormal = if (velAlongNormal < 0f) velAlongNormal else velAlongCenter
        if (closingNormal >= -0.05f) return PairCollisionResult()

        val impactSpeed = abs(closingNormal)
        val aSpeed = hypot(a.vx, a.vz); val bSpeed = hypot(b.vx, b.vz)
        val centerABehindB = bFwdX * cNx + bFwdZ * cNz > 0.48f && aFwdX * cNx + aFwdZ * cNz > 0.38f
        val spineABehindB = spine.s > 0.3f && spine.t < -0.3f && bFwdX * bestNx + bFwdZ * bestNz > 0.42f
        val aHitB = (centerABehindB || spineABehindB) && aSpeed > bSpeed + 1.2f

        val centerBBehindA = -(aFwdX * cNx + aFwdZ * cNz) > 0.48f && -(bFwdX * cNx + bFwdZ * cNz) > 0.38f
        val spineBBehindA = spine.t > 0.3f && spine.s < -0.3f && -(aFwdX * bestNx + aFwdZ * bestNz) > 0.42f
        val bHitA = (centerBBehindA || spineBBehindA) && bSpeed > aSpeed + 1.2f

        var rearEndedId: String? = null
        var attackerId: String? = null
        var rolloverId: String? = null
        var rolloverAttackerIsA = false

        if (aHitB || bHitA) {
            val attacker = if (aHitB) a else b
            val victim = if (aHitB) b else a
            val attSpeed = if (aHitB) aSpeed else bSpeed
            val vicSpeed = if (aHitB) bSpeed else aSpeed
            val closing = max(0f, attSpeed - vicSpeed)
            val mAtt = if (attacker.massKg > 0f) attacker.massKg else 1300f
            val mVic = if (victim.massKg > 0f) victim.massKg else 1300f
            val vicOverAtt = (mVic / mAtt).coerceIn(0.65f, 1.55f)
            val attOverVic = (mAtt / mVic).coerceIn(0.65f, 1.55f)
            rearEndedId = victim.id; attackerId = attacker.id

            // Blur-style meaty mass-preserving rear shunt impulse (no snapping into reverse)
            val preAFwd = a.vx * aFwdX + a.vz * aFwdZ
            val preBFwd = b.vx * bFwdX + b.vz * bFwdZ
            val restitution = 0.24f
            val jRear = (-(1f + restitution) * closingNormal) / invSum
            a.vx -= bestNx * jRear * invA; a.vz -= bestNz * jRear * invA
            b.vx += bestNx * jRear * invB; b.vz += bestNz * jRear * invB

            // Modest energy absorption into crumple/friction
            val attDamp = min(0.12f, (closing / 50f) * 0.10f * vicOverAtt)
            attacker.vx *= 1f - attDamp; attacker.vz *= 1f - attDamp
            preventReverseOnImpact(a, aFwdX, aFwdZ, preAFwd)
            preventReverseOnImpact(b, bFwdX, bFwdZ, preBFwd)
            attacker.speed = hypot(attacker.vx, attacker.vz)
            victim.speed = hypot(victim.vx, victim.vz)
            victim.longitudinalG = min(1.4f, 0.50f + closing * 0.028f)
            attacker.longitudinalG = -min(1.4f, 0.55f + closing * 0.03f)

            val attRx = cos(attacker.heading); val attRz = -sin(attacker.heading)
            val latSign = sign((attacker.x - victim.x) * attRx + (attacker.z - victim.z) * attRz).let { if (it == 0f) 1f else it }
            if (closing > 6.5f) {
                victim.angularVel += -latSign * min(0.68f, closing * 0.024f)
                victim.hitStunTimer = max(victim.hitStunTimer, min(0.44f, 0.18f + closing * 0.011f))
                victim.hitFlashTimer = max(victim.hitFlashTimer, 0.16f)
                attacker.hitStunTimer = max(attacker.hitStunTimer, min(0.32f, 0.12f + closing * 0.008f))
            }

            val pitchInt = min(1.45f, 0.48f + closing / 14f)
            if (attacker.bumpCooldown <= 0f) {
                triggerPitch(attacker, 1f, pitchInt)
                triggerBump(attacker, latSign, min(1.2f, 0.42f + closing / 18f))
                attacker.bumpCooldown = 0.14f
            }
            if (victim.bumpCooldown <= 0f) {
                triggerPitch(victim, -1f, pitchInt * 0.90f)
                triggerBump(victim, -latSign, min(1.05f, 0.35f + closing / 20f))
                victim.bumpCooldown = 0.14f
            }
            if (closing > 6.0f) {
                applyDamageToRacer(attacker, min(20f, closing * 0.55f * vicOverAtt))
                applyDamageToRacer(victim, min(18f, closing * 0.48f * max(0.65f, attOverVic)))
            }
        } else {
            val isSideRub = abs(aFwdX * bestNx + aFwdZ * bestNz) < 0.62f &&
                abs(bFwdX * bestNx + bFwdZ * bestNz) < 0.62f &&
                impactSpeed < 16f
            val preAFwd = a.vx * aFwdX + a.vz * aFwdZ
            val preBFwd = b.vx * bFwdX + b.vz * bFwdZ
            val restitution = if (isSideRub) 0.18f else 0.24f
            val jImpulse = (-(1f + restitution) * closingNormal) / invSum
            a.vx -= bestNx * jImpulse * invA; a.vz -= bestNz * jImpulse * invA
            b.vx += bestNx * jImpulse * invB; b.vz += bestNz * jImpulse * invB

            val aInto = max(0f, a.vx * bestNx + a.vz * bestNz)
            val bInto = max(0f, -(b.vx * bestNx + b.vz * bestNz))
            val massRatioA = (mB / mA).coerceIn(0.68f, 1.38f)
            val massRatioB = (mA / mB).coerceIn(0.68f, 1.38f)
            val aDrag = if (isSideRub) {
                min(0.035f, (impactSpeed / 34f) * 0.030f * massRatioA)
            } else {
                min(0.16f, (impactSpeed / 34f) * massRatioA * (if (aInto >= bInto) 0.16f else 0.09f))
            }
            val bDrag = if (isSideRub) {
                min(0.035f, (impactSpeed / 34f) * 0.030f * massRatioB)
            } else {
                min(0.16f, (impactSpeed / 34f) * massRatioB * (if (bInto > aInto) 0.16f else 0.09f))
            }
            a.vx *= 1f - aDrag; a.vz *= 1f - aDrag
            b.vx *= 1f - bDrag; b.vz *= 1f - bDrag
            preventReverseOnImpact(a, aFwdX, aFwdZ, preAFwd)
            preventReverseOnImpact(b, bFwdX, bFwdZ, preBFwd)
            a.speed = hypot(a.vx, a.vz); b.speed = hypot(b.vx, b.vz)

            val aSideCross = aFwdX * bestNz - aFwdZ * bestNx
            val bSideCross = bFwdX * bestNz - bFwdZ * bestNx
            val yawKick = if (isSideRub) min(0.22f, impactSpeed * 0.012f) else min(0.62f, impactSpeed * 0.022f)
            val sA = (aSideCross * spine.s).let { if (it == 0f) 1f else sign(it) }
            val sB = (bSideCross * spine.t).let { if (it == 0f) 1f else sign(it) }
            a.angularVel -= sA * yawKick * max(0.32f, invA / invSum)
            b.angularVel += sB * yawKick * max(0.32f, invB / invSum)

            if (!isSideRub && impactSpeed > 10.5f) {
                val stunDur = min(0.36f, 0.16f + (impactSpeed - 10.5f) * 0.012f)
                a.hitStunTimer = max(a.hitStunTimer, stunDur)
                b.hitStunTimer = max(b.hitStunTimer, stunDur)
                a.hitFlashTimer = max(a.hitFlashTimer, 0.12f)
                b.hitFlashTimer = max(b.hitFlashTimer, 0.12f)
                a.cleanRunTime = 0f; b.cleanRunTime = 0f
            }
            if (impactSpeed > 2.4f) {
                val aRx = cos(a.heading); val aRz = -sin(a.heading)
                val bRx = cos(b.heading); val bRz = -sin(b.heading)
                val aLatSign = sign(-(bestNx * aRx + bestNz * aRz)).let { if (it == 0f) 1f else it }
                val bLatSign = sign(bestNx * bRx + bestNz * bRz).let { if (it == 0f) -1f else it }
                val baseStr = if (isSideRub) min(0.55f, impactSpeed / 16f) else min(1.25f, impactSpeed / 12f)
                if (a.bumpCooldown <= 0f) { triggerBump(a, aLatSign, baseStr * massRatioA); a.bumpCooldown = 0.16f }
                if (b.bumpCooldown <= 0f) { triggerBump(b, bLatSign, baseStr * massRatioB); b.bumpCooldown = 0.16f }
            }
            if (!isSideRub && impactSpeed > 32f) {
                val aRel = impactSpeed * (mB / mA); val bRel = impactSpeed * (mA / mB)
                if (aRel > 38f && a.rolloverTimer <= 0f) {
                    if (triggerRollover(a, -sign(if (aSideCross == 0f) 1f else aSideCross), aRel)) {
                        rolloverId = a.id; rolloverAttackerIsA = false
                    }
                } else if (bRel > 38f && b.rolloverTimer <= 0f) {
                    if (triggerRollover(b, sign(if (bSideCross == 0f) 1f else bSideCross), bRel)) {
                        rolloverId = b.id; rolloverAttackerIsA = true
                    }
                }
            }
            if (!isSideRub && impactSpeed > 10.5f) {
                val dmg = min(20f, (impactSpeed - 8.5f) * 0.52f)
                applyDamageToRacer(a, dmg * massRatioA)
                applyDamageToRacer(b, dmg * massRatioB)
            }
        }
        sanitizeRacerFiniteState(a)
        sanitizeRacerFiniteState(b)
        return PairCollisionResult(
            collided = true,
            impactSpeed = impactSpeed,
            rearEndedId = rearEndedId,
            attackerId = attackerId,
            contactX = (spine.c1x + spine.c2x) * 0.5f,
            contactZ = (spine.c1z + spine.c2z) * 0.5f,
            rolloverId = rolloverId,
            rolloverAttackerIsA = rolloverAttackerIsA
        )
    }

    fun createTrafficPhysicsState(
        id: Int,
        track: BuiltTrack,
        sampleIndex: Int,
        laneOffset: Float,
        baseSpeed: Float,
        spec: CarSpec,
        colorHex: Int
    ): TrafficPhysicsState {
        val clampedIdx = sampleIndex.coerceIn(0, track.samples.size - 1)
        val s = track.samples[clampedIdx]
        val x = s.x + s.rx * laneOffset
        val z = s.z + s.rz * laneOffset
        val heading = atan2(s.tx, s.tz)
        val massKg = ((STYLE_BASE_MASS[spec.bodyStyle] ?: 1000f) + spec.stats.armor * 1.1f).roundToInt().toFloat()
        val maxHp = (62f + (spec.stats.armor / 100f) * 38f).roundToInt().toFloat()
        return TrafficPhysicsState(
            id = id, spec = spec, colorHex = colorHex,
            arcDistance = s.arcLength, trackIndex = clampedIdx, laneOffset = laneOffset,
            baseSpeed = baseSpeed, speed = baseSpeed,
            x = x, y = s.y, z = z, vx = s.tx * baseSpeed, vz = s.tz * baseSpeed,
            heading = heading, slopePitch = -asin(s.ty.coerceIn(-0.28f, 0.28f)),
            hp = maxHp, maxHp = maxHp, massKg = massKg
        )
    }

    fun stepStreetTrafficUnit(tc: TrafficPhysicsState, track: BuiltTrack, dt: Float): Boolean {
        val safeDt = dt.coerceIn(0.001f, 0.05f)
        val totalLen = max(10f, track.totalLength)
        val isP2P = track.isPointToPoint
        val halfRoad = track.roadWidth * 0.5f
        var respawned = false

        if (tc.hitCooldown > 0f) tc.hitCooldown = max(0f, tc.hitCooldown - safeDt)
        if (tc.hitFlashTimer > 0f) tc.hitFlashTimer = max(0f, tc.hitFlashTimer - safeDt)
        if (tc.stunTimer > 0f) tc.stunTimer = max(0f, tc.stunTimer - safeDt)

        if (tc.wreckTimer > 0f) {
            tc.wreckTimer = max(0f, tc.wreckTimer - safeDt)
            val damp = exp(-2.2f * safeDt)
            tc.vx *= damp; tc.vz *= damp
            tc.x += tc.vx * safeDt; tc.z += tc.vz * safeDt
            val proj = TrackMath.projectPointToTrack(track, tc.x, tc.z, tc.trackIndex)
            tc.trackIndex = proj.index; tc.y = proj.nearestY
            tc.rolloverAngleZ += 5.4f * safeDt; tc.rolloverAngleX += 2.8f * safeDt
            if (tc.wreckTimer == 0f) {
                tc.arcDistance = if (isP2P) min(totalLen - 120f, max(totalLen * 0.12f, tc.arcDistance + 180f))
                else (tc.arcDistance + 220f) % totalLen
                val pose = sampleTrackAtArcDistance(track, tc.arcDistance, tc.trackIndex)
                tc.trackIndex = pose.index
                tc.lateralShift = 0f; tc.lateralVel = 0f; tc.spinOffset = 0f; tc.spinVel = 0f
                tc.speed = tc.baseSpeed; tc.hp = tc.maxHp
                tc.bumpTiltZ = 0f; tc.bumpRollVel = 0f; tc.bumpPitchX = 0f; tc.bumpPitchVel = 0f
                tc.rolloverAngleZ = 0f; tc.rolloverAngleX = 0f
                tc.x = pose.x + pose.rx * tc.laneOffset; tc.z = pose.z + pose.rz * tc.laneOffset
                val spawnProj = TrackMath.projectPointToTrack(track, tc.x, tc.z, tc.trackIndex)
                tc.y = spawnProj.nearestY
                tc.heading = atan2(pose.tx, pose.tz)
                tc.slopePitch = -asin(spawnProj.ty.coerceIn(-0.28f, 0.28f))
                tc.vx = pose.tx * tc.speed; tc.vz = pose.tz * tc.speed
                respawned = true
            }
            return respawned
        }

        tc.bumpRollVel += (-tc.bumpTiltZ * 42f - tc.bumpRollVel * 7.5f) * safeDt
        tc.bumpTiltZ = (tc.bumpTiltZ + tc.bumpRollVel * safeDt).coerceIn(-0.24f, 0.24f)
        tc.bumpPitchVel += (-tc.bumpPitchX * 44f - tc.bumpPitchVel * 8.2f) * safeDt
        tc.bumpPitchX = (tc.bumpPitchX + tc.bumpPitchVel * safeDt).coerceIn(-0.2f, 0.2f)

        tc.spinVel *= exp(-5.0f * safeDt)
        tc.spinOffset = (tc.spinOffset * exp((if (tc.stunTimer > 0f) -1.4f else -4.2f) * safeDt) + tc.spinVel * safeDt).coerceIn(-1.4f, 1.4f)

        if (tc.stunTimer > 0f) tc.speed = max(3.5f, tc.speed * exp(-1.5f * safeDt))
        else tc.speed += (tc.baseSpeed - tc.speed) * min(1f, 2.2f * safeDt)

        tc.lateralVel *= exp(-4.6f * safeDt)
        tc.lateralShift += tc.lateralVel * safeDt
        if (tc.stunTimer <= 0f) tc.lateralShift *= exp(-2.4f * safeDt)
        val maxShiftLeft = halfRoad + 2.2f - tc.laneOffset
        val maxShiftRight = -(halfRoad + 2.2f) - tc.laneOffset
        if (tc.lateralShift > maxShiftLeft) {
            tc.lateralShift = maxShiftLeft; tc.lateralVel = min(0f, -tc.lateralVel * 0.35f)
        } else if (tc.lateralShift < maxShiftRight) {
            tc.lateralShift = maxShiftRight; tc.lateralVel = max(0f, -tc.lateralVel * 0.35f)
        }

        tc.arcDistance += tc.speed * safeDt
        var wrappedInstant = false
        if (isP2P) {
            if (tc.arcDistance >= totalLen * 0.87f) {
                tc.arcDistance = min(totalLen * 0.6f, totalLen * 0.08f + (tc.id % 5) * 45f)
                tc.lateralShift = 0f; tc.lateralVel = 0f; tc.spinOffset = 0f; tc.spinVel = 0f
                tc.speed = tc.baseSpeed; wrappedInstant = true
            }
        } else {
            tc.arcDistance = ((tc.arcDistance % totalLen) + totalLen) % totalLen
        }

        val pose = sampleTrackAtArcDistance(track, tc.arcDistance, tc.trackIndex)
        tc.trackIndex = pose.index
        val targetX = pose.x + pose.rx * (tc.laneOffset + tc.lateralShift)
        val targetZ = pose.z + pose.rz * (tc.laneOffset + tc.lateralShift)
        if (wrappedInstant) {
            tc.x = targetX; tc.z = targetZ
        } else {
            val posLerp = 1f - exp(-12f * safeDt)
            tc.x += (targetX - tc.x) * posLerp
            tc.z += (targetZ - tc.z) * posLerp
        }
        val proj = TrackMath.projectPointToTrack(track, tc.x, tc.z, tc.trackIndex)
        tc.trackIndex = proj.index
        tc.y = proj.nearestY
        tc.heading = TrackMath.normalizeAngle(atan2(pose.tx, pose.tz) + tc.spinOffset)
        tc.slopePitch = -asin(proj.ty.coerceIn(-0.28f, 0.28f))
        tc.vx = pose.tx * tc.speed + pose.rx * tc.lateralVel
        tc.vz = pose.tz * tc.speed + pose.rz * tc.lateralVel
        tc.wheelSpin += tc.speed * safeDt * 1.3f
        return false
    }

    fun resolveTrafficRacerCollision(tc: TrafficPhysicsState, racer: RacerState): TrafficRacerCollisionResult {
        if (tc.wreckTimer > 0f || racer.wreckTimer > 0f || tc.hitCooldown > 0f) return TrafficRacerCollisionResult()
        if (racer.airHeight > 1.35f) return TrafficRacerCollisionResult()

        val dx = racer.x - tc.x; val dz = racer.z - tc.z
        val distSq = dx * dx + dz * dz
        val minDist = 2.65f
        if (distSq >= minDist * minDist || distSq < 0.0001f) return TrafficRacerCollisionResult()

        val dist = sqrt(distSq)
        val nx = dx / dist; val nz = dz / dist
        val mR = if (racer.massKg > 0f) racer.massKg else 1250f
        val mT = if (tc.massKg > 0f) tc.massKg else 1000f
        val invR = 1f / mR; val invT = 1f / mT; val invSum = invR + invT
        val overlap = minDist - dist
        racer.x += nx * overlap * (invR / invSum); racer.z += nz * overlap * (invR / invSum)
        tc.x -= nx * overlap * (invT / invSum); tc.z -= nz * overlap * (invT / invSum)

        val rvx = racer.vx - tc.vx; val rvz = racer.vz - tc.vz
        val closingNormal = rvx * nx + rvz * nz
        val relSpeed = max(5f, hypot(rvx, rvz))
        val tcFwdX = sin(tc.heading); val tcFwdZ = cos(tc.heading)
        val tcRx = cos(tc.heading); val tcRz = -sin(tc.heading)

        val rFwdX = sin(racer.heading); val rFwdZ = cos(racer.heading)
        val preRFwd = racer.vx * rFwdX + racer.vz * rFwdZ
        val restitution = 0.22f
        val effectiveClosing = min(-2.5f, closingNormal)
        val j = (-(1f + restitution) * effectiveClosing) / invSum
        racer.vx += nx * j * invR; racer.vz += nz * j * invR
        val racerDrag = min(0.18f, (relSpeed / 52f) * (mT / mR) * 0.18f)
        racer.vx *= 1f - racerDrag; racer.vz *= 1f - racerDrag
        preventReverseOnImpact(racer, rFwdX, rFwdZ, preRFwd)
        racer.speed = hypot(racer.vx, racer.vz)

        val tcImpX = -nx * j * invT; val tcImpZ = -nz * j * invT
        val tcLatImp = tcImpX * tcRx + tcImpZ * tcRz
        val tcFwdImp = tcImpX * tcFwdX + tcImpZ * tcFwdZ
        val latPushSign = if (tcLatImp != 0f) sign(tcLatImp) else sign(-(nx * tcRx + nz * tcRz)).let { if (it == 0f) 1f else it }
        tc.lateralVel += latPushSign * max(4.5f, min(18f, abs(tcLatImp) * 1.15f + relSpeed * 0.18f))
        tc.lateralShift += latPushSign * 0.35f

        if (tcFwdImp > 2f) {
            tc.speed = min(tc.baseSpeed + 12f, tc.speed + min(8f, tcFwdImp * 0.45f))
            tc.bumpPitchVel -= 3.2f
        } else {
            tc.speed = max(4.5f, tc.speed * 0.62f - min(6f, abs(tcFwdImp) * 0.4f))
            tc.bumpPitchVel += 3.0f
        }
        tc.bumpRollVel += -latPushSign * min(6.0f, 2.5f + relSpeed * 0.14f)
        tc.spinVel += latPushSign * min(4.8f, 1.4f + relSpeed * 0.08f)
        tc.stunTimer = max(tc.stunTimer, min(1.15f, 0.45f + relSpeed * 0.02f))
        tc.hitFlashTimer = 0.24f
        tc.hitCooldown = 0.42f

        val npcDmg = min(85f, max(12f, relSpeed * 1.45f * max(0.75f, mR / mT)))
        tc.hp = max(0f, tc.hp - npcDmg)
        var trafficWrecked = false
        if (tc.hp <= 0f) {
            tc.wreckTimer = 1.65f
            tc.vx = tcFwdX * max(6f, tc.speed * 0.7f) + tcRx * tc.lateralVel
            tc.vz = tcFwdZ * max(6f, tc.speed * 0.7f) + tcRz * tc.lateralVel
            trafficWrecked = true
        }
        val rRx = cos(racer.heading); val rRz = -sin(racer.heading)
        val rLatSign = sign(-(nx * rRx + nz * rRz)).let { if (it == 0f) 1f else it }
        triggerBump(racer, rLatSign, min(1.2f, 0.45f + relSpeed * 0.025f))
        if (relSpeed > 4.5f) racer.cleanRunTime = 0f
        if (relSpeed > 9f) {
            racer.hitStunTimer = max(racer.hitStunTimer, 0.25f)
            applyDamageToRacer(racer, min(18f, relSpeed * 0.45f * min(1.3f, mT / mR)))
        }
        return TrafficRacerCollisionResult(true, relSpeed, trafficWrecked, (racer.x + tc.x) * 0.5f, (racer.z + tc.z) * 0.5f)
    }

    fun applyPoliceTrafficYielding(
        trafficCars: List<TrafficPhysicsState>,
        racers: List<RacerState>,
        track: BuiltTrack,
        dt: Float
    ) {
        if (trafficCars.isEmpty() || racers.isEmpty() || track.samples.isEmpty()) return
        val safeDt = dt.coerceIn(0.001f, 0.05f)
        val totalLen = max(10f, track.totalLength)
        val isP2P = track.isPointToPoint
        val samples = track.samples
        val n = samples.size
        val shoulderLane = max(2.1f, track.roadWidth * 0.5f - 1.35f)

        for (r in racers) {
            if (r.wreckTimer > 0f || Catalog.getBeetleSkin(r.carSpec) != BeetleSkin.POLICE) continue
            val rs = samples[r.trackIndex.coerceIn(0, n - 1)]
            val policeArc = rs.arcLength
            val policeLat = (r.x - rs.x) * rs.rx + (r.z - rs.z) * rs.rz
            for (tc in trafficCars) {
                if (tc.wreckTimer > 0f || tc.stunTimer > 0f) continue
                var arcDelta = tc.arcDistance - policeArc
                if (!isP2P) {
                    if (arcDelta < -totalLen * 0.5f) arcDelta += totalLen
                    else if (arcDelta > totalLen * 0.5f) arcDelta -= totalLen
                }
                if (arcDelta < -6f || arcDelta > 76f) continue
                val tcLat = tc.laneOffset + tc.lateralShift
                val latDiff = tcLat - policeLat
                if (abs(latDiff) > 6.2f) continue
                val yieldDir = if (abs(latDiff) >= 0.45f) (if (latDiff > 0f) 1 else -1) else (if (tcLat >= 0f) 1 else -1)
                val targetLat = yieldDir * shoulderLane
                val targetShift = targetLat - tc.laneOffset
                val shiftDiff = targetShift - tc.lateralShift
                val proximity = 1f - max(0f, arcDelta) / 82f
                val steerForce = (3.4f + proximity * 3.8f) * safeDt
                tc.lateralShift += shiftDiff * min(1f, steerForce)
                tc.lateralVel = (tc.lateralVel + shiftDiff * 4.2f * safeDt).coerceIn(-7.5f, 7.5f)
            }
        }
    }
}
