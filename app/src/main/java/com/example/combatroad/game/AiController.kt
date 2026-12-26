package com.example.combatroad.game

import com.example.combatroad.model.*
import kotlin.math.*
import kotlin.random.Random

data class AiDifficultyProfile(
    val level: DifficultyLevel,
    val label: String,
    val description: String,
    val throttleCap: Float,
    val cornerConfidence: Float,
    val lookaheadBase: Float,
    val brakeSafetyMargin: Float,
    val draftSeekStrength: Float,
    val overtakeAggression: Float,
    val defenseStrength: Float,
    val mineAvoidance: Float,
    val powerUpUseRate: Float,
    val smartWeaponUse: Boolean,
    val driftSkill: Float,
    val mistakeChancePerSec: Float,
    val mistakeSpread: Float
)

data class AiGridRoleSpec(
    val isRival: Boolean,
    val aiTier: AiTier,
    val aiPaceFactor: Float,
    val aiLearningRate: Float
)

data class AiHazardPos(
    val kind: PowerUpType,
    val x: Float,
    val z: Float,
    val targetId: String? = null
)

data class FirePowerUpCommand(
    val fire: Boolean = false,
    val backward: Boolean = false,
    val selectSlot: Int = -1
)

data class AiDecisionResult(
    val input: DriverInput,
    val firePowerUp: FirePowerUpCommand = FirePowerUpCommand()
)

object AiController {

    const val AI_SECTOR_COUNT = 8

    val AI_DIFFICULTY_PROFILES: Map<DifficultyLevel, AiDifficultyProfile> = mapOf(
        DifficultyLevel.AMADOR to AiDifficultyProfile(
            DifficultyLevel.AMADOR, "Fácil",
            "Ritmo tranquilo e acessível, freadas antecipadas e traçado limpo para corridas leves.",
            0.80f, 0.84f, 6.8f, 0.88f, 0.20f, 0.30f, 0.08f, 0.42f, 0.45f, false, 0.35f, 0.10f, 0.55f
        ),
        DifficultyLevel.PRO to AiDifficultyProfile(
            DifficultyLevel.PRO, "Médio",
            "Pilotos competitivos e técnicos: drift em curvas fechadas, disputas limpas e ritmo forte.",
            0.93f, 0.99f, 7.6f, 0.96f, 0.56f, 0.68f, 0.42f, 0.78f, 0.95f, true, 0.72f, 0.035f, 0.28f
        ),
        DifficultyLevel.LENDA to AiDifficultyProfile(
            DifficultyLevel.LENDA, "Difícil",
            "Desafio extremo: freadas no limite, drift agressivo com boost na saída e combate tático.",
            1.00f, 1.18f, 8.2f, 1.04f, 0.92f, 0.96f, 0.86f, 0.96f, 2.20f, true, 0.98f, 0.008f, 0.10f
        )
    )

    fun getAiDifficultyProfile(difficulty: DifficultyLevel): AiDifficultyProfile =
        AI_DIFFICULTY_PROFILES[difficulty] ?: AI_DIFFICULTY_PROFILES.getValue(DifficultyLevel.PRO)

    fun assignAiGridRole(
        aiIndex: Int,
        difficulty: DifficultyLevel,
        randomFn: () -> Float = { Random.nextFloat() }
    ): AiGridRoleSpec = when {
        aiIndex == 0 -> AiGridRoleSpec(
            isRival = true,
            aiTier = AiTier.RIVAL_MAIN,
            aiPaceFactor = when (difficulty) { DifficultyLevel.LENDA -> 1.00f; DifficultyLevel.PRO -> 0.96f; DifficultyLevel.AMADOR -> 0.85f },
            aiLearningRate = when (difficulty) { DifficultyLevel.LENDA -> 0.85f; DifficultyLevel.PRO -> 0.40f; DifficultyLevel.AMADOR -> 0.15f }
        )
        aiIndex == 1 -> AiGridRoleSpec(
            isRival = false,
            aiTier = AiTier.RIVAL_ELITE,
            aiPaceFactor = when (difficulty) { DifficultyLevel.LENDA -> 0.995f; DifficultyLevel.PRO -> 0.945f; DifficultyLevel.AMADOR -> 0.835f },
            aiLearningRate = when (difficulty) { DifficultyLevel.LENDA -> 0.72f; DifficultyLevel.PRO -> 0.34f; DifficultyLevel.AMADOR -> 0.12f }
        )
        aiIndex == 2 -> AiGridRoleSpec(
            isRival = false,
            aiTier = AiTier.RIVAL_CONTENDER,
            aiPaceFactor = when (difficulty) { DifficultyLevel.LENDA -> 0.985f; DifficultyLevel.PRO -> 0.93f; DifficultyLevel.AMADOR -> 0.82f },
            aiLearningRate = when (difficulty) { DifficultyLevel.LENDA -> 0.60f; DifficultyLevel.PRO -> 0.28f; DifficultyLevel.AMADOR -> 0.10f }
        )
        aiIndex >= 8 -> AiGridRoleSpec(
            isRival = false,
            aiTier = AiTier.BACKMARKER,
            aiPaceFactor = when (difficulty) {
                DifficultyLevel.LENDA -> 0.91f + randomFn() * 0.03f
                DifficultyLevel.PRO -> 0.83f + randomFn() * 0.03f
                DifficultyLevel.AMADOR -> 0.73f + randomFn() * 0.04f
            },
            aiLearningRate = 0f
        )
        else -> AiGridRoleSpec(
            isRival = false,
            aiTier = AiTier.MIDFIELD,
            aiPaceFactor = when (difficulty) {
                DifficultyLevel.LENDA -> 0.955f + randomFn() * 0.03f
                DifficultyLevel.PRO -> 0.885f + randomFn() * 0.04f
                DifficultyLevel.AMADOR -> 0.78f + randomFn() * 0.04f
            },
            aiLearningRate = when (difficulty) { DifficultyLevel.LENDA -> 0.45f; DifficultyLevel.PRO -> 0.22f; DifficultyLevel.AMADOR -> 0.06f }
        )
    }

    fun recordAiSectorFault(racer: RacerState, weight: Int = 1) {
        if (racer.isPlayer) return
        racer.aiSectorFaults += weight
    }

