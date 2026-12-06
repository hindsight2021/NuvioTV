package com.nuvio.tv.retrotv.ui.crt

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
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
 * Outer 1990s CRT television cabinet with procedural power-on & power-off cathode-ray
 * tube collapse animation, glass curvature cues, and integrated right-hand physical TV
 * control deck (Back-to-Guide button + rotating Channel & Volume rotary dials).
 */
@Composable
fun CrtTvFrame(
    preset: RetroCrtPreset,
    aspectMode: RetroAspectMode,
    powerProgress: Float,
    isHoliday: Boolean,
    channelFormatted: String,
    channelNumber: Int,
    volumeFraction: Float,
    isMuted: Boolean,
    guideFocusRequester: FocusRequester,
    onOpenGuide: () -> Unit,
    onChannelUp: () -> Unit,
    onChannelDown: () -> Unit,
    onVolumeUp: () -> Unit,
    onVolumeDown: () -> Unit,
    onExitPanelLeft: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val p = powerProgress.coerceIn(0f, 1f)
    val isWood = preset == RetroCrtPreset.WOODGRAIN
    val isAuthentic = preset == RetroCrtPreset.AUTHENTIC_90S
    val isStyled = isWood || isAuthentic
    val showSideControlBay = isStyled && aspectMode == RetroAspectMode.CRT_4_3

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
        isWood -> 24.dp
        isAuthentic -> 18.dp
        else -> 0.dp
    }
    val cabinetPaddingH: Dp = when {
        isWood && aspectMode == RetroAspectMode.CRT_4_3 -> 24.dp
        isWood -> 16.dp
        isAuthentic && aspectMode == RetroAspectMode.CRT_4_3 -> 20.dp
        isAuthentic -> 12.dp
        else -> 0.dp
    }

    Box(modifier = modifier.background(Color.Black)) {
        when {
            isWood -> WoodgrainCabinet(isHoliday = isHoliday)
            isAuthentic -> AuthenticBezel()
            else -> Unit
        }

        if (showSideControlBay) {
            // Authentic 1990s CRT TV set layout: curved 4:3 glass on left/center + physical rotary dial deck on right
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = cabinetPaddingV, horizontal = cabinetPaddingH),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    CrtGlassTube(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(4f / 3f),
                        glassCorner = glassCorner,
                        scaleX = scaleX,
                        scaleY = scaleY,
                        flashAlpha = flashAlpha,
                        preset = preset,
                        content = content
                    )

                    // Brushed-metal 1990s NUVIO TRINITRON / WOODGRAIN nameplate on the lower bezel
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 2.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                Brush.horizontalGradient(
                                    if (isWood) {
                                        listOf(Color(0xFF422A16), Color(0xFF8C6239), Color(0xFF422A16))
                                    } else {
                                        listOf(Color(0xFF1A1D22), Color(0xFF3E444E), Color(0xFF1A1D22))
                                    }
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isWood) "NUVIO  WOODGRAIN  STEREO" else "NUVIO  TRINITRON  COLOR",
                            color = if (isWood) Color(0xFFFFE0A3) else Color(0xFFDDE3EC),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 9.sp,
                            letterSpacing = 2.4.sp
                        )
                    }
                }

                RetroTvControlPanel(
                    channelFormatted = channelFormatted,
                    channelNumber = channelNumber,
                    volumeFraction = volumeFraction,
                    isMuted = isMuted,
                    isWoodgrain = isWood,
                    powerProgress = p,
                    guideFocusRequester = guideFocusRequester,
                    onOpenGuide = onOpenGuide,
                    onChannelUp = onChannelUp,
                    onChannelDown = onChannelDown,
                    onVolumeUp = onVolumeUp,
                    onVolumeDown = onVolumeDown,
                    onExitPanelLeft = onExitPanelLeft
                )
            }
        } else {
            // 16:9 Fullscreen / Subtle / Clean modes: full viewport + sleek top-right Back to Guide button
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
                CrtGlassTube(
                    modifier = viewportModifier,
                    glassCorner = glassCorner,
                    scaleX = scaleX,
                    scaleY = scaleY,
                    flashAlpha = flashAlpha,
                    preset = preset,
                    content = content
                )
            }

            // Sleek top-right Back to Guide pill button in 16:9 / non-cabinet modes
            RetroGuidePushButton(
                label = "BACK TO GUIDE",
                focusRequester = guideFocusRequester,
                onClick = onOpenGuide,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 22.dp)
                    .widthIn(min = 128.dp)
            )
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
                    .padding(bottom = if (isWood) 5.dp else 3.dp)
            )
        }
    }
}

