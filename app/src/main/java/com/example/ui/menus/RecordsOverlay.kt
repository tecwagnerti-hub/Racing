package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.AchievementProgress
import com.example.combatroad.game.AchievementsManager
import com.example.combatroad.game.CareerMissions
import com.example.combatroad.game.Catalog
import com.example.combatroad.game.TournamentManager
import com.example.combatroad.model.CareerMedal
import com.example.combatroad.model.CareerRecords
import com.example.ui.hud.CareerMedalBadge
import com.example.ui.hud.formatRaceTime
import com.example.ui.theme.CombatColors

@Composable
fun RecordsOverlay(
    career: CareerRecords,
    cheatNotice: String?,
    onApplyCheatCode: (String) -> Boolean,
    onBack: () -> Unit,
    onQuickStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    val passedCount = CareerMissions.getCareerPassedCount(career)
    val unlockedCount = TournamentManager.getUnlockedCareerCars(career.careerPoints).size
    val totalCars = TournamentManager.getCareerLadder().size
    val achievementProgress = remember(career) { AchievementsManager.getAllProgress(career) }
    val unlockedAchCount = remember(achievementProgress) { achievementProgress.count { it.unlocked } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xEB05080F),
                        Color(0xC8060A12),
                        Color(0x7005080F),
                        Color(0x4505080F)
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag("records_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .align(Alignment.Center)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xE0070B12), Color(0xB80A1019))
                    ),
                    RoundedCornerShape(2.dp)
                )
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color(0x66090E17), RoundedCornerShape(2.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                            .testTag("records_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar ao Hub",
                            tint = Color.White
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(34.dp)
                            .background(CombatColors.AmberGold)
                    )
                    Column {
                        Text(
                            text = "HISTÓRICO DO PILOTO",
                            color = CombatColors.AmberGold,
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = if (selectedTab == 0) "RECORDES & TROFÉUS" else "CONQUISTAS ($unlockedAchCount/${achievementProgress.size})",
                            color = Color(0xFFF8FAFC),
                            style = MaterialTheme.typography.headlineMedium,
                            letterSpacing = 1.6.sp
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    InfoBadge("${career.careerPoints} PTS ($unlockedCount/$totalCars CARROS)", CombatColors.PurpleCareer)
                    InfoBadge("PISTAS $passedCount/${CareerMissions.CAREER_TRACK_ORDER.size}", CombatColors.CyanNeon)
                    InfoBadge("VITÓRIAS ${career.totalWins}/${career.totalRaces}", CombatColors.AmberGold)
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            // Tab switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                RecordsTabButton(
                    label = "RECORDES & TROFÉUS",
                    selected = selectedTab == 0,
                    accent = CombatColors.AmberGold,
                    tag = "records_tab_overview",
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                RecordsTabButton(
                    label = "CONQUISTAS ($unlockedAchCount/${achievementProgress.size})",
                    selected = selectedTab == 1,
                    accent = CombatColors.EmeraldGo,
                    tag = "records_tab_achievements",
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f)
                )
            }

            if (selectedTab == 0) {
                // Two Columns: Track Records + Trophies
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left: Track Best Laps & Medals
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("CIRCUITOS, MEDALHAS & RECORDES", color = CombatColors.CyanNeon, style = MaterialTheme.typography.labelMedium)
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(Catalog.TRACKS_CATALOG, key = { it.id }) { trk ->
                                val rec = career.bestLapsByTrack[trk.id]
                                val medal = career.careerMedalsByTrack[trk.id] ?: CareerMedal.NONE
                                val missionDone = career.careerMissionCompletedByTrack[trk.id] == true
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(CombatColors.PanelDark, RoundedCornerShape(2.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(2.dp))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(trk.name, color = Color.White, style = MaterialTheme.typography.titleMedium, fontSize = 13.sp)
                                            if (medal != CareerMedal.NONE) {
                                                CareerMedalBadge(medal = medal, compact = true)
                                            }
                                        }
                                        Text(
                                            text = (rec?.let { "Carro: ${it.carName}" } ?: trk.location) +
                                                if (missionDone) " · Missão ✓" else "",
                                            color = CombatColors.SlateMuted,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontSize = 10.sp
                                        )
                                    }
                                    Text(
                                        text = rec?.let { formatRaceTime(it.timeSec) } ?: "--:--.-",
                                        color = if (rec != null) CombatColors.AmberLight else CombatColors.SlateMuted,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }

                    // Right: Cup Trophies
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("TROFÉUS DA COPA HORIZON", color = CombatColors.AmberLight, style = MaterialTheme.typography.labelMedium)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            if (career.trophies.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(CombatColors.PanelDark, RoundedCornerShape(2.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
                                        .padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = CombatColors.SlateMuted, modifier = Modifier.size(34.dp))
                                    Spacer(Modifier.height(6.dp))
                                    Text("Nenhum troféu conquistado ainda", color = Color.White, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Conclua uma Copa entre os 3 primeiros para eternizar seu pódio.",
                                        color = CombatColors.SlateMuted,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(career.trophies) { t ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(CombatColors.PanelDark, RoundedCornerShape(2.dp))
                                                .border(1.dp, CombatColors.AmberGold.copy(alpha = 0.35f), RoundedCornerShape(2.dp))
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .background(
                                                            when (t.rank) {
                                                                1 -> CombatColors.AmberGold
                                                                2 -> Color(0xFFCBD5E1)
                                                                else -> Color(0xFFD97706)
                                                            },
                                                            RoundedCornerShape(2.dp)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text("${t.rank}°", color = CombatColors.DeepSpace, fontWeight = FontWeight.ExtraBold)
                                                }
                                                Column {
                                                    Text("${t.cupName} (${t.category.id})", color = Color.White, style = MaterialTheme.typography.titleMedium, fontSize = 13.sp)
                                                    Text("${t.carName} · ${t.dateIso}", color = CombatColors.SlateMuted, style = MaterialTheme.typography.bodyMedium, fontSize = 10.sp)
                                                }
                                            }
                                            Text("${t.points} pts", color = CombatColors.CyanNeon, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Achievements list
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("records_achievements_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(achievementProgress, key = { it.spec.id }) { item ->
                        AchievementRowCard(item)
                    }
                }
            }

            // Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = cheatNotice ?: "Complete conquistas para ganhar PTS, Cash e carros exclusivos (Classes D, C, B e A).",
                    color = if (cheatNotice != null) CombatColors.EmeraldGo else CombatColors.SlateMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                )
                Button(
                    onClick = onQuickStart,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CombatColors.AmberGold,
                        contentColor = CombatColors.DeepSpace
                    ),
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("records_quick_start")
                ) {
                    Icon(Icons.Filled.Flag, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("CORRER AGORA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun RecordsTabButton(
    label: String,
    selected: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(if (selected) accent.copy(alpha = 0.2f) else CombatColors.PanelDark)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(2.dp)
            )
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else CombatColors.SlateMuted,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AchievementRowCard(item: AchievementProgress) {
    val spec = item.spec
    val rewardCar = remember(spec.rewardCarId) {
        spec.rewardCarId?.let { id -> Catalog.CARS_CATALOG.firstOrNull { it.id == id } }
    }
    val accent = when {
        item.unlocked -> CombatColors.EmeraldGo
        rewardCar != null -> CombatColors.AmberGold
        else -> CombatColors.CyanNeon
    }
    val curDisplay = item.currentValue.toInt().coerceAtMost(spec.targetValue.toInt())
    val targetDisplay = spec.targetValue.toInt()
    val rewardText = remember(spec.id) { AchievementsManager.formatRewardSummary(spec) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (item.unlocked) CombatColors.EmeraldGo.copy(alpha = 0.08f) else CombatColors.PanelDark,
                RoundedCornerShape(2.dp)
            )
            .border(1.dp, accent.copy(alpha = if (item.unlocked) 0.55f else 0.22f), RoundedCornerShape(2.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag("achievement_card_${spec.id}"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (item.unlocked) Icons.Filled.CheckCircle else Icons.Filled.EmojiEvents,
                    contentDescription = if (item.unlocked) "Conquista desbloqueada" else "Conquista em andamento",
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = spec.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (rewardCar != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .background(Color(rewardCar.category.accentHex).copy(alpha = 0.18f), RoundedCornerShape(2.dp))
                                    .border(1.dp, Color(rewardCar.category.accentHex).copy(alpha = 0.55f), RoundedCornerShape(2.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DirectionsCar,
                                    contentDescription = null,
                                    tint = Color(rewardCar.category.accentHex),
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = "CLASSE ${rewardCar.category.id}",
                                    color = Color(rewardCar.category.accentHex),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                    Text(
                        text = spec.description,
                        color = CombatColors.SlateMuted,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 10.5.sp
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (item.unlocked) "CONCLUÍDA" else "$curDisplay / $targetDisplay ${spec.unitLabel}",
                    color = if (item.unlocked) CombatColors.EmeraldGo else Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = rewardText,
                    color = CombatColors.AmberLight,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        LinearProgressIndicator(
            progress = { if (item.unlocked) 1f else item.progressFraction },
            color = accent,
            trackColor = Color.White.copy(alpha = 0.1f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(2.dp))
        )
    }
}

@Composable
private fun InfoBadge(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .background(accent.copy(alpha = 0.16f), RoundedCornerShape(2.dp))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(2.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(text = text, color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}
