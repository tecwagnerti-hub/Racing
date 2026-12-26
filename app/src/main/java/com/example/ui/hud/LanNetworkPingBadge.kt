package com.example.ui.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CombatColors

@Composable
fun LanNetworkPingBadge(
    visible: Boolean,
    pingMs: Int,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
            scaleIn(initialScale = 0.85f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
            scaleOut(targetScale = 0.85f, animationSpec = spring(stiffness = Spring.StiffnessMedium)),
        modifier = modifier
    ) {
        val activeBars: Int
        val signalColor: Color
        val signalLabel: String

        when {
            pingMs < 0 -> {
                activeBars = 0
                signalColor = Color(0xFF94A3B8)
                signalLabel = "Medindo sinal de rede"
            }
            pingMs <= 59 -> {
                activeBars = 4
                signalColor = Color(0xFF22C55E) // Verde - sinal alto
                signalLabel = "Sinal alto, ping $pingMs milissegundos"
            }
            pingMs <= 95 -> {
                activeBars = 3
                signalColor = Color(0xFFFACC15) // Amarelo - sinal médio
                signalLabel = "Sinal médio, ping $pingMs milissegundos"
            }
            pingMs <= 130 -> {
                activeBars = 2
                signalColor = Color(0xFFFACC15) // Amarelo - sinal médio
                signalLabel = "Sinal médio, ping $pingMs milissegundos"
            }
            else -> {
                activeBars = 1
                signalColor = Color(0xFFEF4444) // Vermelho - sinal baixo
                signalLabel = "Sinal baixo, ping $pingMs milissegundos"
            }
        }

        Row(
            modifier = Modifier
                .background(CombatColors.DeepSpace.copy(alpha = 0.86f), RoundedCornerShape(10.dp))
                .border(1.dp, signalColor.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                .padding(horizontal = 9.dp, vertical = 5.dp)
                .semantics { contentDescription = signalLabel }
                .testTag("lan_ping_indicator"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SignalBarsCanvas(
                activeBars = activeBars,
                activeColor = signalColor,
                modifier = Modifier
                    .width(20.dp)
                    .height(14.dp)
            )
            Text(
                text = if (pingMs >= 0) "$pingMs ms" else "-- ms",
                color = signalColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.3.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SignalBarsCanvas(
    activeBars: Int,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val barCount = 4
        val gap = size.width * 0.11f
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val inactiveColor = Color.White.copy(alpha = 0.20f)
        val radius = CornerRadius(barWidth * 0.45f, barWidth * 0.45f)

        for (i in 0 until barCount) {
            val heightFrac = 0.30f + (i / (barCount - 1).toFloat()) * 0.70f
            val barHeight = size.height * heightFrac
            val x = i * (barWidth + gap)
            val y = size.height - barHeight
            val isLit = i < activeBars

            if (isLit) {
                drawRoundRect(
                    color = activeColor.copy(alpha = 0.28f),
                    topLeft = Offset(x - 1f, y - 1f),
                    size = Size(barWidth + 2f, barHeight + 2f),
                    cornerRadius = radius
                )
            }
            drawRoundRect(
                color = if (isLit) activeColor else inactiveColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = radius
            )
        }
    }
}
