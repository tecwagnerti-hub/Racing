package com.example.ui.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.Catalog
import com.example.combatroad.model.PowerUpSlotUi
import com.example.combatroad.model.PowerUpType
import com.example.ui.theme.CombatColors
import kotlin.math.ceil

/**
 * Right-side power-up control cluster for Touch control mode (positioned around mid-right / slightly above center).
 * Provides TROCAR (cycle bag slot), USAR (activates natively - Mine drops backward),
 * and directional arrows ↑ (forward) / ↓ (backward) enabled dynamically per active power-up capabilities.
 */
@Composable
fun TouchPowerUpPanel(
    slots: List<PowerUpSlotUi>,
    activeSlot: Int,
    controlsLocked: Boolean,
    onCycleSlot: () -> Unit,
    onFirePowerUp: (backward: Boolean?) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSlotUi = slots.getOrNull(activeSlot)
    val activePowerUp = activeSlotUi?.type
    val activeMeta = activePowerUp?.let { Catalog.POWERUP_META[it] }
    val activeColor = activeMeta?.let { Color(it.colorHex) } ?: CombatColors.CyanNeon
    val hasAnyPowerUp = slots.any { it.type != null }

    val canUse = !controlsLocked && activePowerUp != null
    val canForward = canUse && activeMeta?.canFireForward == true
    val canBackward = canUse && activeMeta?.canFireBackward == true
    val isDefaultBackward = activeMeta?.defaultBackward == true

    Row(
        modifier = modifier
            .pointerInput(Unit) {
                // Consume touches anywhere inside the cluster gap so taps never leak to right steering
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        ev.changes.forEach { it.consume() }
                    }
                }
            }
            .testTag("touch_powerup_panel"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Left: TROCAR (Cycle Power-Up Slot) + 3-slot visual indicator dots
        val swapEnabled = !controlsLocked && hasAnyPowerUp
        Column(
            modifier = Modifier
                .size(width = 58.dp, height = 56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (swapEnabled) CombatColors.DeepSpace.copy(alpha = 0.84f)
                    else CombatColors.DeepSpace.copy(alpha = 0.42f)
                )
                .border(
                    width = if (swapEnabled) 1.5.dp else 1.dp,
                    color = if (swapEnabled) Color.White.copy(alpha = 0.58f) else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp)
                )
                .testTag("touch_powerup_swap")
                .pointerInput(swapEnabled) {
                    detectTapGestures { if (swapEnabled) onCycleSlot() }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.SwapHoriz,
                contentDescription = "Trocar Power-Up",
                tint = if (swapEnabled) Color.White else CombatColors.SlateMuted.copy(alpha = 0.45f),
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = "TROCAR",
                color = if (swapEnabled) Color.White.copy(alpha = 0.92f) else CombatColors.SlateMuted.copy(alpha = 0.45f),
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.labelSmall
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0 until 3) {
                    val slotType = slots.getOrNull(i)?.type
                    val dotColor = slotType?.let { Color(Catalog.POWERUP_META[it]?.colorHex ?: 0xFFFFFFFF.toInt()) }
                        ?: Color.White.copy(alpha = 0.20f)
                    val isSelected = i == activeSlot
                    Box(
                        modifier = Modifier
                            .size(width = if (isSelected) 11.dp else 6.dp, height = 6.dp)
                            .clip(CircleShape)
                            .background(if (slotType != null) dotColor else dotColor.copy(alpha = if (isSelected) 0.55f else 0.22f))
                    )
                }
            }
        }

        // Right Column: ↑ (Frente) | USAR (Main Tile) | ↓ (Trás)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Forward Arrow Button (↑)
            DirectionFireArrowButton(
                icon = Icons.Filled.KeyboardArrowUp,
                contentDescription = "Lançar Power-Up para Frente",
                enabled = canForward,
                isNativeDefault = canForward && !isDefaultBackward,
                accent = activeColor,
                testTag = "touch_powerup_fire_forward",
                onClick = { onFirePowerUp(false) }
            )

            // Center Main Use Button (USAR)
            Box(
                modifier = Modifier
                    .size(width = 66.dp, height = 64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (activePowerUp != null) {
                            Brush.verticalGradient(
                                listOf(
                                    activeColor.copy(alpha = 0.34f),
                                    CombatColors.DeepSpace.copy(alpha = 0.88f)
                                )
                            )
                        } else {
                            Brush.verticalGradient(
                                listOf(
                                    CombatColors.DeepSpace.copy(alpha = 0.62f),
                                    CombatColors.DeepSpace.copy(alpha = 0.48f)
                                )
                            )
                        }
                    )
                    .border(
                        width = if (canUse) 2.2.dp else 1.dp,
                        color = if (canUse) activeColor else Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .testTag("touch_powerup_use")
                    .pointerInput(canUse, activePowerUp) {
                        detectTapGestures { if (canUse) onFirePowerUp(null) }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (activePowerUp != null) {
                    PowerUpGlyph(type = activePowerUp, size = 44.dp)

                    // Native direction micro-badge so player knows tap direction (↓ for Mine!)
                    if (activeMeta?.canFireForward == true || activeMeta?.canFireBackward == true) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(3.dp)
                                .background(activeColor.copy(alpha = 0.92f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 2.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDefaultBackward) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                                contentDescription = if (isDefaultBackward) "Padrão para Trás" else "Padrão para Frente",
                                tint = CombatColors.DeepSpace,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }

                    // Charges badge
                    val charges = activeSlotUi.charges
                    if (charges > 1 || activePowerUp == PowerUpType.BOLT) {
                        Text(
                            text = "x$charges",
                            color = CombatColors.DeepSpace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                                .background(CombatColors.AmberLight, RoundedCornerShape(4.dp))
                                .padding(horizontal = 3.dp, vertical = 1.dp)
                        )
                    }

                    // Expiration countdown badge
                    if (activeSlotUi.expireTimer > 0f) {
                        Text(
                            text = "${ceil(activeSlotUi.expireTimer).toInt()}s",
                            color = Color.White,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .background(
                                    if (activeSlotUi.expireTimer <= 4f) CombatColors.RoseAlert else CombatColors.CyanNeon,
                                    RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 3.dp, vertical = 1.dp)
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = "Usar Power-Up",
                            tint = CombatColors.SlateMuted.copy(alpha = 0.48f),
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "USAR",
                            color = CombatColors.SlateMuted.copy(alpha = 0.48f),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            // Backward Arrow Button (↓)
            DirectionFireArrowButton(
                icon = Icons.Filled.KeyboardArrowDown,
                contentDescription = "Lançar Power-Up para Trás",
                enabled = canBackward,
                isNativeDefault = canBackward && isDefaultBackward,
                accent = activeColor,
                testTag = "touch_powerup_fire_backward",
                onClick = { onFirePowerUp(true) }
            )
        }
    }
}

@Composable
private fun DirectionFireArrowButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    isNativeDefault: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor = when {
        enabled && isNativeDefault -> accent.copy(alpha = 0.42f)
        enabled -> CombatColors.DeepSpace.copy(alpha = 0.86f)
        else -> CombatColors.DeepSpace.copy(alpha = 0.34f)
    }
    val borderColor = when {
        enabled && isNativeDefault -> accent
        enabled -> accent.copy(alpha = 0.72f)
        else -> Color.White.copy(alpha = 0.14f)
    }
    val iconTint = when {
        enabled && isNativeDefault -> Color.White
        enabled -> accent
        else -> CombatColors.SlateMuted.copy(alpha = 0.42f)
    }

    Box(
        modifier = Modifier
            .size(width = 56.dp, height = 48.dp)
            .alpha(if (enabled) 1f else 0.42f)
            .clip(RoundedCornerShape(13.dp))
            .background(bgColor)
            .border(
                width = if (enabled && isNativeDefault) 2.dp else 1.2.dp,
                color = borderColor,
                shape = RoundedCornerShape(13.dp)
            )
            .testTag(testTag)
            .pointerInput(enabled) {
                detectTapGestures { if (enabled) onClick() }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(30.dp)
        )
    }
}
