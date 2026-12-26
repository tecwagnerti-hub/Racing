package com.example.ui.menus

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.combatroad.game.Catalog
import com.example.combatroad.gl.CarSnapshotCache
import com.example.combatroad.model.CarSpec

/**
 * Displays a real, offscreen OpenGL ES 3D studio photograph of the actual in-game car model
 * rendered directly via [com.example.combatroad.gl.CarBuilder] with the player's chosen paint
 * palette, clearcoat, wheels, glass, headlights, and body kit.
 *
 * Automatically requests rendering from [CarSnapshotCache] on demand (takes ~1 frame on the GL
 * thread) and swaps in the sharp transparent-background studio Bitmap immediately.
 */
@Composable
fun CarMiniatureCanvas(
    carSpec: CarSpec,
    paletteId: String? = null,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") tiltDegrees: Float = 0f,
    angleDeg: Float = 36f
) {
    val painted = remember(carSpec.id, carSpec.primaryHex, carSpec.secondaryHex, carSpec.accentHex, paletteId) {
        Catalog.applyCarColorPalette(carSpec, paletteId)
    }
    val snapVersion by CarSnapshotCache.version.collectAsStateWithLifecycle()

    LaunchedEffect(painted.id, painted.primaryHex, painted.secondaryHex, painted.accentHex, angleDeg) {
        CarSnapshotCache.request(painted, angleDeg)
    }

    val bitmap = remember(painted.id, painted.primaryHex, painted.secondaryHex, painted.accentHex, angleDeg, snapVersion) {
        CarSnapshotCache.getOrRequest(painted, angleDeg)
    }
    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = painted.name,
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Subtle paint-tinted showroom glow while the 1-frame real 3D snapshot is captured
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            listOf(
                                Color(painted.primaryHex).copy(alpha = 0.24f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = Color(painted.primaryHex).copy(alpha = 0.85f),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