    fun stepAiSectorLearning(racer: RacerState) {
        if (racer.isPlayer || racer.lap < 1) return
        val normProg = ((racer.progress % 1f) + 1f) % 1f
        val sector = min(AI_SECTOR_COUNT - 1, floor(normProg * AI_SECTOR_COUNT).toInt())
        if (racer.aiLastSector < 0) {
            racer.aiLastSector = sector
            racer.aiSectorFaults = 0
            return
        }
        if (sector == racer.aiLastSector) return

        val rate = racer.aiLearningRate
        if (rate <= 0f) {
            racer.aiLastSector = sector
            racer.aiSectorFaults = 0
            return
        }
        val prevSector = racer.aiLastSector
        val faults = racer.aiSectorFaults
        val curSkill = racer.aiSectorSkills[prevSector]
        val curBonus = racer.aiCornerLearnBonus
        if (faults == 0) {
            racer.aiSectorSkills[prevSector] = min(0.08f, curSkill + 0.02f * rate)
            racer.aiCornerLearnBonus = min(0.07f, curBonus + 0.009f * rate)
        } else {
            racer.aiSectorSkills[prevSector] = max(-0.02f, curSkill - 0.012f * rate)
            racer.aiCornerLearnBonus = min(0.07f, curBonus + 0.003f * rate)
        }
        racer.aiLastSector = sector
        racer.aiSectorFaults = 0
    }

