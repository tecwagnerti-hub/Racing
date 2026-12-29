package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.CareerMissions
import com.example.combatroad.game.TournamentManager
import com.example.combatroad.model.CareerRecords
import com.example.combatroad.model.RaceMode
import com.example.ui.theme.CombatColors
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily

/**
 * Clean GRID 2 motorsport mode hub anchored on the left so the live 3D garage stays visible.
 */
@Composable
fun ModeHubOverlay(
    career: CareerRecords,
    onSelectMode: (RaceMode) -> Unit,
    onOpenRecords: () -> Unit,
    onBackToTitle: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToTitle)

    val passedCount = CareerMissions.getCareerPassedCount(career)
    val unlockedCount = TournamentManager.getUnlockedCareerCars(career.careerPoints).size
    val totalLadder = TournamentManager.getCareerLadder().size

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xEB05080F),
                        0.55f to Color(0xB8060A12),
                        0.85f to Color(0x5205080F),
                        1.0f to Color(0x2005080F)
                    )
                )
            )
            .safeDrawingPadding()
            .testTag("mode_hub_overlay")
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .widthIn(min = 280.dp, max = 460.dp)
                .fillMaxWidth(0.86f)
                .padding(start = 22.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Minimalist header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onBackToTitle,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0x66090E17), RoundedCornerShape(2.dp))
                        .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                        .testTag("hub_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar ao Título",
                        tint = Color(0xFFF8FAFC)
                    )
                }
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(28.dp)
                        .background(CombatColors.AmberGold)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CENTRAL DE MODOS",
                        color = CombatColors.AmberGold,
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        letterSpacing = 1.6.sp
                    )
                    Text(
                        text = "ESCOLHA SUA COMPETIÇÃO",
                        color = Color(0xFFF8FAFC),
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        letterSpacing = 1.8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Compact inline career progress readout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatReadout("PISTAS", "$passedCount/${CareerMissions.CAREER_TRACK_ORDER.size}")
                StatReadout("PONTOS", "${career.careerPoints} PTS", CombatColors.AmberGold)
                StatReadout("GARAGEM", "$unlockedCount/$totalLadder")
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.04f))
                        )
                    )
            )

            // Crisp stacked vertical mode strips (pure GRID 2 DNA)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ModeStripItem(
                    title = "MODO CARREIRA",
                    badge = "PROGRESSÃO",
                    description = "8 circuitos em sequência, medalhas e missões táticas.",
                    icon = Icons.Filled.MilitaryTech,
                    accent = CombatColors.CyanNeon,
                    tag = "hub_mode_career",
                    onClick = { onSelectMode(RaceMode.CAREER) }
                )
                ModeStripItem(
                    title = "RACHA DE RUA",
                    badge = "BRAZUKA",
                    description = "Clássicos nacionais, trânsito real e viaturas policiais.",
                    icon = Icons.Filled.LocalPolice,
                    accent = CombatColors.EmeraldGo,
                    tag = "hub_mode_street",
                    onClick = { onSelectMode(RaceMode.STREET) }
                )
                ModeStripItem(
                    title = "CORRIDA RÁPIDA",
                    badge = "ALEATÓRIA",
                    description = "Classe, carro, pista, clima e voltas sorteados.",
                    icon = Icons.Filled.Flag,
                    accent = CombatColors.AmberGold,
                    tag = "hub_mode_quick",
                    onClick = { onSelectMode(RaceMode.QUICK) }
                )
                ModeStripItem(
                    title = "COPA HORIZON",
                    badge = "CAMPEONATO",
                    description = "4 etapas oficiais por pontos corridos na sua classe.",
                    icon = Icons.Filled.EmojiEvents,
                    accent = Color(0xFFF8FAFC),
                    tag = "hub_mode_tournament",
                    onClick = { onSelectMode(RaceMode.TOURNAMENT) }
                )
                ModeStripItem(
                    title = "TELA DIVIDIDA",
                    badge = "2–4 LOCAL",
                    description = "Multiplayer local em modo mesa ou controles conectados.",
                    icon = Icons.Filled.ViewAgenda,
                    accent = CombatColors.IndigoSplit,
                    tag = "hub_mode_split",
                    onClick = { onSelectMode(RaceMode.SPLIT) }
                )
                ModeStripItem(
                    title = "RECORDES & CÓDIGOS",
                    badge = "HISTÓRICO",
                    description = "Melhores voltas, troféus e conquistas.",
                    icon = Icons.Filled.Leaderboard,
                    accent = CombatColors.RoseAlert,
                    tag = "hub_mode_records",
                    onClick = onOpenRecords
                )
            }
        }
    }
}

@Composable
private fun ModeStripItem(
    title: String,
    badge: String,
    description: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .height(IntrinsicSize.Min)
            .background(Color(0x7A090E17), RoundedCornerShape(2.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(accent)
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        color = Color(0xFFF8FAFC),
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp,
                        letterSpacing = 1.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = badge,
                        color = Color(0xFF070B11),
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 6.5.sp,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier
                            .background(accent, RoundedCornerShape(1.dp))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    )
                }
                Text(
                    text = description,
                    color = Color(0xFF94A3B8),
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color(0xFF94A3B8),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun StatReadout(label: String, value: String, valueColor: Color = Color(0xFFF8FAFC)) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            color = Color(0xFF64748B),
            fontFamily = OrbitronFamily,
            fontSize = 7.sp,
            letterSpacing = 1.2.sp
        )
        Text(
            text = value,
            color = valueColor,
            fontFamily = RajdhaniFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            letterSpacing = 0.8.sp
        )
    }
}
