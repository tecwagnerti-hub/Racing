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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.combatroad.game.CareerEconomy
import com.example.combatroad.game.Catalog
import com.example.combatroad.game.VehiclePhysics
import com.example.combatroad.model.*
import com.example.combatroad.viewmodel.CarSelectFocusZone
import com.example.ui.theme.CombatColors

@Composable
fun CarSelectOverlay(
    raceMode: RaceMode,
    selectedCategory: CarCategoryId,
    selectedCar: CarSpec,
    careerPoints: Int,
    cashBalance: Int = 0,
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
    val displayCars = remember(isCareer, selectedCategory) {
        if (isCareer) CareerEconomy.getUnifiedCareerQueue()
        else Catalog.getCarsByCategory(selectedCategory)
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
                    color = CombatColors.SlateMuted,
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold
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

        // Left compact vehicle badge (strict silhouette lock card when hidden; buy card when revealed)
        val borderAccent = when {
            hideDetails -> Color(0xFF475569)
            needsPurchase -> CombatColors.AmberGold
            isCareer -> CombatColors.CyanNeon
            else -> Color(selectedCar.category.accentHex)
        }
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp, bottom = 74.dp, top = 58.dp)
                .width(256.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            CombatColors.DeepSpace.copy(alpha = 0.90f),
                            CombatColors.PanelDark.copy(alpha = 0.86f)
                        )
                    ),
                    RoundedCornerShape(12.dp)
                )
                .border(1.dp, borderAccent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (hideDetails) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "GARAGEM #${unlockCost.queuePosition}",
                        color = CombatColors.SlateMuted,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = "Bloqueado", tint = CombatColors.RoseAlert, modifier = Modifier.size(13.dp))
                        Text("BLOQUEADO", color = CombatColors.RoseAlert, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .background(Color(0xFF060A12), RoundedCornerShape(8.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.DirectionsCar,
                        contentDescription = "Silhueta oculta",
                        tint = Color(0xFF1E293B),
                        modifier = Modifier.size(44.dp)
                    )
                }

                Text(
                    text = "???",
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Carro sob capa — libere para revelar modelo e atributos.",
                    color = CombatColors.SlateMuted,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp
                )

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
                        Text("${unlockCost.pointsCost} PTS", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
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
                        Text("${unlockCost.cashCost} CASH", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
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
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isCareer) {
                        val posLabel = if (selectedCarIdx >= 0 && displayCars.isNotEmpty()) {
                            " · ${selectedCarIdx + 1}/${displayCars.size}"
                        } else ""
                        Text(
                            text = (if (selectedCar.category == CarCategoryId.BRAZUKA) "BRAZUKA" else "CLASSE ${selectedCar.category.id}") + posLabel,
                            color = Color(selectedCar.category.accentHex),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    } else {
                        val posLabel = if (selectedCarIdx >= 0 && displayCars.isNotEmpty()) {
                            " (${selectedCarIdx + 1}/${displayCars.size})"
                        } else ""
                        Text(
                            text = "GARAGEM #${unlockCost.queuePosition}$posLabel",
                            color = CombatColors.CyanNeon,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    val styleColor = when (handlingStyle) {
                        HandlingStyle.DRIFT -> CombatColors.AmberGold
                        HandlingStyle.GRIP -> CombatColors.CyanNeon
                        HandlingStyle.BALANCED -> CombatColors.EmeraldGo
                    }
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

                Text(
                    text = selectedCar.name,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "\"$codename\"",
                    color = CombatColors.AmberGold,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                StatProgressRow("VELOCIDADE", selectedCar.stats.speed, CombatColors.CyanNeon)
                StatProgressRow("ACELERAÇÃO", selectedCar.stats.acceleration, CombatColors.AmberGold)
                StatProgressRow("ADERÊNCIA", selectedCar.stats.handling, CombatColors.EmeraldGo)

                if (needsPurchase) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CombatColors.AmberGold.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                            .border(1.dp, CombatColors.AmberGold.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = CombatColors.AmberGold, modifier = Modifier.size(12.dp))
                        Text(
                            text = "COMPRE COM PONTOS OU CASH PARA CORRER",
                            color = CombatColors.AmberLight,
                            fontSize = 8.5.sp,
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
                        modifier = Modifier.fillMaxWidth(),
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
                            Text(
                                text = "CARRO #${idx + 1}",
                                color = Color(0xFF94A3B8),
                                style = MaterialTheme.typography.titleMedium,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${cardCost?.pointsCost ?: 0} pts · ${cardCost?.cashCost ?: 0} Cash",
                                color = Color(0xFFFACC15).copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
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
                            Text(
                                text = car.name,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = label, color = CombatColors.SlateMuted, style = MaterialTheme.typography.labelSmall, fontSize = 8.5.sp)
            Text(text = "$value", color = Color.White, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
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
