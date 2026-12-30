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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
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
                modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0x99070B12), RoundedCornerShape(2.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                        .testTag("car_select_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        tint = Color.White
                    )
                }

                if (isCareer) {
                    // Class-free Career progress & currency bar
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .background(Color(0x99070B12), RoundedCornerShape(2.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CARREIRA · #${unlockCost.queuePosition}/${displayCars.size}",
                            color = Color(0xFFF8FAFC),
                            fontFamily = OrbitronFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Box(Modifier.width(1.dp).height(18.dp).background(Color.White.copy(alpha = 0.14f)))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = CombatColors.CyanNeon, modifier = Modifier.size(13.dp))
                            Text("$careerPoints PTS", color = CombatColors.CyanNeon, fontFamily = OrbitronFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Diamond, contentDescription = null, tint = CombatColors.AmberGold, modifier = Modifier.size(13.dp))
                            Text("$cashBalance CASH", color = CombatColors.AmberGold, fontFamily = OrbitronFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    // Flat Grid 2 Category tabs (only outside Career mode)
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .background(Color(0x99070B12), RoundedCornerShape(2.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
                            .horizontalScroll(rememberScrollState())
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        categories.forEach { cat ->
                            val active = cat == selectedCategory
                            val accentColor = Color(cat.accentHex)
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp)
                                    .fillMaxHeight()
                                    .background(
                                        if (active) Color(0xFFF1F5F9) else Color.Transparent,
                                        RoundedCornerShape(1.dp)
                                    )
                                    .drawBehind {
                                        if (active) {
                                            val barH = 2.dp.toPx()
                                            drawRect(
                                                color = accentColor,
                                                topLeft = Offset(0f, size.height - barH),
                                                size = Size(size.width, barH)
                                            )
                                        }
                                    }
                                    .clickable { onSelectCategory(cat) }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (cat == CarCategoryId.BRAZUKA) "BR" else cat.id,
                                    color = if (active) Color(0xFF070B11) else Color(0xFFCBD5E1),
                                    fontFamily = RajdhaniFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Stark off-white Grid 2 primary CTA strip
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .background(
                        if (unlocked) Color(0xFFF1F5F9) else Color(0x99070B12),
                        RoundedCornerShape(2.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = if (unlocked) Color(0xFFF1F5F9) else Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(2.dp)
                    )
                    .clickable(enabled = unlocked, onClick = onNext)
                    .testTag("car_select_next_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(if (unlocked) 4.dp else 2.dp)
                        .fillMaxHeight()
                        .background(if (unlocked) CombatColors.AmberGold else CombatColors.RoseAlert.copy(alpha = 0.6f))
                )
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!unlocked) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = CombatColors.RoseAlert, modifier = Modifier.size(16.dp))
                        Text(
                            text = "${unlockCost.pointsCost} PTS / ${unlockCost.cashCost} C",
                            color = Color(0xFF94A3B8),
                            fontFamily = OrbitronFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = "ESCOLHER PISTA",
                            color = Color(0xFF070B11),
                            fontFamily = RajdhaniFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.8.sp
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = Color(0xFF070B11),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }

        // Left vehicle specification panel — clean GRID 2 flat motorsport telemetry style
        val borderAccent = when {
            hideDetails -> CombatColors.RoseAlert
            needsPurchase -> CombatColors.AmberGold
            isCareer -> Color(0xFFF8FAFC)
            else -> Color(selectedCar.category.accentHex)
        }
        val styleColor = when (handlingStyle) {
            HandlingStyle.DRIFT -> CombatColors.AmberGold
            HandlingStyle.GRIP -> CombatColors.CyanNeon
            HandlingStyle.BALANCED -> CombatColors.EmeraldGo
        }
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 18.dp, bottom = 76.dp, top = 60.dp)
                .width(268.dp)
                .height(IntrinsicSize.Min)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xD9070B11),
                            Color(0xB80B1018),
                            Color(0x780B1018)
                        )
                    ),
                    RoundedCornerShape(2.dp)
                )
        ) {
            // Crisp vertical GRID 2 motorsport accent rail
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(borderAccent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header meta bar (class + sharp inverted style/secret tag)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val headerLabel = if (isCareer) {
                            val classTag = if (selectedCar.category == CarCategoryId.BRAZUKA) "BR·D" else selectedCar.category.id
                            val posLabel = if (selectedCarIdx >= 0 && displayCars.isNotEmpty()) {
                                "  ${(selectedCarIdx + 1).toString().padStart(2, '0')}/${displayCars.size.toString().padStart(2, '0')}"
                            } else ""
                            "CLASSE $classTag$posLabel"
                        } else {
                            val posLabel = if (selectedCarIdx >= 0 && displayCars.isNotEmpty()) {
                                "  ${(selectedCarIdx + 1).toString().padStart(2, '0')}/${displayCars.size.toString().padStart(2, '0')}"
                            } else ""
                            (if (selectedCar.category == CarCategoryId.BRAZUKA) "BRAZUKA" else "CLASSE ${selectedCar.category.id}") + posLabel
                        }
                        Text(
                            text = headerLabel,
                            color = Color(0xFF94A3B8),
                            fontFamily = OrbitronFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (hideDetails) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .background(CombatColors.RoseAlert, RoundedCornerShape(1.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Secreto e bloqueado",
                                    tint = Color(0xFF070B11),
                                    modifier = Modifier.size(9.dp)
                                )
                                Text(
                                    text = "SECRETO",
                                    color = Color(0xFF070B11),
                                    fontFamily = OrbitronFamily,
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .background(styleColor, RoundedCornerShape(1.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = handlingStyle.label,
                                    color = Color(0xFF070B11),
                                    fontFamily = OrbitronFamily,
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.9.sp
                                )
                            }
                        }
                    }

                    Text(
                        text = selectedCar.name.uppercase(),
                        color = Color(0xFFF8FAFC),
                        fontFamily = RajdhaniFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        lineHeight = 23.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = codename.uppercase(),
                            color = CombatColors.AmberGold.copy(alpha = 0.92f),
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.4.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (hideDetails) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .background(styleColor, RoundedCornerShape(1.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                            ) {
                                Text(
                                    text = handlingStyle.label,
                                    color = Color(0xFF070B11),
                                    fontFamily = OrbitronFamily,
                                    fontSize = 6.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Hairline divider
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.14f))
                )

                // Flat GRID 2 performance bars
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    StatProgressRow("VELOCIDADE", selectedCar.stats.speed, Color(0xFFF8FAFC))
                    StatProgressRow("ACELERAÇÃO", selectedCar.stats.acceleration, CombatColors.AmberGold)
                    StatProgressRow("ADERÊNCIA", selectedCar.stats.handling, Color(0xFFE2E8F0))
                    StatProgressRow("BLINDAGEM", selectedCar.stats.armor, Color(0xFFCBD5E1))
                }

                // Hairline divider
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.14f))
                )

                // Typographic 2x3 motorsport technical readout (zero nested rounded boxes)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TechSpecChip("VEL MÁX", "$topSpeedKmh KM/H", Color(0xFFF8FAFC), Modifier.weight(1f))
                        TechSpecChip("0–100", zeroToHundredLabel, CombatColors.AmberGold, Modifier.weight(1f))
                        TechSpecChip("MOTOR", engineLabel, Color(0xFFE2E8F0), Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TechSpecChip("TORQUE", "$torqueNm NM", Color(0xFFE2E8F0), Modifier.weight(1f))
                        TechSpecChip("PESO", "$massKg KG", Color(0xFFCBD5E1), Modifier.weight(1f))
                        TechSpecChip("CÂMBIO", gearLabel, Color(0xFFF8FAFC), Modifier.weight(1f))
                    }
                }

                val achievementForCar = remember(selectedCar.id) {
                    AchievementsManager.findAchievementForCar(selectedCar.id)
                }
                if (!unlocked && achievementForCar != null) {
                    val curVal = careerRecords?.let { AchievementsManager.getCurrentValue(achievementForCar, it) } ?: 0f
                    val targetVal = achievementForCar.targetValue
                    val frac = (curVal / targetVal.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .background(CombatColors.EmeraldGo.copy(alpha = 0.12f))
                            .testTag("car_achievement_mission_pill")
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .fillMaxHeight()
                                .background(CombatColors.EmeraldGo)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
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
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = achievementForCar.title.uppercase(),
                                        color = CombatColors.EmeraldGo,
                                        fontFamily = RajdhaniFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (careerRecords != null) {
                                    Text(
                                        text = "${curVal.toInt().coerceAtMost(targetVal.toInt())}/${targetVal.toInt()}",
                                        color = Color.White,
                                        fontFamily = OrbitronFamily,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = achievementForCar.description,
                                color = Color.White.copy(alpha = 0.80f),
                                fontFamily = RajdhaniFamily,
                                fontSize = 10.sp,
                                lineHeight = 12.sp
                            )
                            if (careerRecords != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .background(Color.White.copy(alpha = 0.14f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(frac)
                                            .background(CombatColors.EmeraldGo)
                                    )
                                }
                            }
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
                                containerColor = Color(0xFFF1F5F9),
                                contentColor = Color(0xFF070B11)
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(2.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .graphicsLayer {
                                    val s = if (ptsFocused) 1.04f else 1f
                                    scaleX = s; scaleY = s
                                }
                                .then(
                                    if (ptsFocused) Modifier.border(2.dp, CombatColors.AmberGold, RoundedCornerShape(2.dp))
                                    else Modifier
                                )
                                .testTag("car_unlock_points_button")
                        ) {
                            Text("${unlockCost.pointsCost} PTS", fontFamily = RajdhaniFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, maxLines = 1)
                        }
                        Button(
                            onClick = { unlockFeedback = onUnlockWithCash(selectedCar.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CombatColors.AmberGold,
                                contentColor = Color(0xFF070B11)
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(2.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .graphicsLayer {
                                    val s = if (cashFocused) 1.04f else 1f
                                    scaleX = s; scaleY = s
                                }
                                .then(
                                    if (cashFocused) Modifier.border(2.dp, Color.White, RoundedCornerShape(2.dp))
                                    else Modifier
                                )
                                .testTag("car_unlock_cash_button")
                        ) {
                            Text("${unlockCost.cashCost} CASH", fontFamily = RajdhaniFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, maxLines = 1)
                        }
                    }
                    displayedFeedback?.let { msg ->
                        Text(
                            text = msg,
                            color = CombatColors.AmberLight,
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    }
                } else if (needsPurchase) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = CombatColors.AmberGold, modifier = Modifier.size(12.dp))
                        Text(
                            text = "DESBLOQUEIE COM PONTOS OU CASH",
                            color = CombatColors.AmberGold,
                            fontFamily = OrbitronFamily,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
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
                                containerColor = Color(0xFFF1F5F9),
                                contentColor = Color(0xFF070B11)
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(2.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .graphicsLayer {
                                    val s = if (ptsFocused) 1.04f else 1f
                                    scaleX = s; scaleY = s
                                }
                                .then(
                                    if (ptsFocused) Modifier.border(2.dp, CombatColors.AmberGold, RoundedCornerShape(2.dp))
                                    else Modifier
                                )
                                .testTag("car_buy_points_button")
                        ) {
                            Text("${unlockCost.pointsCost} PTS", fontFamily = RajdhaniFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, maxLines = 1)
                        }
                        Button(
                            onClick = { unlockFeedback = onUnlockWithCash(selectedCar.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CombatColors.AmberGold,
                                contentColor = Color(0xFF070B11)
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(2.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .graphicsLayer {
                                    val s = if (cashFocused) 1.04f else 1f
                                    scaleX = s; scaleY = s
                                }
                                .then(
                                    if (cashFocused) Modifier.border(2.dp, Color.White, RoundedCornerShape(2.dp))
                                    else Modifier
                                )
                                .testTag("car_buy_cash_button")
                        ) {
                            Text("${unlockCost.cashCost} CASH", fontFamily = RajdhaniFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, maxLines = 1)
                        }
                    }
                    displayedFeedback?.let { msg ->
                        Text(
                            text = msg,
                            color = CombatColors.AmberLight,
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    }
                } else if (palettes.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "COR",
                            color = Color(0xFF94A3B8),
                            fontFamily = OrbitronFamily,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(end = 3.dp)
                        )
                        palettes.take(6).forEach { pal ->
                            val active = selectedCar.paletteId == pal.id
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { onSelectPalette(selectedCar.id, pal.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (active) 14.dp else 10.dp)
                                        .background(Color(pal.primaryHex), RoundedCornerShape(1.dp))
                                        .border(
                                            width = if (active) 1.8.dp else 0.75.dp,
                                            color = if (active) Color.White else Color.White.copy(alpha = 0.28f),
                                            shape = RoundedCornerShape(1.dp)
                                        )
                                )
                            }
                        }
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
                        .width(184.dp)
                        .height(IntrinsicSize.Min)
                        .background(
                            when {
                                selected -> Color(0xFFF1F5F9)
                                maskCard -> Color(0xD905080F)
                                else -> Color(0xBA070B12)
                            },
                            RoundedCornerShape(2.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) CombatColors.AmberGold else Color.White.copy(alpha = if (maskCard) 0.08f else 0.14f),
                            shape = RoundedCornerShape(2.dp)
                        )
                        .clickable { onSelectCar(car.id) }
                        .testTag("car_card_${car.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(if (selected) 4.dp else 2.dp)
                            .fillMaxHeight()
                            .background(
                                when {
                                    selected -> CombatColors.AmberGold
                                    maskCard -> CombatColors.RoseAlert.copy(alpha = 0.55f)
                                    else -> Color(car.primaryHex)
                                }
                            )
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (maskCard) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Bloqueado",
                                tint = if (selected) CombatColors.RoseAlert else CombatColors.RoseAlert.copy(alpha = 0.8f),
                                modifier = Modifier.size(14.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = car.name.uppercase(),
                                        color = if (selected) Color(0xFF070B11) else Color(0xFFE2E8F0),
                                        fontFamily = RajdhaniFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        letterSpacing = 0.8.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isCareer) {
                                        Text(
                                            text = if (car.category == CarCategoryId.BRAZUKA) "BR" else car.category.id,
                                            color = if (selected) Color(0xFF475569) else Color(car.category.accentHex),
                                            fontFamily = OrbitronFamily,
                                            fontSize = 7.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text(
                                    text = "${cardCost?.pointsCost ?: 0} PTS · ${cardCost?.cashCost ?: 0} C",
                                    color = if (selected) Color(0xFF475569) else CombatColors.AmberGold.copy(alpha = 0.88f),
                                    fontFamily = OrbitronFamily,
                                    fontSize = 7.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(16.dp)
                                    .background(Color(car.primaryHex))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = car.name.uppercase(),
                                        color = if (selected) Color(0xFF070B11) else Color(0xFFF8FAFC),
                                        fontFamily = RajdhaniFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        letterSpacing = 0.8.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isCareer) {
                                        Text(
                                            text = if (car.category == CarCategoryId.BRAZUKA) "BR" else car.category.id,
                                            color = if (selected) Color(0xFF475569) else Color(car.category.accentHex),
                                            fontFamily = OrbitronFamily,
                                            fontSize = 7.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text(
                                    text = if (cardNeedsBuy) "COMPRAR · ${cardCost?.pointsCost ?: 0} PTS" else car.codename.ifBlank { car.tagline },
                                    color = if (selected) Color(0xFF475569) else if (cardNeedsBuy) CombatColors.AmberLight else Color(0xFF94A3B8),
                                    fontFamily = OrbitronFamily,
                                    fontSize = 7.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (cardNeedsBuy) {
                                Icon(
                                    imageVector = Icons.Filled.ShoppingCart,
                                    contentDescription = "Comprar",
                                    tint = if (selected) Color(0xFF070B11) else CombatColors.AmberGold,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatProgressRow(label: String, value: Int, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = label,
                color = Color(0xFF94A3B8),
                fontFamily = OrbitronFamily,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp
            )
            Text(
                text = "$value",
                color = Color(0xFFF8FAFC),
                fontFamily = OrbitronFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Color.White.copy(alpha = 0.14f))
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
        modifier = modifier,
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = label,
            color = Color(0xFF64748B),
            fontFamily = OrbitronFamily,
            fontSize = 6.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.8.sp,
            maxLines = 1
        )
        Text(
            text = value,
            color = valueColor,
            fontFamily = RajdhaniFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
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
