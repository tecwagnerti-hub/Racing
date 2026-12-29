package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.AchievementsManager
import com.example.combatroad.game.CareerEconomy
import com.example.combatroad.game.Catalog
import com.example.combatroad.game.EngineArchitecture
import com.example.combatroad.game.EngineSoundProfiles
import com.example.combatroad.game.VehiclePhysics
import com.example.combatroad.model.*
import com.example.combatroad.viewmodel.CarSelectFocusZone
import com.example.ui.theme.CombatColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CarSelectOverlay(
    raceMode: RaceMode,
    selectedCategory: CarCategoryId,
    selectedCar: CarSpec,
    careerPoints: Int,
    cashBalance: Int = 0,
    careerRecords: CareerRecords? = null,
    focusZone: CarSelectFocusZone = CarSelectFocusZone.CAR,
    externalFeedback: String? = null,
    unlockedCheck: (String) -> Boolean,
    revealedCheck: (String) -> Boolean = { true },
    onOrbitShowcase: (dx: Float, dy: Float) -> Unit,
    onSelectCategory: (CarCategoryId) -> Unit,
    onSelectCar: (String) -> Unit,
    onSelectPalette: (carId: String, paletteId: String) -> Unit,
    onUnlockWithPoints: (String) -> String? = { null },
    onUnlockWithCash: (String) -> String? = { null },
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val isCareer = raceMode == RaceMode.CAREER
    val categories = if (raceMode == RaceMode.STREET) {
        listOf(CarCategoryId.BRAZUKA, CarCategoryId.B)
    } else {
        Catalog.ALL_CAR_CATEGORIES
    }
    val displayCars = if (isCareer) {
        CareerEconomy.getCareerGarageCars(unlockedCheck)
    } else {
        remember(selectedCategory) { Catalog.getCarsByCategory(selectedCategory) }
    }
    val listState = rememberLazyListState()
    val selectedCarIdx = displayCars.indexOfFirst { it.id == selectedCar.id }
    LaunchedEffect(selectedCar.id, displayCars) {
        if (selectedCarIdx >= 0) {
            listState.animateScrollToItem(selectedCarIdx)
        }
    }
    val palettes = remember(selectedCar.id) { Catalog.getCarColorPalettes(selectedCar) }
    val handlingStyle = remember(selectedCar.bodyStyle) {
        VehiclePhysics.getHandlingStyle(selectedCar.bodyStyle)
    }
    val metrics = remember(selectedCar.id, selectedCar.stats, selectedCar.bodyStyle, selectedCar.engineTorqueMult) {
        VehiclePhysics.computeVehicleMetrics(selectedCar.stats, selectedCar.bodyStyle, selectedCar.engineTorqueMult)
    }
    val gearCount = remember(selectedCar.id) { VehiclePhysics.getCarGearCount(selectedCar) }
    val engineArch = remember(selectedCar.id) { EngineSoundProfiles.forCar(selectedCar).arch }
    val topSpeedKmh = remember(metrics.maxSpeedUnits) {
        (metrics.maxSpeedUnits * VehiclePhysics.DISPLAY_SPEED_UNITS_TO_KMH).roundToInt()
    }
    val zeroToHundredLabel = remember(metrics.zeroToHundredSec) {
        String.format(Locale.US, "%.1f s", metrics.zeroToHundredSec)
    }
    val engineLabel = remember(engineArch) { engineArchitectureShortLabel(engineArch) }
    val gearLabel = if (engineArch == EngineArchitecture.EV_HYPERCAR) "DIR." else "${gearCount}M"
    val torqueNm = remember(metrics.peakTorqueNm) { metrics.peakTorqueNm.roundToInt() }
    val massKg = remember(metrics.massKg) { metrics.massKg.roundToInt() }
    val codename = selectedCar.codename.ifBlank { selectedCar.tagline }
    val unlocked = unlockedCheck(selectedCar.id)
    val revealed = revealedCheck(selectedCar.id)
    val unlockCost = remember(selectedCar.id) { CareerEconomy.getUnlockCost(selectedCar.id) }
    val hideDetails = !unlocked && !revealed
    val needsPurchase = !unlocked && revealed
    var unlockFeedback by remember(selectedCar.id) { mutableStateOf<String?>(null) }
    val displayedFeedback = externalFeedback ?: unlockFeedback
    val ptsFocused = focusZone == CarSelectFocusZone.BUY_POINTS
    val cashFocused = focusZone == CarSelectFocusZone.BUY_CASH

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("car_select_overlay")
    ) {
        // Center/Right showcase orbit drag area
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onOrbitShowcase(dragAmount.x, dragAmount.y)
                    }
                }
        )

        // Heavy mystery veil over center showcase when car is unrevealed so silhouette never spoils the model
        if (hideDetails) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xCC04070D),
                                Color(0x8804070D),
                                Color.Transparent
                            ),
                            radius = 640f
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(start = 150.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(Color(0xDD080D16), CircleShape)
                        .border(1.5.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "?",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Text(
                    text = "SECRETO",
                    color = CombatColors.RoseAlert,
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = selectedCar.name.uppercase(),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "\"$codename\"",
                    color = CombatColors.AmberGold.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Top Bar: Back + Category Tabs (hidden in Career) + Advance Button
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .background(CombatColors.DeepSpace.copy(alpha = 0.88f), RoundedCornerShape(10.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                        .testTag("car_select_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        tint = CombatColors.AmberGold
                    )
                }

                if (isCareer) {
                    // Class-free Career progress & currency bar
                    Row(
                        modifier = Modifier
                            .background(CombatColors.DeepSpace.copy(alpha = 0.88f), RoundedCornerShape(10.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CARREIRA · #${unlockCost.queuePosition}/${displayCars.size}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = CombatColors.CyanNeon, modifier = Modifier.size(14.dp))
                            Text("$careerPoints PTS", color = CombatColors.CyanNeon, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Diamond, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(14.dp))
                            Text("$cashBalance CASH", color = Color(0xFFFACC15), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    // Category tabs (only outside Career mode)
                    Row(
                        modifier = Modifier
                            .background(CombatColors.DeepSpace.copy(alpha = 0.86f), RoundedCornerShape(10.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        categories.forEach { cat ->
                            val active = cat == selectedCategory
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        if (active) Color(cat.accentHex) else Color.Transparent
                                    )
                                    .clickable { onSelectCategory(cat) }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (cat == CarCategoryId.BRAZUKA) "BR" else cat.id,
                                    color = if (active) CombatColors.DeepSpace else Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onNext,
                enabled = unlocked,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CombatColors.AmberGold,
                    contentColor = CombatColors.DeepSpace,
                    disabledContainerColor = CombatColors.PanelCard,
                    disabledContentColor = CombatColors.SlateMuted
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("car_select_next_button")
            ) {
                if (!unlocked) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${unlockCost.pointsCost} PTS / ${unlockCost.cashCost} C", style = MaterialTheme.typography.labelMedium)
                } else {
                    Text(
                        text = "ESCOLHER PISTA",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Left vehicle badge & full technical spec sheet (shown for secret cars too to spark curiosity)
        val borderAccent = when {
            hideDetails -> Color(selectedCar.category.accentHex).copy(alpha = 0.85f)
            needsPurchase -> CombatColors.AmberGold
            isCareer -> CombatColors.CyanNeon
            else -> Color(selectedCar.category.accentHex)
        }
        val styleColor = when (handlingStyle) {
            HandlingStyle.DRIFT -> CombatColors.AmberGold
            HandlingStyle.GRIP -> CombatColors.CyanNeon
            HandlingStyle.BALANCED -> CombatColors.EmeraldGo
        }
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp, bottom = 74.dp, top = 58.dp)
                .width(268.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            CombatColors.DeepSpace.copy(alpha = 0.92f),
                            CombatColors.PanelDark.copy(alpha = 0.88f)
                        )
                    ),
                    RoundedCornerShape(12.dp)
                )
                .border(1.dp, borderAccent.copy(alpha = 0.62f), RoundedCornerShape(12.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val headerLabel = if (isCareer) {
                    val classTag = if (selectedCar.category == CarCategoryId.BRAZUKA) "BR·D" else selectedCar.category.id
                    val posLabel = if (selectedCarIdx >= 0 && displayCars.isNotEmpty()) {
                        " (${selectedCarIdx + 1}/${displayCars.size})"
                    } else ""
                    "CLASSE $classTag$posLabel"
                } else {
                    val posLabel = if (selectedCarIdx >= 0 && displayCars.isNotEmpty()) {
                        " · ${selectedCarIdx + 1}/${displayCars.size}"
                    } else ""
                    (if (selectedCar.category == CarCategoryId.BRAZUKA) "BRAZUKA" else "CLASSE ${selectedCar.category.id}") + posLabel
                }
                Text(
                    text = headerLabel,
                    color = if (isCareer) CombatColors.CyanNeon else Color(selectedCar.category.accentHex),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (hideDetails) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .background(CombatColors.RoseAlert.copy(alpha = 0.16f), RoundedCornerShape(5.dp))
                            .border(1.dp, CombatColors.RoseAlert.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Secreto e bloqueado",
                            tint = CombatColors.RoseAlert,
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = "SECRETO",
                            color = CombatColors.RoseAlert,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .background(styleColor.copy(alpha = 0.16f), RoundedCornerShape(5.dp))
                            .border(1.dp, styleColor.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = handlingStyle.label,
                            color = styleColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 8.sp
                        )
                    }
                }
            }

            Text(
                text = selectedCar.name,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "\"$codename\"",
                    color = CombatColors.AmberGold,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (hideDetails) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .background(styleColor.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                            .border(1.dp, styleColor.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = handlingStyle.label,
                            color = styleColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
                StatProgressRow("VELOCIDADE", selectedCar.stats.speed, CombatColors.CyanNeon)
                StatProgressRow("ACELERAÇÃO", selectedCar.stats.acceleration, CombatColors.AmberGold)
                StatProgressRow("ADERÊNCIA", selectedCar.stats.handling, CombatColors.EmeraldGo)
                StatProgressRow("BLINDAGEM", selectedCar.stats.armor, CombatColors.RoseAlert)
            }

            // Compact technical specification sheet (Ficha Técnica)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(8.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TechSpecChip("VEL MÁX", "$topSpeedKmh km/h", CombatColors.CyanNeon, Modifier.weight(1f))
                    TechSpecChip("0–100", zeroToHundredLabel, CombatColors.AmberGold, Modifier.weight(1f))
                    TechSpecChip("MOTOR", engineLabel, Color(0xFFE2E8F0), Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TechSpecChip("TORQUE", "$torqueNm Nm", CombatColors.EmeraldGo, Modifier.weight(1f))
                    TechSpecChip("PESO", "$massKg kg", Color(0xFFCBD5E1), Modifier.weight(1f))
                    TechSpecChip("CÂMBIO", gearLabel, Color(0xFFFACC15), Modifier.weight(1f))
                }
            }

            val achievementForCar = remember(selectedCar.id) {
                AchievementsManager.findAchievementForCar(selectedCar.id)
            }
            if (!unlocked && achievementForCar != null) {
                val curVal = careerRecords?.let { AchievementsManager.getCurrentValue(achievementForCar, it) } ?: 0f
                val targetVal = achievementForCar.targetValue
                val frac = (curVal / targetVal.coerceAtLeast(1f)).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CombatColors.EmeraldGo.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                        .border(1.dp, CombatColors.EmeraldGo.copy(alpha = 0.58f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("car_achievement_mission_pill"),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = CombatColors.EmeraldGo,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "CONQUISTA: ${achievementForCar.title.uppercase()}",
                                color = CombatColors.EmeraldGo,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (careerRecords != null) {
                            Text(
                                text = "${curVal.toInt().coerceAtMost(targetVal.toInt())}/${targetVal.toInt()}",
                                color = Color.White,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Text(
                        text = achievementForCar.description,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 8.5.sp,
                        lineHeight = 11.sp
                    )
                    if (careerRecords != null) {
                        LinearProgressIndicator(
                            progress = { frac },
                            color = CombatColors.EmeraldGo,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }

            if (hideDetails) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = { unlockFeedback = onUnlockWithPoints(selectedCar.id) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CombatColors.CyanNeon,
                            contentColor = CombatColors.DeepSpace
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .graphicsLayer {
                                val s = if (ptsFocused) 1.06f else 1f
                                scaleX = s; scaleY = s
                            }
                            .then(
                                if (ptsFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(8.dp))
                                else Modifier
                            )
                            .testTag("car_unlock_points_button")
                    ) {
                        Text("${unlockCost.pointsCost} PTS", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                    Button(
                        onClick = { unlockFeedback = onUnlockWithCash(selectedCar.id) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFACC15),
                            contentColor = CombatColors.DeepSpace
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .graphicsLayer {
                                val s = if (cashFocused) 1.06f else 1f
                                scaleX = s; scaleY = s
                            }
                            .then(
                                if (cashFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(8.dp))
                                else Modifier
                            )
                            .testTag("car_unlock_cash_button")
                    ) {
                        Text("${unlockCost.cashCost} CASH", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                }
                displayedFeedback?.let { msg ->
                    Text(
                        text = msg,
                        color = CombatColors.AmberLight,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp
                    )
                }
            } else if (needsPurchase) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CombatColors.AmberGold.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                        .border(1.dp, CombatColors.AmberGold.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = CombatColors.AmberGold, modifier = Modifier.size(11.dp))
                    Text(
                        text = "COMPRE COM PONTOS OU CASH PARA CORRER",
                        color = CombatColors.AmberLight,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = { unlockFeedback = onUnlockWithPoints(selectedCar.id) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CombatColors.CyanNeon,
                            contentColor = CombatColors.DeepSpace
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .graphicsLayer {
                                val s = if (ptsFocused) 1.06f else 1f
                                scaleX = s; scaleY = s
                            }
                            .then(
                                if (ptsFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(8.dp))
                                else Modifier
                            )
                            .testTag("car_buy_points_button")
                    ) {
                        Text("${unlockCost.pointsCost} PTS", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                    Button(
                        onClick = { unlockFeedback = onUnlockWithCash(selectedCar.id) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFACC15),
                            contentColor = CombatColors.DeepSpace
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .graphicsLayer {
                                val s = if (cashFocused) 1.06f else 1f
                                scaleX = s; scaleY = s
                            }
                            .then(
                                if (cashFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(8.dp))
                                else Modifier
                            )
                            .testTag("car_buy_cash_button")
                    ) {
                        Text("${unlockCost.cashCost} CASH", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                }
                displayedFeedback?.let { msg ->
                    Text(
                        text = msg,
                        color = CombatColors.AmberLight,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp
                    )
                }
            } else if (palettes.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    palettes.take(6).forEach { pal ->
                        val active = selectedCar.paletteId == pal.id
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(pal.primaryHex))
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) Color.White else Color.White.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                                .clickable { onSelectPalette(selectedCar.id, pal.id) }
                        )
                    }
                }
            }
        }

        // Bottom Horizontal Car Carousel
        LazyRow(
            state = listState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(displayCars.size, key = { displayCars[it].id }) { idx ->
                val car = displayCars[idx]
                val selected = car.id == selectedCar.id
                val isOpen = unlockedCheck(car.id)
                val isCarShown = revealedCheck(car.id)
                val maskCard = !isOpen && !isCarShown
                val cardNeedsBuy = !isOpen && isCarShown
                val cardCost = if (!isOpen) CareerEconomy.getUnlockCost(car.id) else null
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 52.dp)
                        .width(178.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            when {
                                maskCard && selected -> Color(0xFF141B29)
                                maskCard -> Color(0xE8070B12)
                                selected -> CombatColors.CockpitBg.copy(alpha = 0.96f)
                                else -> CombatColors.DeepSpace.copy(alpha = 0.85f)
                            }
                        )
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) CombatColors.AmberGold else Color.White.copy(alpha = if (maskCard) 0.12f else 0.16f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectCar(car.id) }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("car_card_${car.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (maskCard) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .background(Color(0xFF1E293B), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Bloqueado",
                                tint = CombatColors.RoseAlert,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = car.name,
                                    color = Color(0xFFE2E8F0),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isCareer) {
                                    Text(
                                        text = if (car.category == CarCategoryId.BRAZUKA) "BR" else car.category.id,
                                        color = Color(car.category.accentHex),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 7.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            Text(
                                text = "SECRETO · ${cardCost?.pointsCost ?: 0} pts · ${cardCost?.cashCost ?: 0} C",
                                color = Color(0xFFFACC15).copy(alpha = 0.9f),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 8.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .background(Color(car.primaryHex), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = car.name,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isCareer) {
                                    Text(
                                        text = if (car.category == CarCategoryId.BRAZUKA) "BR" else car.category.id,
                                        color = Color(car.category.accentHex),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 7.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            Text(
                                text = if (cardNeedsBuy) "COMPRAR · ${cardCost?.pointsCost ?: 0} pts" else "\"${car.codename.ifBlank { car.tagline }}\"",
                                color = if (cardNeedsBuy) CombatColors.AmberLight else CombatColors.AmberGold.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (cardNeedsBuy) {
                            Icon(
                                imageVector = Icons.Filled.ShoppingCart,
                                contentDescription = "Comprar",
                                tint = CombatColors.AmberGold,
                                modifier = Modifier.size(14.dp)
                            )
                        } else if (!isOpen) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Bloqueado",
                                tint = CombatColors.RoseAlert,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatProgressRow(label: String, value: Int, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = label, color = CombatColors.SlateMuted, style = MaterialTheme.typography.labelSmall, fontSize = 8.sp)
            Text(text = "$value", color = Color.White, style = MaterialTheme.typography.labelSmall, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.12f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((value / 100f).coerceIn(0.05f, 1f))
                    .background(color)
            )
        }
    }
}

@Composable
private fun TechSpecChip(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Color(0x8804070D), RoundedCornerShape(5.dp))
            .padding(horizontal = 4.dp, vertical = 2.5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = CombatColors.SlateMuted,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 6.5.sp,
            maxLines = 1
        )
        Text(
            text = value,
            color = valueColor,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun engineArchitectureShortLabel(arch: EngineArchitecture): String = when (arch) {
    EngineArchitecture.I4_ECONOMY -> "I4"
    EngineArchitecture.BOXER_AIRCOOLED -> "Boxer 4"
    EngineArchitecture.BOXER_TURBO_RALLY -> "Boxer 4T"
    EngineArchitecture.I4_TURBO_STREET -> "I4 Turbo"
    EngineArchitecture.I5_QUATTRO_TURBO -> "I5 Turbo"
    EngineArchitecture.V8_CLASSIC_MUSCLE -> "V8 Muscle"
    EngineArchitecture.V8_TRUCK_SUV -> "V8 Torque"
    EngineArchitecture.I6_JDM_TWIN_TURBO -> "I6 Bi-T"
    EngineArchitecture.V6_EXECUTIVE -> "V6"
    EngineArchitecture.V6_VTEC_HIGH_REV -> "V6 VTEC"
    EngineArchitecture.V8_EXOTIC_EURO -> "V8 Bi-T"
    EngineArchitecture.V8_FLATPLANE_DTM -> "V8 Race"
    EngineArchitecture.FLAT6_GT3 -> "Flat-6"
    EngineArchitecture.V12_EXOTIC_SCREAM -> "V12"
    EngineArchitecture.HYBRID_LMP1 -> "Híbrido"
    EngineArchitecture.EV_HYPERCAR -> "Elétrico"
}
