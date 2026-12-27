package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.Catalog
import com.example.combatroad.model.PowerUpSlotUi
import com.example.combatroad.model.PowerUpType
import com.example.ui.theme.CombatColors
import kotlin.math.ceil

fun powerUpVector(type: PowerUpType): ImageVector = when (type) {
    PowerUpType.NITRO -> Icons.Filled.Bolt
    PowerUpType.SHUNT -> Icons.Filled.BlurOn
    PowerUpType.BARGE -> Icons.Filled.BlurCircular
    PowerUpType.SHIELD -> Icons.Filled.Shield
    PowerUpType.BOLT -> Icons.Filled.FlashOn
    PowerUpType.MINE -> Icons.Filled.WbSunny
    PowerUpType.REPAIR -> Icons.Filled.Build
    PowerUpType.SNOWBALL -> Icons.Filled.AcUnit
}

@Composable
fun PowerUpGlyph(
    type: PowerUpType,
    size: Dp = 24.dp,
    tintOverride: Color? = null,
    modifier: Modifier = Modifier
) {
    val meta = Catalog.POWERUP_META[type]
    val tint = tintOverride ?: Color(meta?.colorHex ?: 0xFF5CE1FF.toInt())
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = this.size.minDimension * 0.08f
            val corner = this.size.minDimension * 0.22f
            val rectSize = androidx.compose.ui.geometry.Size(this.size.width - pad * 2f, this.size.height - pad * 2f)
            val topLeft = Offset(pad, pad)
            // Dark smoked translucent glass fill
            drawRoundRect(
                color = Color(0xBB0A1220),
                topLeft = topLeft,
                size = rectSize,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner, corner)
            )
            // Outer neon halo
            drawRoundRect(
                color = tint.copy(alpha = 0.34f),
                topLeft = topLeft,
                size = rectSize,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner, corner),
                style = Stroke(width = 5.2f)
            )
            // Crisp neon LED tube border
            drawRoundRect(
                color = tint,
                topLeft = topLeft,
                size = rectSize,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner, corner),
                style = Stroke(width = 2.4f)
            )
            // Bright white-hot filament highlight
            drawRoundRect(
                color = Color.White.copy(alpha = 0.72f),
                topLeft = Offset(pad + 2.5f, pad + 2.5f),
                size = androidx.compose.ui.geometry.Size(rectSize.width - 5f, rectSize.height - 5f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner * 0.85f, corner * 0.85f),
                style = Stroke(width = 0.9f)
            )
        }
        Icon(
            imageVector = powerUpVector(type),
            contentDescription = meta?.name ?: type.name,
            tint = tint,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

@Composable
fun BlurBagOverlayTargets(
    slots: List<PowerUpSlotUi>,
    activeSlot: Int,
    onSelectSlot: (Int) -> Unit,
    onFireActive: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        slots.forEachIndexed { idx, slot ->
            val type = slot.type ?: return@forEachIndexed
            if (!slot.visible) return@forEachIndexed
            val meta = Catalog.POWERUP_META[type]
            val accent = Color(meta?.colorHex ?: 0xFF5CE1FF.toInt())
            val isActive = idx == activeSlot
            val cx = w * slot.normX.coerceIn(0.06f, 0.94f)
            val cy = h * slot.normY.coerceIn(0.14f, 0.88f)
            val boxSize = if (isActive) 56.dp else 40.dp

            Box(
                modifier = Modifier
                    .offset(x = cx - boxSize / 2, y = cy - boxSize / 2)
                    .size(boxSize)
                    .border(
                        width = if (isActive) 1.8.dp else 0.8.dp,
                        color = accent.copy(alpha = if (isActive) 0.52f else 0.16f),
                        shape = RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (slot.charges > 1 || type == PowerUpType.BOLT) {
                    Text(
                        text = "x${slot.charges}",
                        color = CombatColors.DeepSpace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .background(CombatColors.AmberLight, RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
                if (slot.expireTimer > 0f) {
                    Text(
                        text = "${ceil(slot.expireTimer).toInt()}s",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .background(
                                if (slot.expireTimer <= 4f) CombatColors.RoseAlert else CombatColors.CyanNeon,
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}
