package com.nuvio.tv.retrotv.ui.crt

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.retrotv.model.RetroAspectMode
import com.nuvio.tv.retrotv.model.RetroCrtPreset
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Outer 1990s CRT television cabinet / bezel with procedural power-on & power-off
 * cathode-ray tube collapse animation, glass curvature cues, and seasonal woodgrain flair.
 */
@Composable
fun CrtTvFrame(
    preset: RetroCrtPreset,
    aspectMode: RetroAspectMode,
    powerProgress: Float,
    isHoliday: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val p = powerProgress.coerceIn(0f, 1f)
    val isWood = preset == RetroCrtPreset.WOODGRAIN
    val isAuthentic = preset == RetroCrtPreset.AUTHENTIC_90S
    val isStyled = isWood || isAuthentic

    // Classic CRT horizontal beam expand -> vertical bloom
    val scaleX: Float
    val scaleY: Float
    val flashAlpha: Float
    if (p <= 0.005f) {
        scaleX = 0f
        scaleY = 0f
        flashAlpha = 0f
    } else if (p < 0.35f) {
        val t = p / 0.35f
        scaleX = 0.02f + 0.98f * t
        scaleY = 0.014f
        flashAlpha = 0.65f + 0.35f * t
    } else {
        val t = (p - 0.35f) / 0.65f
        scaleX = 1f
        scaleY = 0.014f + 0.986f * t
        flashAlpha = (1f - t) * (1f - t)
    }

    val glassCorner: Dp = when {
        isStyled && aspectMode == RetroAspectMode.CRT_4_3 -> 28.dp
        isStyled -> 16.dp
        else -> 0.dp
    }

    val cabinetPaddingV: Dp = when {
        isWood -> 26.dp
        isAuthentic -> 18.dp
        else -> 0.dp
    }
    val cabinetPaddingH: Dp = when {
        isWood && aspectMode == RetroAspectMode.CRT_4_3 -> 36.dp
        isWood -> 20.dp
        isAuthentic && aspectMode == RetroAspectMode.CRT_4_3 -> 24.dp
        isAuthentic -> 12.dp
        else -> 0.dp
    }

    Box(modifier = modifier.background(Color.Black)) {
        when {
            isWood -> WoodgrainCabinet(
                aspectMode = aspectMode,
                powerProgress = p,
                isHoliday = isHoliday
            )
            isAuthentic -> AuthenticBezel(powerProgress = p)
            else -> Unit
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = cabinetPaddingV, horizontal = cabinetPaddingH),
            contentAlignment = Alignment.Center
        ) {
            val viewportModifier: Modifier = when (aspectMode) {
                RetroAspectMode.CRT_4_3 -> Modifier
                    .fillMaxHeight()
                    .aspectRatio(4f / 3f)
                RetroAspectMode.FULL_16_9 -> Modifier.fillMaxSize()
            }

            // Dark recessed glass backing (stays black while tube collapses)
            Box(
                modifier = viewportModifier
                    .clip(RoundedCornerShape(glassCorner))
                    .background(Color(0xFF060708))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            this.scaleX = scaleX
                            this.scaleY = scaleY
                            this.transformOrigin = TransformOrigin(0.5f, 0.5f)
                        }
                ) {
                    content()
                    CrtGlassPhosphorOverlay(preset = preset, modifier = Modifier.fillMaxSize())
                    if (flashAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = flashAlpha.coerceIn(0f, 1f)))
                        )
                    }
                }
            }
        }

        // Embossed brand badge on bottom bezel
        if (isStyled) {
            Text(
                text = if (isWood) "NUVIO  COLOR  TV" else "TRINITRON  •  NUVIO 94",
                color = if (isWood) Color(0xFFD9C7A3).copy(alpha = 0.78f) else Color(0xFFA0A4AC).copy(alpha = 0.65f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 2.4.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (isWood) 6.dp else 3.dp)
            )
        }
    }
}

