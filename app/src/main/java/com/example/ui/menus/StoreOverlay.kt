package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.CareerEconomy
import com.example.combatroad.game.StoreCarBundle
import com.example.combatroad.game.StoreCashPack
import com.example.combatroad.game.StorePointPack
import com.example.combatroad.model.CareerRecords
import com.example.combatroad.viewmodel.MenuGamepadAction
import com.example.ui.theme.CombatColors
import com.example.ui.theme.InterFamily
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow

private enum class StoreTab(val label: String, val icon: ImageVector) {
    CASH("CASH", Icons.Filled.Diamond),
    BUNDLES("PACOTES", Icons.Filled.DirectionsCar),
    POINTS("PONTOS", Icons.Filled.EmojiEvents),
    CODES("CÓDIGOS", Icons.Filled.Key)
}

private val StoreSlantShape = GenericShape { size, _ ->
    val slant = size.height * 0.2f
    moveTo(slant, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - slant, size.height)
    lineTo(0f, size.height)
    close()
}

@Composable
fun StoreOverlay(
    career: CareerRecords,
    onOrbitShowcase: (dx: Float, dy: Float) -> Unit,
    onBuyBundle: (StoreCarBundle) -> Pair<Boolean, String>,
    onBuyPoints: (StorePointPack) -> Pair<Boolean, String>,
    onBuyCheatPass: () -> Pair<Boolean, String>,
    onBack: () -> Unit,
    menuGamepadActions: SharedFlow<MenuGamepadAction>? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var activeTab by remember { mutableStateOf(StoreTab.CASH) }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var selectedCashPack by remember { mutableStateOf<StoreCashPack?>(null) }
    val bundles = remember { CareerEconomy.buildCarBundles() }
    val firstTabFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(80L)
        runCatching { firstTabFocus.requestFocus() }
    }
    LaunchedEffect(menuGamepadActions) {
        menuGamepadActions?.collect { action ->
            val tabs = StoreTab.entries
            val idx = tabs.indexOf(activeTab).coerceAtLeast(0)
            when (action) {
                MenuGamepadAction.TAB_PREV -> {
                    activeTab = tabs[(idx - 1 + tabs.size) % tabs.size]
                    feedback = null
                }
                MenuGamepadAction.TAB_NEXT -> {
                    activeTab = tabs[(idx + 1) % tabs.size]
                    feedback = null
                }
                else -> {}
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("store_overlay")
    ) {
        // Keep 3D garage alive behind the store overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xEE05070C),
                            Color(0xCC070A10),
                            Color(0x6605070C)
                        )
                    )
                )
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onOrbitShowcase(dragAmount.x, dragAmount.y)
                    }
                }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar: Back + Title + Currency Balances
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    var backFocused by remember { mutableStateOf(false) }
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .onFocusChanged { backFocused = it.isFocused }
                            .background(
                                if (backFocused) Color(0xB81E293B) else Color(0x66090E17),
                                RoundedCornerShape(2.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = if (backFocused) Color.White else Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(2.dp)
                            )
                            .testTag("store_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar ao menu",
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
                            text = "LOJA OFICIAL",
                            color = Color(0xFFF8FAFC),
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            letterSpacing = 2.6.sp
                        )
                        Text(
                            text = "PACOTES & MELHORIAS",
                            color = Color(0xFF94A3B8),
                            fontFamily = OrbitronFamily,
                            fontSize = 7.5.sp,
                            letterSpacing = 1.4.sp
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyPill(
                        icon = Icons.Filled.Diamond,
                        value = "${career.cashBalance} CASH",
                        accent = Color(0xFFFACC15),
                        tag = "store_cash_balance"
                    )
                    CurrencyPill(
                        icon = Icons.Filled.EmojiEvents,
                        value = "${career.careerPoints} PTS",
                        accent = CombatColors.CyanNeon,
                        tag = "store_points_balance"
                    )
                }
            }

            feedback?.let { (ok, msg) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (ok) CombatColors.EmeraldGo.copy(alpha = 0.16f) else CombatColors.RoseAlert.copy(alpha = 0.16f),
                            RoundedCornerShape(2.dp)
                        )
                        .border(
                            1.dp,
                            if (ok) CombatColors.EmeraldGo.copy(alpha = 0.5f) else CombatColors.RoseAlert.copy(alpha = 0.5f),
                            RoundedCornerShape(2.dp)
                        )
                        .clickable { feedback = null }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.Info,
                        contentDescription = null,
                        tint = if (ok) CombatColors.EmeraldGo else CombatColors.RoseAlert,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = msg,
                        color = Color.White,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Main content split: Left tabs + Right scrollable pane
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier.width(156.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StoreTab.entries.forEachIndexed { tIdx, tab ->
                        val selected = activeTab == tab
                        var tabFocused by remember { mutableStateOf(false) }
                        val accent = when (tab) {
                            StoreTab.CASH -> CombatColors.AmberGold
                            StoreTab.BUNDLES -> CombatColors.EmeraldGo
                            StoreTab.POINTS -> CombatColors.CyanNeon
                            StoreTab.CODES -> CombatColors.AmberGold
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .then(if (tIdx == 0) Modifier.focusRequester(firstTabFocus) else Modifier)
                                .onFocusChanged { fs ->
                                    tabFocused = fs.isFocused
                                    if (fs.isFocused && !selected) {
                                        activeTab = tab
                                        feedback = null
                                    }
                                }
                                .background(
                                    when {
                                        selected -> if (tabFocused) Color.White else Color(0xFFF1F5F9)
                                        tabFocused -> Color(0xB81E293B)
                                        else -> Color(0x66090E17)
                                    },
                                    RoundedCornerShape(2.dp)
                                )
                                .clickable {
                                    activeTab = tab
                                    feedback = null
                                }
                                .testTag("store_tab_${tab.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(if (selected || tabFocused) 4.dp else 2.dp)
                                    .fillMaxHeight()
                                    .background(if (selected || tabFocused) accent else Color.White.copy(alpha = 0.24f))
                            )
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) Color(0xFF070B11) else Color(0xFFCBD5E1),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = tab.label,
                                    color = if (selected) Color(0xFF070B11) else Color(0xFFF8FAFC),
                                    fontFamily = RajdhaniFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    letterSpacing = 1.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "L1/R1 ABAS · A OK · B SAIR",
                        color = CombatColors.SlateMuted.copy(alpha = 0.85f),
                        fontFamily = OrbitronFamily,
                        fontSize = 8.sp,
                        letterSpacing = 0.5.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Color(0xD80A0E16), RoundedCornerShape(2.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(2.dp))
                        .padding(14.dp)
                ) {
                    Crossfade(targetState = activeTab, label = "storeTab") { tab ->
                        when (tab) {
                            StoreTab.CASH -> CashPacksPane(
                                onSelectPack = { selectedCashPack = it }
                            )
                            StoreTab.BUNDLES -> BundlesPane(
                                bundles = bundles,
                                career = career,
                                onBuy = { bundle -> feedback = onBuyBundle(bundle) }
                            )
                            StoreTab.POINTS -> PointsPacksPane(
                                cashBalance = career.cashBalance,
                                onBuy = { pack -> feedback = onBuyPoints(pack) }
                            )
                            StoreTab.CODES -> CheatPassPane(
                                career = career,
                                onBuy = { feedback = onBuyCheatPass() }
                            )
                        }
                    }
                }
            }
        }

        // Honest payment verification notice dialog (never simulates paid settlement!)
        selectedCashPack?.let { pack ->
            CashCheckoutInfoDialog(
                pack = pack,
                onDismiss = { selectedCashPack = null }
            )
        }
    }
}

