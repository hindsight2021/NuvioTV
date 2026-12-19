package com.nuvio.tv.ambient.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size as CoilSize
import com.nuvio.tv.ambient.ArtArtwork
import com.nuvio.tv.ambient.ArtFrameBezelStyle
import com.nuvio.tv.ambient.ArtFrameMatStyle
import com.nuvio.tv.ambient.settings.AmbientSettings
import kotlin.math.max

/**
 * Renders 4K HDR artwork inside a realistic Samsung The Frame / TCL Art TV gallery frame.
 *
 * Layering (back to front):
 *  1. Outer bezel (mitered 45° trapezoids, wood grain / metallic sheen, bevel highlight, rabbet shadow)
 *  2. Museum mat board (archival paper color, subtle gallery gradient)
 *  3. 4K Artwork (Coil3 AsyncImage at Size.ORIGINAL, smooth crossfade, fallback URL)
 *  4. Inner mat 45° white bevel cut + directional gallery drop shadow cast onto artwork
 *  5. Matte anti-glare canvas texture + museum spotlight vignette (when matte finish enabled)
 *  6. Fireplace hearth warm amber flicker glow (when applicable)
 *  7. Museum placard (bottom-left, burn-in offset aware)
 */
@Composable
fun ArtFrameScreen(
    artwork: ArtArtwork?,
    nextArtwork: ArtArtwork?,
    settings: AmbientSettings,
    showPlacard: Boolean,
    burnInOffsetX: Float,
    burnInOffsetY: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    // Preload next 4K artwork silently so transitions are instant and flicker-free.
    LaunchedEffect(nextArtwork?.id) {
        val nextUrl = nextArtwork?.imageUrl ?: return@LaunchedEffect
        val req = ImageRequest.Builder(context)
            .data(nextUrl)
            .size(CoilSize.ORIGINAL)
            .build()
        SingletonImageLoader.get(context).enqueue(req)
    }

    val bezelThicknessDp = if (settings.artFrameBezelStyle == ArtFrameBezelStyle.FRAMELESS) 0.dp else 24.dp
    val matThicknessDp = if (settings.artFrameMatStyle == ArtFrameMatStyle.NONE) 0.dp else 44.dp

    val bezelPx = with(density) { bezelThicknessDp.toPx() }
    val matPx = with(density) { matThicknessDp.toPx() }
    val windowInsetDp = bezelThicknessDp + matThicknessDp
    val windowInsetPx = bezelPx + matPx

    // Subtle hearth flicker animation for Holiday fireplace artworks.
    val hearthTransition = rememberInfiniteTransition(label = "hearth")
    val hearthPulse by hearthTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hearthPulse"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E0D0C))
    ) {
        // ---- 1. Mat board background + 2. Outer bezel ----
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawMatBoardBackground(
                bezelPx = bezelPx,
                matPx = matPx,
                style = settings.artFrameMatStyle
            )
            drawBezel(
                bezelPx = bezelPx,
                style = settings.artFrameBezelStyle
            )
        }

        // ---- 3. 4K Artwork inside the mat window ----
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(windowInsetDp),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(
                targetState = artwork,
                animationSpec = tween(durationMillis = 2200),
                label = "artwork_crossfade"
            ) { current ->
                if (current != null) {
                    ArtworkCanvasImage(artwork = current)
                }
            }
        }

        // ---- 4. Inner 45° beveled mat cut & recessed shadow cast onto artwork ----
        if (matPx > 0f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawMatInnerBevelAndShadow(
                    windowInset = windowInsetPx,
                    style = settings.artFrameMatStyle
                )
            }
        }

        // ---- 5. Matte anti-glare canvas finish + gallery spotlight vignette ----
        if (settings.artFrameMatteFinish) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawMatteFinishOverlay(windowInset = windowInsetPx)
            }
        }

        // ---- 6. Holiday fireplace hearth warm amber glow ----
        if (artwork?.isFireplaceHearth == true) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawHearthGlow(
                    windowInset = windowInsetPx,
                    pulse = hearthPulse
                )
            }
        }

        // ---- 7. Museum placard (bottom-left) ----
        val placardVisible = showPlacard && settings.artFrameShowPlacard && artwork != null
        AnimatedVisibility(
            visible = placardVisible,
            enter = fadeIn(tween(700)),
            exit = fadeOut(tween(900)),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = windowInsetDp + 24.dp,
                    bottom = windowInsetDp + 24.dp
                )
                .offset(x = burnInOffsetX.dp, y = burnInOffsetY.dp)
        ) {
            artwork?.let { MuseumPlacard(it) }
        }
    }
}