@Composable
private fun CrtGlassTube(
    modifier: Modifier,
    glassCorner: Dp,
    scaleX: Float,
    scaleY: Float,
    flashAlpha: Float,
    preset: RetroCrtPreset,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(glassCorner))
            .background(Color(0xFF040506))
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
        // Molded inner CRT plastic housing bevel & curved glass highlight
        if (preset == RetroCrtPreset.AUTHENTIC_90S || preset == RetroCrtPreset.WOODGRAIN) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = glassCorner.toPx()
                drawRoundRect(
                    color = Color(0xCC000000),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 8f)
                )
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0x38FFFFFF),
                            Color.Transparent,
                            Color.Transparent,
                            Color(0x28FFFFFF)
                        )
                    ),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 2.2f)
                )
            }
        }
    }
}

@Composable
private fun WoodgrainCabinet(isHoliday: Boolean) {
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
    }
}

@Composable
private fun AuthenticBezel() {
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
        val inset = min(w, h) * 0.016f
        drawRoundRect(
            color = Color(0xFF33363D),
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2f, h - inset * 2f),
            cornerRadius = CornerRadius(12f, 12f),
            style = Stroke(width = 2f)
        )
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

/**
 * Lightweight, non-obscuring 1990s "bootleg black-box descrambler" overlay for Skinemax (CH 37).
 * Keeps ~85% of the live video clearly visible while adding subtle drifting magenta/cyan chroma
 * bleed, a faint rolling hum bar, an occasional 0.4s horizontal sync tear every ~9s, and a tiny
 * retro status badge in the bottom-left corner.
 */
@Composable
fun PartialDescramblerOverlay(modifier: Modifier = Modifier) {
    var frame by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val frameIntervalNanos = 50_000_000L // ~20fps
        var lastFrameTime = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastFrameTime == 0L || now - lastFrameTime >= frameIntervalNanos) {
                    lastFrameTime = now
                    frame = (frame + 1) and 0x7FFFFFFF
                }
            }
        }
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawPartialDescrambler(frame)
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, bottom = 14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0x70000000))
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = "BLACK BOX LOCK 86%",
                color = Color(0xBB39FF14),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 0.8.sp
            )
        }
    }
}

private fun DrawScope.drawPartialDescrambler(frame: Int) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    // Slow rolling faint dark hum bar (~14% alpha)
    val humBarHeight = h * 0.16f
    val humPhase = (frame % 360) / 360f
    val humY = humPhase * (h + humBarHeight) - humBarHeight
    drawRect(
        color = Color(0x22000000),
        topLeft = Offset(0f, humY),
        size = Size(w, humBarHeight)
    )

    // Subtle drifting magenta/cyan chroma-bleed ribbons
    val ribbonCount = 5
    for (i in 0 until ribbonCount) {
        val seed = i * 37.13f
        val baseY = ((i + 0.5f) / ribbonCount) * h
        val drift = sin((frame * 0.015f) + seed) * (h * 0.03f)
        val y = (baseY + drift).coerceIn(0f, h)
        val thickness = h * (0.011f + 0.005f * ((i % 3) / 2f))
        val color = if (i % 2 == 0) Color(0x22FF2A9D) else Color(0x1B00E5FF)
        drawRect(
            color = color,
            topLeft = Offset(0f, y),
            size = Size(w, thickness)
        )
    }

    // Occasional 0.4s horizontal sync glitch burst (~every 9s)
    if ((frame % 180) in 0..8) {
        val streakCount = 3 + (frame % 2)
        for (s in 0 until streakCount) {
            val seed = (frame * 7 + s * 53) % 1000
            val y = ((seed / 1000f) * h).coerceIn(0f, h - 1f)
            val thickness = (h * 0.0045f).coerceAtLeast(1.5f)
            val streakColor = if (s % 2 == 0) Color(0x36FFFFFF) else Color(0x24FF2A9D)
            drawRect(
                color = streakColor,
                topLeft = Offset(0f, y),
                size = Size(w, thickness)
            )
        }
    }
}