@Composable
private fun WoodgrainCabinet(
    aspectMode: RetroAspectMode,
    powerProgress: Float,
    isHoliday: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF4F2F19),
                    Color(0xFF6E4223),
                    Color(0xFF5D361C),
                    Color(0xFF3E2312)
                )
            ),
            size = size
        )
        // Subtle vertical walnut woodgrain streaks
        val grainCount = 32
        for (i in 0 until grainCount) {
            val x = (i + 0.5f) / grainCount * w
            val wobble = sin(i * 1.65f) * w * 0.005f
            drawLine(
                color = if (i % 2 == 0) Color(0x2E000000) else Color(0x1CFFD39A),
                start = Offset(x + wobble, 0f),
                end = Offset(x - wobble, h),
                strokeWidth = 2f
            )
        }
        // Speaker grille louvers on right wood panel in 4:3 mode
        if (aspectMode == RetroAspectMode.CRT_4_3) {
            val grilleLeft = w * 0.89f
            val grilleRight = w * 0.975f
            val grilleTop = h * 0.22f
            val grilleBottom = h * 0.78f
            val louvers = 16
            for (i in 0 until louvers) {
                val y = grilleTop + (grilleBottom - grilleTop) * (i + 0.5f) / louvers
                drawLine(
                    color = Color(0xB3160B05),
                    start = Offset(grilleLeft, y),
                    end = Offset(grilleRight, y),
                    strokeWidth = 3.5f
                )
            }
        }
        // Warm cozy holiday string-light glow across top cabinet rim in December!
        if (isHoliday) {
            val bulbColors = listOf(
                Color(0xFFFF3B30),
                Color(0xFFFFCC00),
                Color(0xFF34C759),
                Color(0xFF32ADE6),
                Color(0xFFFF9500)
            )
            val bulbs = 11
            for (i in 0 until bulbs) {
                val bx = w * (0.06f + 0.88f * (i.toFloat() / (bulbs - 1)))
                val by = h * 0.015f
                val c = bulbColors[i % bulbColors.size]
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(bx, by),
                        radius = min(w, h) * 0.055f
                    ),
                    radius = min(w, h) * 0.055f,
                    center = Offset(bx, by)
                )
                drawCircle(color = c.copy(alpha = 0.88f), radius = 4f, center = Offset(bx, by))
            }
        }
        // Glowing amber/red CRT power LED
        val ledRadius = min(w, h) * 0.007f
        val ledCenter = Offset(w * 0.945f, h * 0.962f)
        val ledAlpha = 0.35f + 0.65f * powerProgress.coerceIn(0f, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFF5232).copy(alpha = ledAlpha),
                    Color(0xFFFF1A00).copy(alpha = ledAlpha * 0.45f),
                    Color.Transparent
                ),
                center = ledCenter,
                radius = ledRadius * 3.5f
            ),
            radius = ledRadius * 3.5f,
            center = ledCenter
        )
        drawCircle(color = Color(0xFFFFB8A2).copy(alpha = ledAlpha), radius = ledRadius, center = ledCenter)
    }
}

@Composable
private fun AuthenticBezel(powerProgress: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF232428),
                    Color(0xFF17181B),
                    Color(0xFF101114),
                    Color(0xFF0A0B0D)
                )
            ),
            size = size
        )
        // Subtle bevel frame
        val inset = min(w, h) * 0.016f
        drawRoundRect(
            color = Color(0xFF33363D),
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2f, h - inset * 2f),
            cornerRadius = CornerRadius(12f, 12f),
            style = Stroke(width = 2f)
        )
        // Power LED (Trinitron emerald green)
        val ledRadius = min(w, h) * 0.0065f
        val ledCenter = Offset(w * 0.955f, h * 0.972f)
        val ledAlpha = 0.35f + 0.65f * powerProgress.coerceIn(0f, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF39FF14).copy(alpha = ledAlpha),
                    Color(0xFF00C853).copy(alpha = ledAlpha * 0.45f),
                    Color.Transparent
                ),
                center = ledCenter,
                radius = ledRadius * 3.5f
            ),
            radius = ledRadius * 3.5f,
            center = ledCenter
        )
        drawCircle(color = Color(0xFFB5FFAA).copy(alpha = ledAlpha), radius = ledRadius, center = ledCenter)
    }
}

/**
 * Crisp zero-allocation CRT phosphor scanlines, curved dark glass corner vignette,
 * and subtle top-left tube reflection sheen.
 */