@Composable
private fun ArtworkCanvasImage(artwork: ArtArtwork) {
    val context = LocalContext.current
    var useFallback by remember(artwork.id) { mutableStateOf(false) }

    val activeUrl = if (useFallback && !artwork.fallbackImageUrl.isNullOrBlank()) {
        artwork.fallbackImageUrl
    } else {
        artwork.imageUrl
    }

    val request = remember(activeUrl) {
        ImageRequest.Builder(context)
            .data(activeUrl)
            .size(CoilSize.ORIGINAL)
            .crossfade(800)
            .build()
    }

    AsyncImage(
        model = request,
        contentDescription = artwork.title,
        contentScale = ContentScale.Crop,
        onError = {
            if (!useFallback && !artwork.fallbackImageUrl.isNullOrBlank()) {
                useFallback = true
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

// ============================================================================================
// 1. BEZEL RENDERING
// ============================================================================================

private fun DrawScope.drawBezel(
    bezelPx: Float,
    style: ArtFrameBezelStyle
) {
    if (style == ArtFrameBezelStyle.FRAMELESS || bezelPx <= 0f) return

    val w = size.width
    val h = size.height
    val t = bezelPx
    val palette = bezelPalette(style)

    val oTL = Offset(0f, 0f)
    val oTR = Offset(w, 0f)
    val oBR = Offset(w, h)
    val oBL = Offset(0f, h)

    val iTL = Offset(t, t)
    val iTR = Offset(w - t, t)
    val iBR = Offset(w - t, h - t)
    val iBL = Offset(t, h - t)

    // Top trapezoid
    drawPath(
        path = Path().apply {
            moveTo(oTL.x, oTL.y); lineTo(oTR.x, oTR.y); lineTo(iTR.x, iTR.y); lineTo(iTL.x, iTL.y); close()
        },
        brush = Brush.verticalGradient(colors = listOf(palette.light, palette.base), startY = 0f, endY = t)
    )
    // Bottom trapezoid
    drawPath(
        path = Path().apply {
            moveTo(oBL.x, oBL.y); lineTo(oBR.x, oBR.y); lineTo(iBR.x, iBR.y); lineTo(iBL.x, iBL.y); close()
        },
        brush = Brush.verticalGradient(colors = listOf(palette.base, palette.dark), startY = h - t, endY = h)
    )
    // Left trapezoid
    drawPath(
        path = Path().apply {
            moveTo(oTL.x, oTL.y); lineTo(oBL.x, oBL.y); lineTo(iBL.x, iBL.y); lineTo(iTL.x, iTL.y); close()
        },
        brush = Brush.horizontalGradient(colors = listOf(palette.light, palette.base), startX = 0f, endX = t)
    )
    // Right trapezoid
    drawPath(
        path = Path().apply {
            moveTo(oTR.x, oTR.y); lineTo(oBR.x, oBR.y); lineTo(iBR.x, iBR.y); lineTo(iTR.x, iTR.y); close()
        },
        brush = Brush.horizontalGradient(colors = listOf(palette.base, palette.dark), startX = w - t, endX = w)
    )

    // Subtle wood grain / metallic sheen
    drawBezelTexture(w = w, h = h, t = t, style = style, palette = palette)

    // 45° miter seam lines
    drawLine(palette.seam, oTL, iTL, strokeWidth = 1.5f, cap = StrokeCap.Butt)
    drawLine(palette.seam, oTR, iTR, strokeWidth = 1.5f, cap = StrokeCap.Butt)
    drawLine(palette.seam, oBR, iBR, strokeWidth = 1.5f, cap = StrokeCap.Butt)
    drawLine(palette.seam, oBL, iBL, strokeWidth = 1.5f, cap = StrokeCap.Butt)

    // Outer edge bevel highlight
    drawRect(
        color = palette.highlight.copy(alpha = 0.65f),
        topLeft = Offset(1f, 1f),
        size = Size(w - 2f, h - 2f),
        style = Stroke(width = 2f)
    )

    // Deep inner rabbet shadow cast onto the mat board
    val rabbetDepth = t * 0.42f
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Black.copy(alpha = 0.52f), Color.Transparent),
            startY = t,
            endY = t + rabbetDepth
        ),
        topLeft = Offset(t, t),
        size = Size(w - 2 * t, rabbetDepth)
    )
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent),
            startX = t,
            endX = t + rabbetDepth
        ),
        topLeft = Offset(t, t),
        size = Size(rabbetDepth, h - 2 * t)
    )
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.25f)),
            startY = h - t - rabbetDepth * 0.7f,
            endY = h - t
        ),
        topLeft = Offset(t, h - t - rabbetDepth * 0.7f),
        size = Size(w - 2 * t, rabbetDepth * 0.7f)
    )
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f)),
            startX = w - t - rabbetDepth * 0.7f,
            endX = w - t
        ),
        topLeft = Offset(w - t - rabbetDepth * 0.7f, t),
        size = Size(rabbetDepth * 0.7f, h - 2 * t)
    )
}

