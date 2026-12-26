package com.example.ui.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.model.PlayerNameplateUi
import kotlin.math.roundToInt

/**
 * Constant, non-flickering floating player markers above human racers (Blur style).
 */
@Composable
fun PlayerNameplatesOverlay(
    nameplates: List<PlayerNameplateUi>,
    modifier: Modifier = Modifier
) {
    if (nameplates.isEmpty()) return
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        nameplates.forEach { tag ->
            if (!tag.visible) return@forEach
            val accent = Color(tag.colorHex)
            val px = (tag.normX * wPx).roundToInt()
            val py = (tag.normY * hPx).roundToInt()
            Row(
                modifier = Modifier
                    .offset { IntOffset(px - 56, py - 24) }
                    .background(Color(0xC8050C1B), RoundedCornerShape(8.dp))
                    .border(1.dp, accent.copy(alpha = 0.9f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .size(6.dp)
                        .background(accent, CircleShape)
                ) {}
                Text(
                    text = if (tag.isHost) "★ ${tag.label}" else tag.label,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(
                    text = "${tag.distanceM}m",
                    color = accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}