@Composable
fun CrtGlassPhosphorOverlay(preset: RetroCrtPreset, modifier: Modifier = Modifier) {
    if (preset == RetroCrtPreset.OFF) return
    val scanAlpha = when (preset) {
        RetroCrtPreset.SUBTLE -> 0.13f
        RetroCrtPreset.AUTHENTIC_90S -> 0.21f
        RetroCrtPreset.WOODGRAIN -> 0.24f
        RetroCrtPreset.OFF -> 0f
    }
    val vignetteAlpha = when (preset) {
        RetroCrtPreset.SUBTLE -> 0.28f
        RetroCrtPreset.AUTHENTIC_90S, RetroCrtPreset.WOODGRAIN -> 0.48f
        RetroCrtPreset.OFF -> 0f
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Horizontal CRT phosphor scanlines
        val pitch = 4f
        var y = 0f
        while (y < h) {
            drawLine(
                color = Color.Black.copy(alpha = scanAlpha),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.6f
            )
            y += pitch
        }

        // Curved CRT glass edge vignette
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.68f to Color.Transparent,
                    0.90f to Color.Black.copy(alpha = vignetteAlpha * 0.55f),
                    1.0f to Color.Black.copy(alpha = vignetteAlpha)
                ),
                center = Offset(w / 2f, h / 2f),
                radius = max(w, h) * 0.68f
            ),
            size = size
        )

        // Subtle curved glass tube glare at top-left
        if (preset != RetroCrtPreset.SUBTLE) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x14FFFFFF), Color.Transparent),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.42f, h * 0.36f)
                ),
                size = size
            )
        }
    }
}

/**
 * Animated procedural analog TV snow (~30fps NTSC grain) with sporadic white tracking streaks
 * and optional rolling vertical-hold retrace bar for channel flips and UHF static channels.
 */
@Composable
fun CrtStaticSnowOverlay(
    intensity: Float,
    showVSyncRoll: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (intensity <= 0.01f) return
    val clamped = intensity.coerceIn(0f, 1f)

    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last == 0L || now - last >= 33_000_000L) {
                    last = now
                    frame = (frame + 1) and 0x7FFFFFFF
                }
            }
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Solid dark analog carrier base so full static cleanly hides channel transitions
        drawRect(
            color = Color(0xFF141518).copy(alpha = clamped * 0.96f),
            size = size
        )

        val seed = frame * 2654435761L
        val cols = 52
        val rows = 30
        val cellW = w / cols
        val cellH = h / rows
        val count = cols * rows
        for (i in 0 until count) {
            val r = fastNoiseHash(seed, i)
            val luma = (r ushr 8 and 0xFF) / 255f
            val alpha = (0.18f + luma * 0.72f) * clamped
            val cx = (i % cols) * cellW
            val cy = (i / cols) * cellH
            drawRect(
                color = Color(luma, luma, luma, alpha),
                topLeft = Offset(cx, cy),
                size = Size(cellW + 1f, cellH + 1f)
            )
        }

        // Sporadic bright horizontal analog interference streaks
        for (s in 0 until 5) {
            val r = fastNoiseHash(seed, 1000 + s)
            if ((r and 0x3) != 0) continue
            val sy = ((r ushr 4 and 0xFFFF) / 65535f) * h
            val thickness = 2f + ((r ushr 20 and 0x7) * 1.4f)
            drawRect(
                color = Color.White.copy(alpha = 0.55f * clamped),
                topLeft = Offset(0f, sy),
                size = Size(w, thickness)
            )
        }

        // Rolling dark v-sync retrace bar
        if (showVSyncRoll) {
            val rollProgress = ((frame * 0.075f) % 1.25f) - 0.15f
            val barY = rollProgress * h
            val barH = h * 0.11f
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.78f * clamped),
                        Color.White.copy(alpha = 0.30f * clamped),
                        Color.Transparent
                    ),
                    startY = barY,
                    endY = barY + barH
                ),
                topLeft = Offset(0f, barY),
                size = Size(w, barH)
            )
        }
    }
}

private fun fastNoiseHash(seed: Long, index: Int): Int {
    var x = (seed xor (index.toLong() * 0x9E3779B97F4A7C15UL.toLong())).toInt()
    x = x xor (x ushr 16)
    x *= 0x7FEB352D
    x = x xor (x ushr 15)
    x *= 0x846CA68B.toInt()
    return x xor (x ushr 16)
}