private fun DrawScope.drawBezelTexture(
    w: Float,
    h: Float,
    t: Float,
    style: ArtFrameBezelStyle,
    palette: BezelPalette
) {
    val isMetallic = style == ArtFrameBezelStyle.BRUSHED_GOLD ||
        style == ArtFrameBezelStyle.MATTE_BLACK
    val lineColor = if (isMetallic) {
        palette.highlight.copy(alpha = 0.10f)
    } else {
        palette.dark.copy(alpha = 0.16f)
    }
    val lineCount = 8
    val strokeWidth = if (isMetallic) 1f else 1.5f

    for (i in 1 until lineCount) {
        val frac = i.toFloat() / lineCount
        val inset = t * frac
        drawLine(lineColor, Offset(inset, inset), Offset(w - inset, inset), strokeWidth)
        drawLine(lineColor, Offset(inset, h - inset), Offset(w - inset, h - inset), strokeWidth)
        drawLine(lineColor, Offset(inset, inset), Offset(inset, h - inset), strokeWidth)
        drawLine(lineColor, Offset(w - inset, inset), Offset(w - inset, h - inset), strokeWidth)
    }
}

private data class BezelPalette(
    val light: Color,
    val base: Color,
    val dark: Color,
    val highlight: Color,
    val seam: Color
)

private fun bezelPalette(style: ArtFrameBezelStyle): BezelPalette = when (style) {
    ArtFrameBezelStyle.WARM_OAK -> BezelPalette(
        light = Color(0xFFCDA872),
        base = Color(0xFFA67C4E),
        dark = Color(0xFF75522F),
        highlight = Color(0xFFEAD4AA),
        seam = Color(0xFF5A3D21)
    )
    ArtFrameBezelStyle.GALLERY_WALNUT -> BezelPalette(
        light = Color(0xFF6B4A32),
        base = Color(0xFF4B3220),
        dark = Color(0xFF2D1C10),
        highlight = Color(0xFF8A6547),
        seam = Color(0xFF1F1208)
    )
    ArtFrameBezelStyle.MATTE_BLACK -> BezelPalette(
        light = Color(0xFF2C2C2E),
        base = Color(0xFF1B1B1D),
        dark = Color(0xFF0C0C0E),
        highlight = Color(0xFF444448),
        seam = Color(0xFF050505)
    )
    ArtFrameBezelStyle.BRUSHED_GOLD -> BezelPalette(
        light = Color(0xFFE6C878),
        base = Color(0xFFC59E4B),
        dark = Color(0xFF8E6E2B),
        highlight = Color(0xFFF6E3A6),
        seam = Color(0xFF6F541E)
    )
    ArtFrameBezelStyle.FRAMELESS -> BezelPalette(
        light = Color.Transparent,
        base = Color.Transparent,
        dark = Color.Transparent,
        highlight = Color.Transparent,
        seam = Color.Transparent
    )
}

// ============================================================================================
// 2. MUSEUM MAT BOARD & BEVEL
// ============================================================================================

private fun DrawScope.drawMatBoardBackground(
    bezelPx: Float,
    matPx: Float,
    style: ArtFrameMatStyle
) {
    if (style == ArtFrameMatStyle.NONE || matPx <= 0f) return

    val (topLeftColor, bottomRightColor) = when (style) {
        ArtFrameMatStyle.CLASSIC_CREAM -> Color(0xFFF4EFE4) to Color(0xFFE6DEC9)
        ArtFrameMatStyle.GALLERY_WHITE -> Color(0xFFF7F7F5) to Color(0xFFE9E9E5)
        ArtFrameMatStyle.CHARCOAL -> Color(0xFF29292B) to Color(0xFF1C1C1E)
        ArtFrameMatStyle.NONE -> return
    }

    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(topLeftColor, bottomRightColor),
            start = Offset(bezelPx, bezelPx),
            end = Offset(size.width - bezelPx, size.height - bezelPx)
        ),
        topLeft = Offset(bezelPx, bezelPx),
        size = Size(size.width - 2 * bezelPx, size.height - 2 * bezelPx)
    )
}