@Composable
private fun CurrencyPill(
    icon: ImageVector,
    value: String,
    accent: Color,
    tag: String
) {
    Row(
        modifier = Modifier
            .background(Color(0xFF121822), RoundedCornerShape(2.dp))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(2.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
        Text(
            text = value,
            color = Color.White,
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun CashPacksPane(onSelectPack: (StoreCashPack) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "COMPRAR CASH",
            color = Color(0xFFFACC15),
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.5.sp
        )
        Text(
            text = "Pacotes a partir de US$ 0,25 via Pix (${CareerEconomy.PIX_EMAIL}). O crédito de Cash depende de confirmação em servidor/Google Play Billing.",
            color = CombatColors.SlateMuted,
            fontFamily = InterFamily,
            fontSize = 11.sp
        )

        CareerEconomy.CASH_PACKS.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { pack ->
                    var packFocused by remember { mutableStateOf(false) }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { packFocused = it.isFocused }
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (packFocused) Color(0xFF1D2736) else Color(0xFF121822))
                            .border(
                                width = if (packFocused) 2.5.dp else 1.dp,
                                color = if (packFocused) Color.White else Color(0xFFFACC15).copy(alpha = 0.35f),
                                shape = RoundedCornerShape(2.dp)
                            )
                            .clickable { onSelectPack(pack) }
                            .padding(12.dp)
                            .testTag("store_cash_pack_${pack.id}"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pack.title,
                                color = Color.White,
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            pack.bonusLabel?.let { b ->
                                Text(
                                    text = b,
                                    color = Color(0xFF06080C),
                                    fontFamily = OrbitronFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 7.5.sp,
                                    modifier = Modifier
                                        .background(Color(0xFFFACC15), RoundedCornerShape(2.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Diamond, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(16.dp))
                            Text(
                                text = "${pack.cashAmount} Cash",
                                color = Color(0xFFFACC15),
                                fontFamily = OrbitronFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 36.dp)
                                .background(Color(0xFFFACC15).copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                                .border(1.dp, Color(0xFFFACC15).copy(alpha = 0.5f), RoundedCornerShape(2.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = pack.priceUsdLabel,
                                color = Color.White,
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BundlesPane(
    bundles: List<StoreCarBundle>,
    career: CareerRecords,
    onBuy: (StoreCarBundle) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "PACOTES DE CARROS",
            color = CombatColors.EmeraldGo,
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.5.sp
        )
        Text(
            text = "Desbloqueie vários carros de uma vez no Modo Carreira usando seu saldo de Cash.",
            color = CombatColors.SlateMuted,
            fontFamily = InterFamily,
            fontSize = 11.sp
        )

        bundles.forEach { bundle ->
            val owned = career.purchasedBundleIds.contains(bundle.id)
            val accent = Color(bundle.accentHex)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF121822), RoundedCornerShape(2.dp))
                    .border(1.dp, accent.copy(alpha = if (owned) 0.6f else 0.35f), RoundedCornerShape(2.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(accent.copy(alpha = 0.16f), RoundedCornerShape(2.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = bundle.title,
                        color = Color.White,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = bundle.subtitle,
                        color = CombatColors.SlateMuted,
                        fontFamily = InterFamily,
                        fontSize = 11.sp
                    )
                }
                var buyFocused by remember { mutableStateOf(false) }
                Button(
                    onClick = { onBuy(bundle) },
                    enabled = !owned && career.cashBalance >= bundle.cashCost,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color(0xFF06080C),
                        disabledContainerColor = Color(0xFF1F2937),
                        disabledContentColor = CombatColors.SlateMuted
                    ),
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .onFocusChanged { buyFocused = it.isFocused }
                        .then(
                            if (buyFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(2.dp))
                            else Modifier
                        )
                        .testTag("store_bundle_${bundle.id}")
                ) {
                    Text(
                        text = if (owned) "ADQUIRIDO" else "${bundle.cashCost} CASH",
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PointsPacksPane(
    cashBalance: Int,
    onBuy: (StorePointPack) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "COMPRAR PONTOS DE CARREIRA",
            color = CombatColors.CyanNeon,
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.5.sp
        )
        Text(
            text = "Troque seu Cash por pontos para avançar e liberar carros mais rápido.",
            color = CombatColors.SlateMuted,
            fontFamily = InterFamily,
            fontSize = 11.sp
        )

        CareerEconomy.POINT_PACKS.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { pack ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(Color(0xFF121822), RoundedCornerShape(2.dp))
                            .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.35f), RoundedCornerShape(2.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pack.title,
                                color = Color.White,
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            pack.badge?.let { b ->
                                Text(
                                    text = b,
                                    color = Color(0xFF06080C),
                                    fontFamily = OrbitronFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 7.5.sp,
                                    modifier = Modifier
                                        .background(CombatColors.CyanNeon, RoundedCornerShape(2.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        var ptFocused by remember { mutableStateOf(false) }
                        Button(
                            onClick = { onBuy(pack) },
                            enabled = cashBalance >= pack.cashCost,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CombatColors.CyanNeon,
                                contentColor = Color(0xFF06080C),
                                disabledContainerColor = Color(0xFF1F2937),
                                disabledContentColor = CombatColors.SlateMuted
                            ),
                            shape = RoundedCornerShape(2.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .onFocusChanged { ptFocused = it.isFocused }
                                .then(
                                    if (ptFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(2.dp))
                                    else Modifier
                                )
                                .testTag("store_points_${pack.id}")
                        ) {
                            Text(
                                text = "TROCAR · ${pack.cashCost} CASH",
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CheatPassPane(
    career: CareerRecords,
    onBuy: () -> Unit
) {
    val owned = career.cheatPassPurchased
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "PASSE DE CÓDIGOS SECRETOS",
            color = CombatColors.AmberGold,
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.5.sp
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF121822), RoundedCornerShape(2.dp))
                .border(1.5.dp, CombatColors.AmberGold.copy(alpha = if (owned) 0.7f else 0.4f), RoundedCornerShape(2.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Key,
                    contentDescription = null,
                    tint = CombatColors.AmberGold,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (owned) "ACESSO VIP ATIVO" else "LIBERAÇÃO PERMANENTE",
                        color = Color.White,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "Os códigos secretos só funcionam com este passe ativado.",
                        color = CombatColors.SlateMuted,
                        fontFamily = InterFamily,
                        fontSize = 11.5.sp
                    )
                }
            }

            var passFocused by remember { mutableStateOf(false) }
            Button(
                onClick = onBuy,
                enabled = !owned && career.cashBalance >= CareerEconomy.CHEAT_PASS_CASH_COST,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CombatColors.AmberGold,
                    contentColor = Color(0xFF06080C),
                    disabledContainerColor = if (owned) CombatColors.EmeraldGo.copy(alpha = 0.25f) else Color(0xFF1F2937),
                    disabledContentColor = if (owned) CombatColors.EmeraldGo else CombatColors.SlateMuted
                ),
                shape = RoundedCornerShape(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .onFocusChanged { passFocused = it.isFocused }
                    .then(
                        if (passFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(2.dp))
                        else Modifier
                    )
                    .testTag("store_buy_cheat_pass")
            ) {
                Text(
                    text = if (owned) "PASSE ATIVADO" else "ATIVAR POR ${CareerEconomy.CHEAT_PASS_CASH_COST} CASH",
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
private fun CashCheckoutInfoDialog(
    pack: StoreCashPack,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1420),
        titleContentColor = Color.White,
        textContentColor = CombatColors.SlateText,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Diamond, contentDescription = null, tint = Color(0xFFFACC15))
                Text(
                    text = "${pack.title} · ${pack.priceUsdLabel}",
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Conteúdo: ${pack.cashAmount} Cash para liberar carros, pacotes, pontos e o Passe de Códigos.",
                    fontFamily = InterFamily,
                    fontSize = 12.5.sp,
                    color = Color.White
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF151D2C), RoundedCornerShape(2.dp))
                        .border(1.dp, Color(0xFFFACC15).copy(alpha = 0.4f), RoundedCornerShape(2.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "CHAVE PIX (E-MAIL)",
                        fontFamily = OrbitronFamily,
                        fontSize = 9.sp,
                        color = Color(0xFFFACC15)
                    )
                    Text(
                        text = CareerEconomy.PIX_EMAIL,
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                }
                Text(
                    text = "Aviso: a verificação automática de pagamento (Pix/Google Play Billing) ainda não está conectada. Nenhuma cobrança foi feita e o saldo de Cash não é liberado automaticamente sem confirmação real do pagamento.",
                    fontFamily = InterFamily,
                    fontSize = 11.sp,
                    color = CombatColors.SlateMuted
                )
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(CareerEconomy.PIX_EMAIL))
                        copied = true
                    },
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("store_copy_pix_button")
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                        contentDescription = "Copiar chave Pix",
                        tint = Color(0xFFFACC15),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (copied) "E-mail Pix copiado!" else "Copiar e-mail Pix",
                        color = Color.White,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFACC15),
                    contentColor = Color(0xFF06080C)
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Text("ENTENDI", fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold)
            }
        }
    )
}
