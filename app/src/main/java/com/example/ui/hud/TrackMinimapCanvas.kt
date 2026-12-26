package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combatroad.game.TrackMath
import com.example.combatroad.model.*
import com.example.ui.theme.CombatColors
import com.example.ui.theme.aaaCarbonGlassPanel
import com.example.ui.theme.chamferShape
import kotlin.math.floor
import kotlin.math.max

fun formatRaceTime(sec: Float): String {
    if (sec <= 0f || sec.isNaN()) return "--:--.-"
    val mins = floor(sec / 60f).toInt()
    val rem = sec - mins * 60f
    val whole = floor(rem).toInt()
    val tenths = floor((rem - whole) * 10f).toInt().coerceIn(0, 9)
    return "%02d:%02d.%d".format(mins, whole, tenths)
}

@Composable
fun TrackMinimapCanvas(
    track: BuiltTrack,
    racers: List<MinimapRacerDot>,
    accentHex: Int,
    size: Dp = 96.dp,
    modifier: Modifier = Modifier
) {
    val samples = track.samples
    val bounds = track.bounds
    val spanX = max(10f, bounds.maxX - bounds.minX)
    val spanZ = max(10f, bounds.maxZ - bounds.minZ)
    val startIdx = remember(track) {
        if (track.isPointToPoint) TrackMath.getP2PStartArchIdx(samples.size) else 0
    }

    Box(
        modifier = modifier
            .size(size)
            .aaaCarbonGlassPanel(
                accent = Color(accentHex),
                shape = chamferShape(12f, topLeftBottomRightOnly = true),
                baseAlpha = 0.84f,
                borderWidth = 1.2.dp,
                carbonAlpha = 0.03f,
                showCornerTicks = true
            )
            .padding(6.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (samples.size < 2) return@Canvas
            val w = this.size.width
            val h = this.size.height

            // Subtle radar crosshair grid
            val gridCol = Color.White.copy(alpha = 0.08f)
            drawLine(gridCol, Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), strokeWidth = 1f)
            drawLine(gridCol, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1f)

            val scale = minOf(w / spanX, h / spanZ) * 0.86f
            val offX = (w - spanX * scale) * 0.5f - bounds.minX * scale
            val offZ = (h - spanZ * scale) * 0.5f - bounds.minZ * scale

            fun toPt(wx: Float, wz: Float): Offset =
                Offset(wx * scale + offX, wz * scale + offZ)

            val path = Path()
            val step = if (samples.size > 160) 2 else 1
            var first = true
            for (i in 0 until samples.size step step) {
                val pt = toPt(samples[i].x, samples[i].z)
                if (first) {
                    path.moveTo(pt.x, pt.y)
                    first = false
                } else {
                    path.lineTo(pt.x, pt.y)
                }
            }
            if (!track.isPointToPoint) path.close()

            // Outer ambient track halo
            drawPath(
                path = path,
                color = Color(accentHex).copy(alpha = 0.25f),
                style = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = Color(0x88FFFFFF),
                style = Stroke(width = 4.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = Color(accentHex).copy(alpha = 0.94f),
                style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Start / Finish beacon
            val s0 = samples[startIdx.coerceIn(0, samples.lastIndex)]
            val stPt = toPt(s0.x, s0.z)
            drawCircle(color = CombatColors.AmberGold, radius = 5.4f, center = stPt)
            drawCircle(color = Color.White, radius = 2.8f, center = stPt)

            // AI / Police first, players last on top
            for (r in racers) {
                if (r.isPlayer) continue
                val pt = toPt(r.x, r.z)
                val dotColor = when {
                    r.isPolice -> Color(0xFFEF4444)
                    r.isRival -> Color(0xFFF59E0B)
                    else -> Color(0xFF94A3B8)
                }
                val rad = if (r.isRival || r.isPolice) 4.4f else 2.8f
                drawCircle(color = dotColor, radius = rad, center = pt)
            }
            for (r in racers) {
                if (!r.isPlayer) continue
                val pt = toPt(r.x, r.z)
                drawCircle(color = Color(r.colorHex).copy(alpha = 0.35f), radius = 9f, center = pt)
                drawCircle(color = Color.White, radius = 5.8f, center = pt)
                drawCircle(color = Color(r.colorHex), radius = 3.6f, center = pt)
            }
        }
    }
}

@Composable
fun CareerMedalBadge(
    medal: CareerMedal,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (medal == CareerMedal.NONE) return
    val (bg, fg, label) = when (medal) {
        CareerMedal.GOLD -> Triple(Color(0xFFFACC15), Color(0xFF060B18), "OURO")
        CareerMedal.SILVER -> Triple(Color(0xFFE2E8F0), Color(0xFF060B18), "PRATA")
        CareerMedal.BRONZE -> Triple(Color(0xFFD97706), Color.White, "BRONZE")
        CareerMedal.NONE -> Triple(Color.Transparent, Color.White, "")
    }
    Row(
        modifier = modifier
            .background(bg, RoundedCornerShape(6.dp))
            .padding(horizontal = if (compact) 5.dp else 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = if (medal == CareerMedal.GOLD) Icons.Filled.EmojiEvents else Icons.Filled.Star,
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(if (compact) 11.dp else 13.dp)
        )
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontSize = if (compact) 9.sp else 10.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
fun CountryFlagChip(code: CountryCode, modifier: Modifier = Modifier) {
    val bg = when (code) {
        CountryCode.BR -> Color(0xFF15803D)
        CountryCode.IT -> Color(0xFF16A34A)
        CountryCode.JP -> Color(0xFFDC2626)
        CountryCode.DE -> Color(0xFFCA8A04)
        CountryCode.GB -> Color(0xFF1D4ED8)
        CountryCode.FR -> Color(0xFF2563EB)
        CountryCode.ES -> Color(0xFFB91C1C)
        CountryCode.US -> Color(0xFF1E3A8A)
        CountryCode.AR -> Color(0xFF0284C7)
        CountryCode.SE -> Color(0xFF0369A1)
        CountryCode.FI -> Color(0xFF38BDF8)
        CountryCode.PT -> Color(0xFF047857)
    }
    Box(
        modifier = modifier
            .background(bg, RoundedCornerShape(4.dp))
            .border(0.5.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = code.code,
            color = Color.White,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.ExtraBold,
            style = MaterialTheme.typography.labelSmall
        )
    }
}