private fun DrawScope.drawMatInnerBevelAndShadow(
    windowInset: Float,
    style: ArtFrameMatStyle
) {
    val w = size.width - 2 * windowInset
    val h = size.height - 2 * windowInset
    if (w <= 0f || h <= 0f) return

    // 45° beveled white archival core cut around the inner opening
    val bevelColorTop = if (style == ArtFrameMatStyle.CHARCOAL) {
        Color(0xFF4A4A4D)
    } else {
        Color(0xFFD5CFC2)
    }
    val bevelColorBottom = if (style == ArtFrameMatStyle.CHARCOAL) {
        Color(0xFF707074)
    } else {
        Color(0xFFFFFDF9)
    }

    val bevelWidth = 3f
    // Top & Left bevel (slightly shaded)
    drawLine(
        color = bevelColorTop,
        start = Offset(windowInset - bevelWidth / 2f, windowInset - bevelWidth / 2f),
        end = Offset(windowInset + w + bevelWidth / 2f, windowInset - bevelWidth / 2f),
        strokeWidth = bevelWidth
    )
    drawLine(
        color = bevelColorTop,
        start = Offset(windowInset - bevelWidth / 2f, windowInset - bevelWidth / 2f),
        end = Offset(windowInset - bevelWidth / 2f, windowInset + h + bevelWidth / 2f),
        strokeWidth = bevelWidth
    )
    // Bottom & Right bevel (catches overhead gallery light)
    drawLine(
        color = bevelColorBottom,
        start = Offset(windowInset - bevelWidth / 2f, windowInset + h + bevelWidth / 2f),
        end = Offset(windowInset + w + bevelWidth / 2f, windowInset + h + bevelWidth / 2f),
        strokeWidth = bevelWidth
    )
    drawLine(
        color = bevelColorBottom,
        start = Offset(windowInset + w + bevelWidth / 2f, windowInset - bevelWidth / 2f),
        end = Offset(windowInset + w + bevelWidth / 2f, windowInset + h + bevelWidth / 2f),
        strokeWidth = bevelWidth
    )

    // Soft directional gallery drop shadow cast onto the artwork from top-left
    val shadowDepth = 14f
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent),
            startY = windowInset,
            endY = windowInset + shadowDepth
        ),
        topLeft = Offset(windowInset, windowInset),
        size = Size(w, shadowDepth)
    )
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent),
            startX = windowInset,
            endX = windowInset + shadowDepth
        ),
        topLeft = Offset(windowInset, windowInset),
        size = Size(shadowDepth, h)
    )
}

// ============================================================================================
// 3. MATTE ANTI-GLARE CANVAS FINISH & HEARTH GLOW
// ============================================================================================

private fun DrawScope.drawMatteFinishOverlay(windowInset: Float) {
    val w = size.width - 2 * windowInset
    val h = size.height - 2 * windowInset
    if (w <= 0f || h <= 0f) return

    // Soft museum gallery overhead spotlight + warm edge falloff so TV looks like matte paper/canvas
    val center = Offset(size.width * 0.5f, size.height * 0.38f)
    val radius = max(size.width, size.height) * 0.78f
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color(0x0DFFF8EB),
                0.55f to Color.Transparent,
                1.0f to Color(0x38090807)
            ),
            center = center,
            radius = radius
        ),
        topLeft = Offset(windowInset, windowInset),
        size = Size(w, h)
    )

    // Subtle matte contrast lift (reduces harsh backlit LCD glare on 65" TVs)
    drawRect(
        color = Color(0x08F5EFE2),
        topLeft = Offset(windowInset, windowInset),
        size = Size(w, h)
    )
}

private fun DrawScope.drawHearthGlow(
    windowInset: Float,
    pulse: Float
) {
    val w = size.width - 2 * windowInset
    val h = size.height - 2 * windowInset
    if (w <= 0f || h <= 0f) return

    val glowAlpha = 0.08f + (pulse * 0.09f)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFF8C24).copy(alpha = glowAlpha),
                Color(0xFFFF5A1F).copy(alpha = glowAlpha * 0.4f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.5f, size.height * 0.78f),
            radius = max(w, h) * 0.65f
        ),
        topLeft = Offset(windowInset, windowInset),
        size = Size(w, h)
    )
}

// ============================================================================================
// 4. MUSEUM PLACARD
// ============================================================================================

@Composable
private fun MuseumPlacard(artwork: ArtArtwork) {
    Column(
        modifier = Modifier
            .widthIn(max = 460.dp)
            .background(
                color = Color(0xCC121110),
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = artwork.title,
            color = Color(0xFFF7F4EC),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2
        )
        val artistLine = buildString {
            append(artwork.artist)
            if (artwork.year.isNotBlank()) {
                append("  •  ")
                append(artwork.year)
            }
        }
        Text(
            text = artistLine,
            color = Color(0xFFD4CEC2),
            fontSize = 14.sp,
            fontStyle = FontStyle.Italic
        )
        if (artwork.museum.isNotBlank()) {
            Text(
                text = artwork.museum,
                color = Color(0x99F7F4EC),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