    fun computeAiDecision(
        racer: RacerState,
        allRacers: List<RacerState>,
        hazards: List<AiHazardPos>,
        track: BuiltTrack,
        playerDistance: Float,
        difficulty: DifficultyLevel,
        dt: Float,
        randomFn: () -> Float = { Random.nextFloat() }
    ): AiDecisionResult {
        val baseProfile = getAiDifficultyProfile(difficulty)
        val tier = racer.aiTier
        val isBackmarker = tier == AiTier.BACKMARKER
        val isRivalTier = tier == AiTier.RIVAL_MAIN || tier == AiTier.RIVAL_ELITE || tier == AiTier.RIVAL_CONTENDER

        val rivalScale = when (difficulty) {
            DifficultyLevel.LENDA -> 1.0f
            DifficultyLevel.PRO -> 0.45f
            DifficultyLevel.AMADOR -> 0.15f
        }
        val rivalMistakeMult = when (difficulty) {
            DifficultyLevel.LENDA -> 0.45f
            DifficultyLevel.PRO -> 0.72f
            DifficultyLevel.AMADOR -> 0.92f
        }
        val rivalDriftFloor = when (difficulty) {
            DifficultyLevel.LENDA -> 0.88f
            DifficultyLevel.PRO -> 0.56f
            DifficultyLevel.AMADOR -> 0.26f
        }
        val isHard = difficulty == DifficultyLevel.LENDA
        val isMed = difficulty == DifficultyLevel.PRO

        var profile = when (tier) {
            AiTier.RIVAL_MAIN -> baseProfile.copy(
                throttleCap = min(0.99f, baseProfile.throttleCap + 0.035f * rivalScale),
                cornerConfidence = baseProfile.cornerConfidence + 0.055f * rivalScale,
                lookaheadBase = baseProfile.lookaheadBase + 0.8f * rivalScale,
                brakeSafetyMargin = min(1.01f, baseProfile.brakeSafetyMargin + 0.025f * rivalScale),
                draftSeekStrength = min(0.95f, baseProfile.draftSeekStrength + 0.18f * rivalScale),
                overtakeAggression = min(0.95f, baseProfile.overtakeAggression + 0.15f * rivalScale),
                defenseStrength = min(0.90f, baseProfile.defenseStrength + 0.16f * rivalScale),
                mineAvoidance = min(0.96f, baseProfile.mineAvoidance + 0.16f * rivalScale),
                powerUpUseRate = baseProfile.powerUpUseRate * (1.0f + 0.25f * rivalScale),
                smartWeaponUse = isHard || isMed,
                driftSkill = max(baseProfile.driftSkill, rivalDriftFloor),
                mistakeChancePerSec = baseProfile.mistakeChancePerSec * rivalMistakeMult,
                mistakeSpread = baseProfile.mistakeSpread * (0.65f + 0.35f * (1f - rivalScale))
            )
            AiTier.RIVAL_ELITE -> baseProfile.copy(
                throttleCap = min(0.98f, baseProfile.throttleCap + 0.025f * rivalScale),
                cornerConfidence = baseProfile.cornerConfidence + 0.04f * rivalScale,
                lookaheadBase = baseProfile.lookaheadBase + 0.6f * rivalScale,
                brakeSafetyMargin = min(1.0f, baseProfile.brakeSafetyMargin + 0.018f * rivalScale),
                draftSeekStrength = min(0.92f, baseProfile.draftSeekStrength + 0.14f * rivalScale),
                overtakeAggression = min(0.92f, baseProfile.overtakeAggression + 0.12f * rivalScale),
                defenseStrength = min(0.85f, baseProfile.defenseStrength + 0.12f * rivalScale),
                mineAvoidance = min(0.94f, baseProfile.mineAvoidance + 0.12f * rivalScale),
                powerUpUseRate = baseProfile.powerUpUseRate * (1.0f + 0.16f * rivalScale),
                smartWeaponUse = isHard,
                driftSkill = max(baseProfile.driftSkill, rivalDriftFloor - 0.05f),
                mistakeChancePerSec = baseProfile.mistakeChancePerSec * min(1f, rivalMistakeMult + 0.08f),
                mistakeSpread = baseProfile.mistakeSpread * (0.72f + 0.28f * (1f - rivalScale))
            )
            AiTier.RIVAL_CONTENDER -> baseProfile.copy(
                throttleCap = min(0.97f, baseProfile.throttleCap + 0.015f * rivalScale),
                cornerConfidence = baseProfile.cornerConfidence + 0.028f * rivalScale,
                lookaheadBase = baseProfile.lookaheadBase + 0.4f * rivalScale,
                brakeSafetyMargin = min(0.99f, baseProfile.brakeSafetyMargin + 0.012f * rivalScale),
                draftSeekStrength = min(0.88f, baseProfile.draftSeekStrength + 0.10f * rivalScale),
                overtakeAggression = min(0.88f, baseProfile.overtakeAggression + 0.08f * rivalScale),
                defenseStrength = min(0.80f, baseProfile.defenseStrength + 0.08f * rivalScale),
                mineAvoidance = min(0.92f, baseProfile.mineAvoidance + 0.08f * rivalScale),
                powerUpUseRate = baseProfile.powerUpUseRate * (1.0f + 0.10f * rivalScale),
                smartWeaponUse = isHard,
                driftSkill = max(baseProfile.driftSkill, rivalDriftFloor - 0.10f),
                mistakeChancePerSec = baseProfile.mistakeChancePerSec * min(1f, rivalMistakeMult + 0.15f),
                mistakeSpread = baseProfile.mistakeSpread * (0.78f + 0.22f * (1f - rivalScale))
            )
            AiTier.BACKMARKER -> baseProfile.copy(
                throttleCap = max(0.58f, baseProfile.throttleCap - 0.09f),
                cornerConfidence = baseProfile.cornerConfidence * 0.76f,
                lookaheadBase = max(7f, baseProfile.lookaheadBase - 1f),
                brakeSafetyMargin = max(0.76f, baseProfile.brakeSafetyMargin - 0.09f),
                draftSeekStrength = baseProfile.draftSeekStrength * 0.25f,
                overtakeAggression = baseProfile.overtakeAggression * 0.50f,
                defenseStrength = 0.0f,
                mineAvoidance = max(0.18f, baseProfile.mineAvoidance * 0.60f),
                powerUpUseRate = baseProfile.powerUpUseRate * 0.55f,
                smartWeaponUse = false,
                driftSkill = 0.12f,
                mistakeChancePerSec = max(0.22f, baseProfile.mistakeChancePerSec * 1.45f),
                mistakeSpread = max(1.25f, baseProfile.mistakeSpread * 1.15f)
            )
            AiTier.MIDFIELD -> baseProfile
        }

        val samples = track.samples
        val n = samples.size
        val segLen = (track.totalLength / n).let { if (it > 1e-4f) it else 1f }
        val normProg = ((racer.progress % 1f) + 1f) % 1f
        val curSector = min(AI_SECTOR_COUNT - 1, floor(normProg * AI_SECTOR_COUNT).toInt())
        if (racer.aiLearningRate > 0f && !isBackmarker) {
            val sectorSkill = racer.aiSectorSkills[curSector]
            val learnBonus = min(0.07f, racer.aiCornerLearnBonus)
            profile = profile.copy(
                throttleCap = min(1.0f, profile.throttleCap + max(0f, sectorSkill) * 0.45f),
                cornerConfidence = min(1.42f, profile.cornerConfidence + sectorSkill * 1.15f + learnBonus * 0.85f),
                brakeSafetyMargin = min(1.12f, profile.brakeSafetyMargin + learnBonus * 0.35f),
                mistakeChancePerSec = profile.mistakeChancePerSec * max(0.35f, 1f - learnBonus * 6.0f)
            )
        }

        val halfRoad = track.roadWidth * 0.5f
        // Keep the target racing line safely inside corridorSafeEdge so edge recovery never fights normal cornering
        val safeAsphaltHalf = max(2.2f, halfRoad - 2.35f)
        val metrics = VehiclePhysics.computeVehicleMetrics(racer.carSpec.stats, racer.carSpec.bodyStyle, racer.carSpec.engineTorqueMult)

        if (racer.aiLaunchDelay > 0f) {
            racer.aiLaunchDelay = max(0f, racer.aiLaunchDelay - dt)
            if (racer.aiLaunchDelay > 0f) {
                val launchThrottle = when {
                    isBackmarker -> 0.35f
                    difficulty == DifficultyLevel.LENDA -> if (isRivalTier) 1.0f else 0.94f
                    difficulty == DifficultyLevel.PRO -> if (isRivalTier) 0.78f else 0.68f
                    else -> if (isRivalTier) 0.48f else 0.36f
                }
                return AiDecisionResult(DriverInput(throttle = launchThrottle))
            }
        }

        val fx = sin(racer.heading); val fz = cos(racer.heading)
        val rx = cos(racer.heading); val rz = -sin(racer.heading)

        val curProj = TrackMath.projectPointToTrack(track, racer.x, racer.z, racer.trackIndex, racer.y)
        val latVel = racer.vx * curProj.rx + racer.vz * curProj.rz
        val predictedLat = curProj.lateralOffset + latVel * 0.35f
        val activeLat = if (abs(predictedLat) > abs(curProj.lateralOffset)) predictedLat else curProj.lateralOffset
        val latSign = if ((if (activeLat != 0f) activeLat else curProj.lateralOffset) >= 0f) 1f else -1f
        val inwardWorldX = -curProj.rx * latSign
        val inwardWorldZ = -curProj.rz * latSign
        val inwardCarSide = inwardWorldX * rx + inwardWorldZ * rz

        if (racer.inLoop || curProj.inLoop) {
            val steerToCenter = (-curProj.lateralOffset * 0.14f).coerceIn(-1f, 1f)
            val slotItem = racer.slots[racer.activeSlot]
            val shouldFire = slotItem == PowerUpType.NITRO || slotItem == PowerUpType.SHIELD
            return AiDecisionResult(
                DriverInput(throttle = 1f, steer = steerToCenter),
                FirePowerUpCommand(fire = shouldFire, backward = false)
            )
        }

        var avoidSteer = 0f
        var blockedAheadFactor = 1.0f
        var nearestAheadSide = 0f
        var nearestAheadDist = Float.POSITIVE_INFINITY
        var nearestBehindDist = Float.POSITIVE_INFINITY
        var draftTargetSide: Float? = null
        var draftTargetDist = Float.POSITIVE_INFINITY
        var incomingShunt = false
        val isPolice = racer.isPolice
        val policeMode = if (isPolice) racer.policeBehavior else null

        if (policeMode == PoliceBehavior.PARKED) {
            return AiDecisionResult(DriverInput())
        }

        var policeTargetSide: Float? = null
        var policeTargetDist = Float.POSITIVE_INFINITY
        var policeTargetLat: Float? = null
        var policeTargetAlong = 0f

        val absLat = abs(curProj.lateralOffset)
        val absActiveLat = abs(activeLat)
        val corridorSafeEdge = max(2.8f, halfRoad - 1.50f)
        var urgentRecovery = false
        val outwardVel = latVel * latSign
        if (absActiveLat > corridorSafeEdge && outwardVel > -1.4f) {
            val edgeExcess = absActiveLat - corridorSafeEdge
            val velBias = if (outwardVel > 0f) 1f + min(0.45f, outwardVel * 0.10f) else 0.40f
            avoidSteer += inwardCarSide * min(0.68f, edgeExcess * 0.24f * velBias)
            if (edgeExcess > 1.55f) urgentRecovery = true
        }

        // Track free space on left (-rx) vs right (+rx) so pass/dodge decisions stay deterministic and never flip mid-move
        var leftSpaceScore = safeAsphaltHalf + curProj.lateralOffset
        var rightSpaceScore = safeAsphaltHalf - curProj.lateralOffset

        fun pickStableDodgeDir(side: Float, preferInward: Boolean = false): Float {
            if (racer.aiCommittedPassSide != 0 && abs(side) < 3.0f) {
                return racer.aiCommittedPassSide.toFloat()
            }
            if (preferInward && absLat > halfRoad * 0.30f && abs(inwardCarSide) > 0.20f) {
                return if (inwardCarSide >= 0f) 1f else -1f
            }
            if (abs(side) < 1.05f) {
                return if (rightSpaceScore >= leftSpaceScore) 1f else -1f
            }
            return if (side >= 0f) -1f else 1f
        }

        fun checkObstacleAvoidance(ox: Float, oy: Float?, oz: Float, radius: Float, lookDist: Float) {
            if (oy != null && abs(oy - racer.y) > 4.5f) return
            val dx = ox - racer.x; val dz = oz - racer.z
            if (abs(dx) > lookDist + 4f || abs(dz) > lookDist + 4f) return
            val along = dx * fx + dz * fz
            if (along < -0.6f || along > lookDist) return
            val side = dx * rx + dz * rz
            val safeClearance = radius + 1.85f
            if (abs(side) < safeClearance) {
                val urgency = 1f - max(0f, along) / lookDist
                val clearanceRatio = (safeClearance - abs(side)) / safeClearance
                val dodgeDir = pickStableDodgeDir(side, preferInward = true)
                avoidSteer += dodgeDir * urgency * clearanceRatio * 0.82f
                if (along > 0f && along < 13f && abs(side) < radius + 1.35f) {
                    blockedAheadFactor = min(blockedAheadFactor, 0.58f + (along / 13f) * 0.30f)
                }
            }
        }

        for (pillar in track.gantryPillars) {
            // Skip start/finish arch pillars placed safely outside the barrier corridor
            val pProj = TrackMath.projectPointToTrack(track, pillar.x, pillar.z, curProj.index, pillar.y ?: racer.y)
            if (abs(pProj.lateralOffset) > halfRoad + 3.85f) continue
            checkObstacleAvoidance(pillar.x, pillar.y, pillar.z, pillar.radius, 30f)
        }
        if (absLat > halfRoad * 0.42f) {
            for (obs in track.roadsideObstacles) {
                checkObstacleAvoidance(obs.x, obs.y, obs.z, obs.radius, 24f)
            }
        }

        var blockingAheadCar: RacerState? = null
        var blockingAheadAlong = Float.POSITIVE_INFINITY
        var blockingAheadProjLat = 0f

        for (other in allRacers) {
            if (other.id == racer.id || other.wreckTimer > 0f) continue
            if (abs(other.y - racer.y) > 4.5f) continue
            val dx = other.x - racer.x; val dz = other.z - racer.z
            val distSq = dx * dx + dz * dz
            val maxScanDistSq = if (isPolice) 67600f else 11025f
            if (distSq > maxScanDistSq) continue
            val along = dx * fx + dz * fz
            val side = dx * rx + dz * rz

            if (isPolice && !other.isPolice) {
                if (policeMode == PoliceBehavior.PURSUIT && racer.policeTargetId != null && other.id == racer.policeTargetId) {
                    if (along > -120f && along < 250f) {
                        policeTargetDist = abs(along)
                        policeTargetSide = side
                        policeTargetAlong = along
                        val tProj = TrackMath.projectPointToTrack(track, other.x, other.z, other.trackIndex, other.y)
                        policeTargetLat = tProj.lateralOffset
                        if (along > 0.5f && along < 105f && abs(side) < 8.5f && along < nearestAheadDist) {
                            nearestAheadDist = along; nearestAheadSide = side
                        }
                        if (along < -2f && along > -22f && abs(side) < 4.5f) {
                            val bDist = abs(along)
                            if (bDist < nearestBehindDist) nearestBehindDist = bDist
                        }
                    }
                    continue
                }
                if (policeMode == PoliceBehavior.PATROL && along > 0.5f && along < 18f && abs(side) < 3.4f) {
                    val urgency = 1f - along / 18f
                    avoidSteer += pickStableDodgeDir(side) * urgency * 0.35f
                }
                continue
            }

            if (along > 0.5f && along < 105f && abs(side) < 8.5f && along < nearestAheadDist) {
                nearestAheadDist = along; nearestAheadSide = side
            }
            if (distSq > 1024f) continue

            // Penalize side space if another car occupies that lane beside/ahead of us
            if (along > -2.5f && along < 22f) {
                if (side < -0.4f && side > -5.5f) leftSpaceScore -= 4.5f * (1f - abs(along) / 24f)
                if (side > 0.4f && side < 5.5f) rightSpaceScore -= 4.5f * (1f - abs(along) / 24f)
            }

            if (along > 14f && along < 30f && abs(side) < 4.2f && along < draftTargetDist) {
                draftTargetDist = along; draftTargetSide = side
            }
            if (along < -2f && along > -22f && abs(side) < 4.5f) {
                val bDist = abs(along)
                if (bDist < nearestBehindDist) nearestBehindDist = bDist
            }
            // Track the closest car directly blocking our forward path so we plan one decisive overtake lane
            if (along > 0.8f && along < 26f && abs(side) < 3.4f) {
                if (along < blockingAheadAlong) {
                    blockingAheadAlong = along
                    blockingAheadCar = other
                    val oProj = TrackMath.projectPointToTrack(track, other.x, other.z, other.trackIndex, other.y)
                    blockingAheadProjLat = oProj.lateralOffset
                }
                val minGap = if (isHard) 6.5f else if (isMed) 8.2f else 10.0f
                if (along < minGap && abs(side) < 2.15f && racer.speed > other.speed + 1.8f) {
                    val baseB = if (isHard) 0.72f else if (isMed) 0.56f else 0.44f
                    blockedAheadFactor = min(blockedAheadFactor, baseB + (along / minGap) * 0.26f)
                }
            }
            // Gentle personal-space buffer strictly when nearly touching door-to-door
            if (along > -3.2f && along < 3.8f && abs(side) < 2.25f) {
                val pushStr = (2.25f - abs(side)) / 2.25f
                val pushDir = if (abs(side) < 0.45f) pickStableDodgeDir(side, preferInward = true)
                else if (side >= 0f) -1f else 1f
                avoidSteer += pushDir * pushStr * 0.18f
            }
            if (!isPolice && Catalog.getBeetleSkin(other.carSpec) == BeetleSkin.POLICE &&
                along > -28f && along < 4f && abs(side) < 4.2f && absLat < corridorSafeEdge - 0.5f
            ) {
                val proximity = 1f - max(0f, -along) / 28f
                avoidSteer += pickStableDodgeDir(side) * proximity * 0.16f
            }
        }

        var nearbySnowball = false
        for (h in hazards) {
            if (h.kind == PowerUpType.SHUNT && h.targetId == racer.id) {
                incomingShunt = true
                continue
            }
            if (h.kind == PowerUpType.SNOWBALL) {
                val dx = h.x - racer.x; val dz = h.z - racer.z
                if (hypot(dx, dz) < 17f) nearbySnowball = true
                val along = dx * fx + dz * fz; val side = dx * rx + dz * rz
                if (along > -1f && along < 36f && abs(side) < 4.0f) {
                    avoidSteer += pickStableDodgeDir(side, preferInward = true) *
                        (1f - max(0f, along) / 36f) * 0.65f * max(0.4f, profile.mineAvoidance)
                }
                continue
            }
            if (h.kind != PowerUpType.MINE || profile.mineAvoidance <= 0.1f) continue
            val dx = h.x - racer.x; val dz = h.z - racer.z
            val along = dx * fx + dz * fz; val side = dx * rx + dz * rz
            if (along > 1f && along < 24f && abs(side) < 3.2f) {
                avoidSteer += pickStableDodgeDir(side, preferInward = true) *
                    (1f - along / 24f) * 0.58f * profile.mineAvoidance
            }
        }

        // Strongly low-pass filter reactive emergency avoidance so cars never twitch left/right
        val clampedRawAvoid = avoidSteer.coerceIn(-0.55f, 0.55f)
        val avoidAlpha = min(1f, (if (urgentRecovery) 4.2f else 2.2f) * dt)
        racer.aiFilteredAvoid += (clampedRawAvoid - racer.aiFilteredAvoid) * avoidAlpha
        avoidSteer = racer.aiFilteredAvoid

        // Subtle, smoothed mistakes only on easier tiers (never random square-wave swerves on straights)
        var mistakeBrakeFactor = 1.0f
        if (racer.aiMistakeTimer > 0f) {
            racer.aiMistakeTimer = max(0f, racer.aiMistakeTimer - dt)
            mistakeBrakeFactor = when {
                isBackmarker -> 0.78f
                isHard -> 0.94f
                isMed -> 0.87f
                else -> 0.80f
            }
        } else {
            racer.aiMistakeOffset *= max(0f, 1f - 2.6f * dt)
            if (abs(racer.aiMistakeOffset) < 0.02f) racer.aiMistakeOffset = 0f
        }

        fun signedKappaAt(offset: Int): Float {
            val raw = curProj.index + offset
            val idx = if (track.isPointToPoint) raw.coerceIn(0, n - 1) else ((raw % n) + n) % n
            if (samples[idx].inLoop) return 0f
            return samples[idx].curvature / segLen
        }

        // Weighted smoothed curvature averages eliminate discrete max-window jumps on curves & S-bends
        fun avgSignedKappaInRange(startOff: Int, endOff: Int): Float {
            var sum = 0f
            var weight = 0f
            for (o in startOff..endOff) {
                val w = 1f
                sum += signedKappaAt(o) * w
                weight += w
            }
            return if (weight > 0f) sum / weight else 0f
        }

        fun smoothRamp(x: Float, edge0: Float, edge1: Float): Float {
            val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

        val kappaCar = avgSignedKappaInRange(-1, 2)
        val kappaNear = avgSignedKappaInRange(2, 7)
        val kappaMid = avgSignedKappaInRange(8, 14)
        val kappaFar = avgSignedKappaInRange(15, 21)

        val absKappaCar = abs(kappaCar)
        val absKappaNear = abs(kappaNear)
        val absKappaMid = abs(kappaMid)
        val absKappaFar = abs(kappaFar)

        val lineSkill = when {
            isBackmarker -> 0.35f
            isHard -> if (isRivalTier) 0.98f else 0.90f
            isMed -> if (isRivalTier) 0.78f else 0.68f
            else -> if (isRivalTier) 0.48f else 0.38f
        }
        // Continuous racing line: gently opens before a bend, hugs apex smoothly inside, stays calm on straights
        val apexWeight = smoothRamp(absKappaNear, 0.0045f, 0.0155f)
        val entryWeight = smoothRamp(absKappaMid, 0.0055f, 0.0165f)
        val farWeight = smoothRamp(absKappaFar, 0.0075f, 0.0185f)
        val apexTarget = -sign(kappaNear) * safeAsphaltHalf * 0.58f * apexWeight
        val midOpenTarget = sign(kappaMid) * safeAsphaltHalf * 0.48f * entryWeight * (1f - apexWeight * 0.85f)
        val farOpenTarget = sign(kappaFar) * safeAsphaltHalf * 0.34f * farWeight * (1f - max(apexWeight, entryWeight))
        var racingLineOffset = (apexTarget + midOpenTarget + farOpenTarget)
            .coerceIn(-safeAsphaltHalf * 0.72f, safeAsphaltHalf * 0.72f) * lineSkill

        // Add subtle boost-arrow attraction strictly on calm straights and close to our current lane
        val arrowCurveCheck = abs(signedKappaCheck(curProj.index, samples, n, segLen, track.isPointToPoint))
        if (track.boostArrows.isNotEmpty() && !isBackmarker && arrowCurveCheck < 0.0055f &&
            blockingAheadCar == null && !urgentRecovery
        ) {
            for (arrow in track.boostArrows) {
                if (abs(arrow.y - racer.y) > 6.5f) continue
                val dx = arrow.x - racer.x; val dz = arrow.z - racer.z
                val along = dx * fx + dz * fz
                if (along > 12f && along < 58f) {
                    val aProj = TrackMath.projectPointToTrack(track, arrow.x, arrow.z, curProj.index, arrow.y)
                    val deltaToArrow = aProj.lateralOffset - racingLineOffset
                    if (abs(deltaToArrow) < 3.2f) {
                        racingLineOffset = (racingLineOffset + deltaToArrow * 0.65f).coerceIn(-safeAsphaltHalf, safeAsphaltHalf)
                    }
                    break
                }
            }
        }

        // Update pass commitment hysteresis so overtakes are clean, decisive single-lane moves (never zig-zags)
        racer.aiPassCommitTimer = max(0f, racer.aiPassCommitTimer - dt)
        if (blockingAheadCar != null && !isPolice) {
            val leftGap = blockingAheadProjLat + safeAsphaltHalf
            val rightGap = safeAsphaltHalf - blockingAheadProjLat
            val adjLeft = leftGap + (if (leftSpaceScore < 0f) -2.5f else 0f)
            val adjRight = rightGap + (if (rightSpaceScore < 0f) -2.5f else 0f)
            if (racer.aiCommittedPassSide == 0 || racer.aiPassCommitTimer <= 0f) {
                // Prefer the side with clearly more room; break ties by current car side (no center flip-flop)
                val chosen = when {
                    abs(adjRight - adjLeft) > 1.0f -> if (adjRight > adjLeft) 1 else -1
                    curProj.lateralOffset >= blockingAheadProjLat -> 1
                    else -> -1
                }
                racer.aiCommittedPassSide = chosen
                racer.aiPassCommitTimer = 1.85f
            } else {
                // Keep committed side until pass completes, unless that side is genuinely blocked off-road
                val committedRoom = if (racer.aiCommittedPassSide > 0) rightGap else leftGap
                if (committedRoom < 1.8f) {
                    racer.aiCommittedPassSide = -racer.aiCommittedPassSide
                    racer.aiPassCommitTimer = 1.25f
                }
            }
        } else if (racer.aiPassCommitTimer <= 0f) {
            racer.aiCommittedPassSide = 0
        }

        val defenseBlend = smoothRamp(absKappaNear, 0.005f, 0.012f)
        val desiredTargetOffset = when {
            policeMode == PoliceBehavior.PATROL -> (halfRoad - 2.15f).coerceIn(-safeAsphaltHalf, safeAsphaltHalf)
            isPolice && policeTargetLat != null -> policeTargetLat.coerceIn(-safeAsphaltHalf, safeAsphaltHalf)
            blockingAheadCar != null && racer.aiCommittedPassSide != 0 -> {
                val passLane = blockingAheadProjLat + racer.aiCommittedPassSide * 3.45f
                passLane.coerceIn(-safeAsphaltHalf, safeAsphaltHalf)
            }
            draftTargetSide != null && nearestAheadDist > 16f && profile.draftSeekStrength > 0.25f &&
                absKappaNear < 0.0045f && racer.aiCommittedPassSide == 0 -> {
                val draftLane = curProj.lateralOffset + draftTargetSide * 0.30f * profile.draftSeekStrength
                (racingLineOffset * 0.70f + draftLane * 0.30f).coerceIn(-safeAsphaltHalf, safeAsphaltHalf)
            }
            profile.defenseStrength > 0.5f && nearestBehindDist < 12f && defenseBlend > 0.05f -> {
                val defLine = -sign(kappaNear) * safeAsphaltHalf * 0.44f
                racingLineOffset + (defLine - racingLineOffset) * defenseBlend
            }
            else -> racingLineOffset
        }

        racer.aiReactionTimer -= dt
        if (racer.aiReactionTimer <= 0f) {
            racer.aiReactionTimer = when {
                isBackmarker -> 1.6f + randomFn() * 1.1f
                isHard -> 1.2f + randomFn() * 0.8f
                isMed -> 1.4f + randomFn() * 0.9f
                else -> 1.6f + randomFn() * 1.1f
            }
            if (!isPolice && absKappaNear > 0.009f && randomFn() < profile.mistakeChancePerSec) {
                // Realistic cornering mistake = slight wide apex / early lift, NOT random weaving on straights
                racer.aiMistakeTimer = (if (isBackmarker) 0.55f else 0.35f) + randomFn() * 0.30f
                val driftWide = if (kappaNear != 0f) sign(kappaNear) else 0f
                racer.aiMistakeOffset = driftWide * (profile.mistakeSpread * 0.45f)
            }
        }

        // Smoothly transition lane target offset every frame (no threshold snapping)
        val cornerBlend = smoothRamp(max(absKappaCar, absKappaNear), 0.004f, 0.015f)
        val targetLerpRate = when {
            policeMode == PoliceBehavior.PATROL -> 2.4f
            isPolice && policeTargetLat != null -> 3.4f
            blockingAheadCar != null -> max(2.4f, 1.9f + cornerBlend * 1.1f)
            else -> 1.8f + cornerBlend * 1.2f
        }
        racer.aiTargetOffset += (desiredTargetOffset - racer.aiTargetOffset) * min(1f, targetLerpRate * dt)
        if (isPolice && policeTargetSide != null && abs(policeTargetDist) < 12f) {
            avoidSteer = (avoidSteer + (policeTargetSide * 0.014f).coerceIn(-0.12f, 0.12f)).coerceIn(-0.55f, 0.55f)
        }

        // Speed- and curvature-aware lookahead kept comfortably ahead of VehiclePhysics steer+yaw phase lag
        val maxCurvAheadShort = max(absKappaCar, max(absKappaNear, absKappaMid * 0.7f))
        val baseLook = (22f + racer.speed * 0.56f).coerceIn(22f, if (isHard) 58f else 64f)
        val curveTighten = 1f / (1f + maxCurvAheadShort * 36f)
        val lookDistMeters = (baseLook * max(0.50f, curveTighten)).coerceIn(20f, 60f)
        val lookSamples = max(4, (lookDistMeters / segLen).roundToInt())
        val lookIdx = if (track.isPointToPoint) min(n - 1, curProj.index + lookSamples)
        else (curProj.index + lookSamples) % n
        val targetSample = samples[lookIdx]
        val effectiveOffset = (racer.aiTargetOffset + racer.aiMistakeOffset).coerceIn(-safeAsphaltHalf, safeAsphaltHalf)
        val tx = targetSample.x + targetSample.rx * effectiveOffset
        val tz = targetSample.z + targetSample.rz * effectiveOffset

        val desiredHeading = atan2(tx - racer.x, tz - racer.z)
        val velHeading = if (racer.speed > 10f) atan2(racer.vx, racer.vz) else racer.heading
        val driftHeadingBlend = if (racer.drifting) 0.20f else 0.14f
        val effectiveHeading = TrackMath.normalizeAngle(
            racer.heading + TrackMath.normalizeAngle(velHeading - racer.heading) * driftHeadingBlend
        )
        val rawAngleDiff = TrackMath.normalizeAngle(desiredHeading - effectiveHeading)
        // Continuous deadband eliminates hunting on straights without any corner threshold jump
        val straightBlend = 1f - smoothRamp(max(absKappaCar, absKappaNear), 0.003f, 0.009f)
        val deadband = if (racer.drifting) 0.005f else 0.006f + straightBlend * 0.008f
        val angleDiff = if (abs(rawAngleDiff) < deadband) 0f else rawAngleDiff - sign(rawAngleDiff) * deadband

        // Light lane-centering term paired with strong lateral-velocity damping to kill S-oscillation
        val laneErr = (effectiveOffset - curProj.lateralOffset).coerceIn(-halfRoad, halfRoad)
        val crossTrackPull = (laneErr * 0.011f - latVel * 0.022f).coerceIn(-0.18f, 0.18f)

        val kappaImmediate = avgSignedKappaInRange(0, 4)
        val kappaTurnIn = avgSignedKappaInRange(1, 7)
        // Smooth predictive curvature feedforward turns smoothly INTO the bend as the car arrives
        val curvFeedForward = (-(kappaImmediate * 0.35f + kappaTurnIn * 0.65f) * (if (isHard) 8.2f else if (isMed) 6.9f else 5.6f))
            .coerceIn(-0.48f, 0.48f) * max(0.65f, lineSkill)

        // Critically-damped PD steering controller tuned to VehiclePhysics steer lerp + yaw inertia
        val cornerBoost = 1f + smoothRamp(max(absKappaCar, absKappaNear), 0.005f, 0.018f) * 0.22f
        val speedDamp = (1f / (1f + max(0f, racer.speed - 24f) * 0.011f)).coerceIn(0.60f, 1.0f)
        val baseKp = when {
            isBackmarker -> 0.95f
            isHard -> 1.36f
            isMed -> 1.20f
            else -> 1.04f
        }
        val kD = when {
            isHard -> 0.36f
            isMed -> 0.42f
            else -> 0.46f
        }
        val roadYawRate = (-kappaImmediate * racer.speed).coerceIn(-1.55f, 1.55f)
        val excessAngularVel = racer.angularVel - roadYawRate
        val yawDamping = -excessAngularVel * kD
        val targetSteer = (angleDiff * baseKp * speedDamp * cornerBoost + yawDamping + curvFeedForward + crossTrackPull + avoidSteer)
            .coerceIn(-1f, 1f)

        // Continuous slew limit: silky straightaways, smooth decisive corner turn-in, rapid spinout recovery
        val baseSteerRate = 2.4f + cornerBlend * 2.2f
        val maxSteerRate = when {
            urgentRecovery || abs(rawAngleDiff) > 0.40f -> 6.2f
            racer.drifting -> max(baseSteerRate, 4.4f)
            blockingAheadCar != null -> max(baseSteerRate, 3.3f)
            else -> baseSteerRate
        }
        val maxDelta = maxSteerRate * dt
        val deltaSteer = (targetSteer - racer.aiFilteredSteer).coerceIn(-maxDelta, maxDelta)
        racer.aiFilteredSteer = (racer.aiFilteredSteer + deltaSteer).coerceIn(-1f, 1f)
        val steer = if (abs(racer.aiFilteredSteer) < 0.010f && abs(targetSteer) < 0.010f) 0f else racer.aiFilteredSteer

        // Track facing check: if spun/sideways toward a wall, prioritize straightening out
        val headingDotRoad = fx * curProj.tx + fz * curProj.tz
        val severelyMisaligned = headingDotRoad < 0.35f

        var peakKappaAhead = 0f
        var minAllowedSpeed = Float.POSITIVE_INFINITY
        val canAbuseDrift = profile.driftSkill > 0.45f
        val speedStab = 1f - min(0.50f, max(0f, racer.speed / 92f) * 0.48f)
        val driftYawBonus = if (canAbuseDrift) 1.32f else 1.00f
        val turnRateCap = metrics.steerRate * 0.94f * driftYawBonus * speedStab
        val brakeDecel = when {
            isBackmarker -> 11.5f
            isHard -> 17.5f
            isMed -> 14.8f
            else -> 12.2f
        }
        val cornerConfCap = when {
            isBackmarker -> 0.78f
            isHard -> if (isRivalTier) 1.12f else 1.06f
            isMed -> if (isRivalTier) 0.96f else 0.92f
            else -> if (isRivalTier) 0.80f else 0.76f
        }
        val scanSteps = (110f / segLen).roundToInt().coerceIn(12, 26)
        for (k in 0..scanSteps) {
            val kAbs = abs(signedKappaAt(k))
            if (k >= 1 && kAbs > peakKappaAhead) peakKappaAhead = kAbs
            if (kAbs > 0.0085f) {
                val distAhead = k * segLen
                val radiusK = 1f / kAbs
                val lineRadiusBonus = if (isBackmarker) 0.96f else if (isHard) 1.18f else 1.08f
                val vGeom = turnRateCap * (radiusK * lineRadiusBonus) * cornerConfCap
                val gripCoeff = if (canAbuseDrift) 11.6f else 9.0f
                val vGrip = sqrt(metrics.grip * gripCoeff * radiusK * lineRadiusBonus) * cornerConfCap
                val speedCapMult = when {
                    isBackmarker -> 0.80f
                    isHard -> if (isRivalTier) 1.00f else 0.98f
                    isMed -> if (isRivalTier) 0.94f else 0.90f
                    else -> if (isRivalTier) 0.82f else 0.79f
                }
                val vCorner = min(metrics.maxSpeedUnits * speedCapMult, max(20f, min(vGeom, vGrip)))
                val entryMargin = if (isHard) 11.0f else if (isMed) 13.5f else 16.0f
                val brakingDist = max(0f, distAhead - entryMargin)
                val vAllowed = sqrt(vCorner * vCorner + 2f * brakeDecel * brakingDist) * profile.brakeSafetyMargin
                if (vAllowed < minAllowedSpeed) minAllowedSpeed = vAllowed
            }
        }

        val distGap = playerDistance - racer.totalDistance
        val packTweak = when {
            isBackmarker -> (distGap * 0.00018f).coerceIn(-0.08f, 0.02f)
            difficulty == DifficultyLevel.AMADOR -> (distGap * 0.00022f).coerceIn(-0.14f, 0.0f)
            difficulty == DifficultyLevel.PRO -> (distGap * 0.00032f).coerceIn(-0.06f, 0.045f)
            // LENDA rubber-bands aggressively when behind and never eases off dramatically when ahead
            else -> (distGap * 0.00055f).coerceIn(0.0f, 0.08f)
        }

        if (policeMode == PoliceBehavior.PATROL) {
            val patrolMax = 11.2f
            return AiDecisionResult(
                DriverInput(
                    throttle = if (racer.speed < patrolMax) 0.34f else 0f,
                    brake = if (racer.speed > patrolMax + 2.5f) 0.25f else 0f,
                    steer = steer
                )
            )
        }

        val individualPace = if (isPolice) {
            when {
                policeTargetAlong > 18f -> 1.0f
                policeTargetAlong < -18f -> 0.82f
                else -> 0.95f
            }
        } else racer.aiPaceFactor

        val minFloor = when {
            isPolice -> 0.88f
            isBackmarker -> 0.56f
            isHard -> if (isRivalTier) 0.96f else 0.92f
            isMed -> if (isRivalTier) 0.80f else 0.74f
            else -> if (isRivalTier) 0.58f else 0.52f
        }
        val maxAllowedThrottle = max(minFloor, min(1.0f, (profile.throttleCap + packTweak) * individualPace * mistakeBrakeFactor))
        var throttle = maxAllowedThrottle * (if (isPolice) 1.0f else blockedAheadFactor)
        var brake = 0f

        if (isPolice && policeTargetAlong < -18f) {
            throttle = min(throttle, 0.45f)
        }
        if (severelyMisaligned && racer.speed > 14f) {
            // Recover smoothly from spinouts instead of plowing straight into barriers
            brake = 0.55f
            throttle = 0.18f
        } else if (racer.speed > minAllowedSpeed) {
            val excess = racer.speed - minAllowedSpeed
            // Late trail-braking keeps speed high and feeds into controlled corner drifts
            brake = when {
                isBackmarker -> (excess / 10f).coerceIn(0.28f, 0.92f)
                isHard -> (excess / 16f).coerceIn(0.16f, 0.72f)
                isMed -> (excess / 14f).coerceIn(0.22f, 0.82f)
                else -> (excess / 11f).coerceIn(0.26f, 0.88f)
            }
            throttle = when {
                isBackmarker -> 0.08f
                isHard -> if (excess > 9f) 0.25f else 0.62f
                isMed -> if (excess > 8f) 0.16f else 0.42f
                else -> 0.06f
            }
        } else if (absKappaNear > 0.017f && abs(angleDiff) > (if (isBackmarker) 0.36f else 0.52f)) {
            throttle = min(throttle, when {
                isBackmarker -> 0.56f
                isHard -> 0.92f
                isMed -> 0.78f
                else -> 0.60f
            })
        }
        if (!isPolice && blockedAheadFactor < 0.55f && nearestAheadDist < 4.5f) {
            brake = max(brake, 0.34f)
        }

        // Real corner drifting with edge hysteresis so drift never chatters on/off
        val cornerCurvDrive = max(absKappaCar, max(absKappaNear, absKappaMid * 0.65f))
        val edgeGuard = if (racer.drifting) halfRoad - 0.70f else halfRoad - 1.15f
        val edgeUnsafeForDrift = absLat > edgeGuard && sign(steer) == -sign(curProj.lateralOffset)
        val driftThresholdCurv = when {
            isHard -> 0.0110f
            isMed -> 0.0140f
            else -> 0.0195f
        }
        val driftThresholdSteer = when {
            isHard -> 0.22f
            isMed -> 0.27f
            else -> 0.34f
        }
        val minDriftSpd = when {
            isHard -> 19f
            isMed -> 22f
            else -> 26f
        }
        val wantStartDrift = cornerCurvDrive > driftThresholdCurv &&
            abs(steer) > driftThresholdSteer &&
            abs(rawAngleDiff) > (if (isHard) 0.09f else 0.12f)
        val wantHoldDrift = racer.drifting &&
            cornerCurvDrive > 0.0065f &&
            abs(steer) > 0.15f &&
            (sign(steer) == racer.driftDir || abs(rawAngleDiff) > 0.16f)
        val drift = profile.driftSkill > 0.32f &&
            !severelyMisaligned &&
            racer.speed > minDriftSpd &&
            brake < 0.58f &&
            !edgeUnsafeForDrift &&
            !urgentRecovery &&
            abs(racer.angularVel) < 1.38f &&
            (wantStartDrift || wantHoldDrift)
        if (drift && brake < 0.40f) {
            // Keep throttle planted during powerslide to maximize VehiclePhysics' lateral-to-forward redirect boost!
            throttle = max(throttle, if (isHard) 0.94f else if (isMed) 0.80f else 0.64f)
            if (isHard && brake > 0f && excessSpeedCheck(racer.speed, minAllowedSpeed)) {
                brake = min(brake, 0.25f)
            }
        }

        // Smart 3-slot tactical power-up evaluation: switch to the best available slot instead of stalling on slot 0!
        var fire = false
        var backward = false
        var selectSlot = -1
        if (!isPolice || policeMode == PoliceBehavior.PURSUIT) {
            val facingTrackForward = headingDotRoad > 0.55f
            var bestScore = -1f
            var bestSlot = -1
            var bestBack = false

            for (sIdx in 0 until min(3, racer.slots.size)) {
                val item = racer.slots[sIdx] ?: continue
                var score = -1f
                var itemBack = false
                val expT = racer.slotExpireTimers.getOrElse(sIdx) { 0f }
                val expSoon = expT > 0f && expT <= 4.0f

                when (item) {
                    PowerUpType.SHIELD -> {
                        if (incomingShunt || nearbySnowball) {
                            score = 120f
                        }
                    }
                    PowerUpType.REPAIR -> {
                        val hpRatio = if (racer.maxHp > 0f) racer.hp / racer.maxHp else 1f
                        val repairThresh = if (isHard) 0.70f else if (isMed) 0.76f else 0.85f
                        if (hpRatio < repairThresh) {
                            score = 90f + (1f - hpRatio) * 25f
                        }
                    }
                    PowerUpType.BARGE -> {
                        if (nearbySnowball) {
                            score = 110f
                        } else if (nearestAheadDist < 15.5f || nearestBehindDist < 15.5f) {
                            score = 84f
                        }
                    }
                    PowerUpType.SNOWBALL -> {
                        if (expSoon) {
                            score = 78f
                        } else if (racer.rank != 1 && nearestAheadDist < 95f && abs(nearestAheadSide) < 6.5f) {
                            score = 70f
                        } else if (!profile.smartWeaponUse && !isPolice) {
                            score = 50f
                        }
                    }
                    PowerUpType.SHUNT -> {
                        if (nearestAheadDist < 130f) {
                            score = if (racer.rank > 1) 76f else 62f
                            itemBack = false
                        } else if ((isHard || isMed || isPolice) && nearestBehindDist < 28f) {
                            score = 68f
                            itemBack = true
                        }
                    }
                    PowerUpType.BOLT -> {
                        if (facingTrackForward && nearestAheadDist < 105f && abs(nearestAheadSide) < 4.4f) {
                            score = 74f
                            itemBack = false
                        } else if (facingTrackForward && nearestBehindDist < 58f && (isHard || isMed || isPolice)) {
                            score = 60f
                            itemBack = true
                        }
                    }
                    PowerUpType.MINE -> {
                        if (nearestBehindDist < 24f) {
                            score = 80f
                            itemBack = true
                        } else if (isHard && nearestAheadDist in 30f..90f && abs(nearestAheadSide) < 4.5f) {
                            score = 56f
                            itemBack = false
                        } else if (peakKappaAhead > 0.015f && nearestBehindDist < 42f) {
                            score = 54f
                            itemBack = true
                        }
                    }
                    PowerUpType.NITRO -> {
                        val goodForNitro = !severelyMisaligned && brake < 0.25f &&
                            peakKappaAhead < (if (isHard) 0.016f else 0.013f)
                        if (goodForNitro) {
                            score = if (racer.rank > 1) 72f else 58f
                        }
                    }
                }

                // Slight preference for the currently selected slot to avoid rapid hopping on ties
                if (score > 0f && sIdx == racer.activeSlot) score += 2.5f
                if (score > bestScore) {
                    bestScore = score
                    bestSlot = sIdx
                    bestBack = itemBack
                }
            }

            if (bestSlot >= 0) {
                if (bestSlot != racer.activeSlot) {
                    selectSlot = bestSlot
                }
                val immediateDefense = bestScore >= 90f
                val fireRate = when {
                    isPolice -> 1.8f
                    immediateDefense -> 20f
                    bestScore >= 78f -> profile.powerUpUseRate * 1.9f
                    else -> profile.powerUpUseRate
                }
                if (immediateDefense || randomFn() < dt * fireRate) {
                    fire = true
                    backward = bestBack
                }
            }
        }

        return AiDecisionResult(
            DriverInput(throttle.coerceIn(0f, 1f), brake.coerceIn(0f, 1f), steer, drift),
            FirePowerUpCommand(fire, backward, selectSlot)
        )
    }

    private fun excessSpeedCheck(speed: Float, minAllowedSpeed: Float): Boolean =
        speed < minAllowedSpeed + 8f

    private fun signedKappaCheck(
        baseIndex: Int,
        samples: List<TrackSample>,
        n: Int,
        segLen: Float,
        isPointToPoint: Boolean
    ): Float {
        var peak = 0f
        for (o in 0..8) {
            val raw = baseIndex + o
            val idx = if (isPointToPoint) raw.coerceIn(0, n - 1) else ((raw % n) + n) % n
            if (samples[idx].inLoop) continue
            val k = samples[idx].curvature / segLen
            if (abs(k) > abs(peak)) peak = k
        }
        return peak
    }
}
