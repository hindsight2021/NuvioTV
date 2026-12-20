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
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import kotlin.math.sin

/**
 * Museum-grade 4K HDR Art Frame screen modeled after Samsung The Frame & TCL NXTFRAME.
 *
 * Rendering pipeline (back to front):
 *  1. Archival cotton-rag museum mat board with directional overhead gallery light & micro-grain
 *  2. 4K UHD Artwork (Coil3 AsyncImage capped safely at 3840x2160 to prevent GPU texture overflow)
 *  3. Sculpted 45° beveled archival white-core mat opening + soft multi-layered ambient occlusion shadow onto canvas
 *  4. True 3D multi-stepped architectural molding outer frame (7-stop lighting profile, clipped organic wood grain
 *     / brushed metallic micro-texture, inner gold/ebony fillet liner, mitered 45° corner seams, deep rabbet shadow)
 *  5. Matte anti-glare canvas weave & gallery spotlight luminance leveling
 *  6. Subtle warm amber hearth flicker for Holiday fireplace works
 *  7. Whisper-quiet, refined museum placard (compact 11-12sp typography, auto-fades)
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

    // Preload next 4K artwork safely capped at 3840x2160 so transitions are instant.
    LaunchedEffect(nextArtwork?.id) {
        val nextUrl = nextArtwork?.imageUrl ?: return@LaunchedEffect
        val req = ImageRequest.Builder(context)
            .data(nextUrl)
            .size(CoilSize(3840, 2160))
            .build()
        SingletonImageLoader.get(context).enqueue(req)
    }

    val bezelThicknessDp = if (settings.artFrameBezelStyle == ArtFrameBezelStyle.FRAMELESS) 0.dp else 30.dp
    val matHorizontalDp = if (settings.artFrameMatStyle == ArtFrameMatStyle.NONE) 0.dp else 54.dp
    val matVerticalDp = if (settings.artFrameMatStyle == ArtFrameMatStyle.NONE) 0.dp else 40.dp

    val bezelPx = with(density) { bezelThicknessDp.toPx() }
    val matHorizPx = with(density) { matHorizontalDp.toPx() }
    val matVertPx = with(density) { matVerticalDp.toPx() }

    val leftInsetDp = bezelThicknessDp + matHorizontalDp
    val topInsetDp = bezelThicknessDp + matVerticalDp
    val leftInsetPx = bezelPx + matHorizPx
    val topInsetPx = bezelPx + matVertPx

    val hearthTransition = rememberInfiniteTransition(label = "hearth")
    val hearthPulse by hearthTransition.animateFloat(
        initialValue = 0.50f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hearthPulse"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0C0B0A))
    ) {
        // ---- 1. Archival Cotton-Rag Museum Mat Board Background ----
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawArchivalMatBoard(
                bezelPx = bezelPx,
                matHorizPx = matHorizPx,
                matVertPx = matVertPx,
                style = settings.artFrameMatStyle
            )
        }

        // ---- 2. 4K UHD Artwork Canvas inside the Mat Window ----
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = leftInsetDp, vertical = topInsetDp),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(
                targetState = artwork,
                animationSpec = tween(durationMillis = 2000),
                label = "artwork_crossfade"
            ) { current ->
                if (current != null) {
                    ArtworkCanvasImage(artwork = current)
                }
            }
        }

        // ---- 3. Recessed Mat 45° Bevel Cut, Soft AO Shadow onto Canvas, & 3D Architectural Frame ----
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (matHorizPx > 0f || matVertPx > 0f) {
                drawMuseumMatCutoutAndShadow(
                    leftInset = leftInsetPx,
                    topInset = topInsetPx,
                    style = settings.artFrameMatStyle
                )
            }
            if (settings.artFrameMatteFinish) {
                drawMatteGalleryFinish(
                    leftInset = leftInsetPx,
                    topInset = topInsetPx
                )
            }
            if (artwork?.isFireplaceHearth == true) {
                drawHearthGlow(
                    leftInset = leftInsetPx,
                    topInset = topInsetPx,
                    pulse = hearthPulse
                )
            }
            drawArchitecturalBezel(
                bezelPx = bezelPx,
                style = settings.artFrameBezelStyle
            )
        }

        // ---- 4. Compact, Understated Museum Placard (bottom-left) ----
        val placardVisible = showPlacard && settings.artFrameShowPlacard && artwork != null
        AnimatedVisibility(
            visible = placardVisible,
            enter = fadeIn(tween(600)),
            exit = fadeOut(tween(900)),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = leftInsetDp + 16.dp,
                    bottom = topInsetDp + 14.dp
                )
                .offset(x = burnInOffsetX.dp, y = burnInOffsetY.dp)
        ) {
            artwork?.let { CompactMuseumPlacard(it) }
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
            .size(CoilSize(3840, 2160))
            .crossfade(700)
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
// 1. MUSEUM-GRADE 3D ARCHITECTURAL MOLDING BEZEL
// ============================================================================================

private data class MoldingPalette(
    val outerShadow: Color,
    val outerChamfer: Color,
    val crestHighlight: Color,
    val midBright: Color,
    val midBase: Color,
    val midShade: Color,
    val coveShadow: Color,
    val filletAccent: Color,
    val rabbetDark: Color,
    val grainDark: Color,
    val grainLight: Color,
    val isWood: Boolean
)

private fun moldingPalette(style: ArtFrameBezelStyle): MoldingPalette = when (style) {
    ArtFrameBezelStyle.WARM_OAK -> MoldingPalette(
        outerShadow = Color(0xFF47301A),
        outerChamfer = Color(0xFFD6B483),
        crestHighlight = Color(0xFFE5C89B),
        midBright = Color(0xFFC59C68),
        midBase = Color(0xFFA87E4E),
        midShade = Color(0xFF835E37),
        coveShadow = Color(0xFF5A3E22),
        filletAccent = Color(0xFFD8B884),
        rabbetDark = Color(0xFF2B1C0E),
        grainDark = Color(0xFF4D3219),
        grainLight = Color(0xFFF2DFC0),
        isWood = true
    )
    ArtFrameBezelStyle.GALLERY_WALNUT -> MoldingPalette(
        outerShadow = Color(0xFF1A0F08),
        outerChamfer = Color(0xFF7B573D),
        crestHighlight = Color(0xFF8D674A),
        midBright = Color(0xFF66452E),
        midBase = Color(0xFF4A301F),
        midShade = Color(0xFF342014),
        coveShadow = Color(0xFF21130B),
        filletAccent = Color(0xFFA88654),
        rabbetDark = Color(0xFF120A05),
        grainDark = Color(0xFF1E1109),
        grainLight = Color(0xFF9E7657),
        isWood = true
    )
    ArtFrameBezelStyle.MATTE_BLACK -> MoldingPalette(
        outerShadow = Color(0xFF060607),
        outerChamfer = Color(0xFF3A3A3E),
        crestHighlight = Color(0xFF47474C),
        midBright = Color(0xFF2B2B2F),
        midBase = Color(0xFF1C1C1F),
        midShade = Color(0xFF121214),
        coveShadow = Color(0xFF09090B),
        filletAccent = Color(0xFF35353A),
        rabbetDark = Color(0xFF040405),
        grainDark = Color(0xFF08080A),
        grainLight = Color(0xFF5A5A60),
        isWood = false
    )
    ArtFrameBezelStyle.BRUSHED_GOLD -> MoldingPalette(
        outerShadow = Color(0xFF523C14),
        outerChamfer = Color(0xFFF2DC99),
        crestHighlight = Color(0xFFFFF0C2),
        midBright = Color(0xFFDAB664),
        midBase = Color(0xFFB8923E),
        midShade = Color(0xFF8C6B27),
        coveShadow = Color(0xFF5E4516),
        filletAccent = Color(0xFFF6E3A6),
        rabbetDark = Color(0xFF33240A),
        grainDark = Color(0xFF6E531E),
        grainLight = Color(0xFFFFF5D4),
        isWood = false
    )
    ArtFrameBezelStyle.FRAMELESS -> MoldingPalette(
        outerShadow = Color.Transparent,
        outerChamfer = Color.Transparent,
        crestHighlight = Color.Transparent,
        midBright = Color.Transparent,
        midBase = Color.Transparent,
        midShade = Color.Transparent,
        coveShadow = Color.Transparent,
        filletAccent = Color.Transparent,
        rabbetDark = Color.Transparent,
        grainDark = Color.Transparent,
        grainLight = Color.Transparent,
        isWood = false
    )
}

/**
 * Draws a sculpted 3D gallery molding frame with 7-stop cross-sectional lighting,
 * directional overhead gallery illumination per rail, clipped organic wood grain / brushed
 * metallic texture, inner fillet liner, razor-sharp 45° miter joints, and multi-layer rabbet AO.
 */
private fun DrawScope.drawArchitecturalBezel(
    bezelPx: Float,
    style: ArtFrameBezelStyle
) {
    if (style == ArtFrameBezelStyle.FRAMELESS || bezelPx <= 0f) return

    val w = size.width
    val h = size.height
    val t = bezelPx
    val p = moldingPalette(style)

    val topPath = Path().apply {
        moveTo(0f, 0f); lineTo(w, 0f); lineTo(w - t, t); lineTo(t, t); close()
    }
    val bottomPath = Path().apply {
        moveTo(0f, h); lineTo(w, h); lineTo(w - t, h - t); lineTo(t, h - t); close()
    }
    val leftPath = Path().apply {
        moveTo(0f, 0f); lineTo(t, t); lineTo(t, h - t); lineTo(0f, h); close()
    }
    val rightPath = Path().apply {
        moveTo(w, 0f); lineTo(w, h); lineTo(w - t, h - t); lineTo(w - t, t); close()
    }

    // 1. Top Rail (catches brightest overhead museum light)
    val topStops = arrayOf(
        0.00f to p.outerShadow,
        0.07f to p.outerChamfer,
        0.18f to p.crestHighlight,
        0.48f to p.midBright,
        0.74f to p.midBase,
        0.87f to p.coveShadow,
        0.94f to p.filletAccent,
        1.00f to p.rabbetDark
    )
    clipPath(topPath) {
        drawRect(
            brush = Brush.verticalGradient(colorStops = topStops, startY = 0f, endY = t),
            topLeft = Offset(0f, 0f),
            size = Size(w, t)
        )
        drawOrganicRailGrain(w = w, h = t, horizontal = true, origin = Offset.Zero, palette = p)
    }

    // 2. Left Stile (catches soft angled gallery light)
    val leftStops = arrayOf(
        0.00f to p.outerShadow,
        0.07f to p.outerChamfer,
        0.18f to p.midBright,
        0.50f to p.midBase,
        0.76f to p.midShade,
        0.87f to p.coveShadow,
        0.94f to p.filletAccent,
        1.00f to p.rabbetDark
    )
    clipPath(leftPath) {
        drawRect(
            brush = Brush.horizontalGradient(colorStops = leftStops, startX = 0f, endX = t),
            topLeft = Offset(0f, 0f),
            size = Size(t, h)
        )
        drawOrganicRailGrain(w = t, h = h, horizontal = false, origin = Offset.Zero, palette = p)
    }

    // 3. Right Stile (shaded side, mirrored from outer edge inward)
    val rightStops = arrayOf(
        0.00f to p.rabbetDark,
        0.06f to p.filletAccent,
        0.13f to p.coveShadow,
        0.28f to p.midShade,
        0.65f to p.midBase,
        0.86f to p.midShade,
        0.94f to p.outerChamfer.copy(alpha = 0.7f),
        1.00f to p.outerShadow
    )
    clipPath(rightPath) {
        drawRect(
            brush = Brush.horizontalGradient(colorStops = rightStops, startX = w - t, endX = w),
            topLeft = Offset(w - t, 0f),
            size = Size(t, h)
        )
        drawOrganicRailGrain(w = t, h = h, horizontal = false, origin = Offset(w - t, 0f), palette = p)
    }

    // 4. Bottom Rail (deepest sculptural shadow, mirrored from inner edge outward)
    val bottomStops = arrayOf(
        0.00f to p.rabbetDark,
        0.06f to p.filletAccent,
        0.13f to p.coveShadow,
        0.30f to p.midShade,
        0.62f to p.midBase,
        0.86f to p.midShade,
        0.94f to p.outerChamfer.copy(alpha = 0.55f),
        1.00f to p.outerShadow
    )
    clipPath(bottomPath) {
        drawRect(
            brush = Brush.verticalGradient(colorStops = bottomStops, startY = h - t, endY = h),
            topLeft = Offset(0f, h - t),
            size = Size(w, t)
        )
        drawOrganicRailGrain(w = w, h = t, horizontal = true, origin = Offset(0f, h - t), palette = p)
    }

    // 5. Subtle 45° Miter Join Hairline Seams
    val seamDark = Color.Black.copy(alpha = 0.42f)
    val seamLight = p.crestHighlight.copy(alpha = 0.14f)
    drawLine(seamDark, Offset(0f, 0f), Offset(t, t), strokeWidth = 1.4f)
    drawLine(seamLight, Offset(1.5f, 0f), Offset(t + 1.5f, t), strokeWidth = 0.8f)

    drawLine(seamDark, Offset(w, 0f), Offset(w - t, t), strokeWidth = 1.4f)
    drawLine(seamDark, Offset(0f, h), Offset(t, h - t), strokeWidth = 1.4f)
    drawLine(seamDark, Offset(w, h), Offset(w - t, h - t), strokeWidth = 1.4f)

    // 6. Multi-layered Ambient Occlusion Rabbet Shadow cast by the frame onto the mat board
    val innerW = w - 2 * t
    val innerH = h - 2 * t
    if (innerW > 0f && innerH > 0f) {
        // Layer A: Crisp contact shadow (5px)
        val cDepth = 6f
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), t, t + cDepth),
            topLeft = Offset(t, t),
            size = Size(innerW, cDepth)
        )
        drawRect(
            brush = Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent), t, t + cDepth),
            topLeft = Offset(t, t),
            size = Size(cDepth, innerH)
        )
        // Layer B: Soft diffused directional gallery shadow (26px top, 20px left, 10px bottom/right)
        val topShadow = t * 0.90f
        val leftShadow = t * 0.65f
        val botShadow = t * 0.35f
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.26f), Color.Transparent), t, t + topShadow),
            topLeft = Offset(t, t),
            size = Size(innerW, topShadow)
        )
        drawRect(
            brush = Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.20f), Color.Transparent), t, t + leftShadow),
            topLeft = Offset(t, t),
            size = Size(leftShadow, innerH)
        )
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.14f)), h - t - botShadow, h - t),
            topLeft = Offset(t, h - t - botShadow),
            size = Size(innerW, botShadow)
        )
        drawRect(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.14f)), w - t - botShadow, w - t),
            topLeft = Offset(w - t - botShadow, t),
            size = Size(botShadow, innerH)
        )
    }
}

/**
 * Draws organic wood grain fibers or fine brushed metallic streaks clipped inside a single rail.
 */
private fun DrawScope.drawOrganicRailGrain(
    w: Float,
    h: Float,
    horizontal: Boolean,
    origin: Offset,
    palette: MoldingPalette
) {
    val count = if (palette.isWood) 18 else 14
    val baseAlphaDark = if (palette.isWood) 0.14f else 0.08f
    val baseAlphaLight = if (palette.isWood) 0.07f else 0.09f

    for (i in 0 until count) {
        val frac = (i + 0.5f) / count
        val wave = sin(i * 1.9f) * 0.5f + 0.5f
        val isHighlight = (i % 3 == 0)
        val color = if (isHighlight) {
            palette.grainLight.copy(alpha = baseAlphaLight * (0.5f + wave * 0.7f))
        } else {
            palette.grainDark.copy(alpha = baseAlphaDark * (0.4f + wave * 0.8f))
        }
        val stroke = if (palette.isWood) (0.8f + wave * 1.6f) else 0.9f

        if (horizontal) {
            val y = origin.y + h * frac
            if (palette.isWood) {
                val path = Path().apply {
                    moveTo(origin.x, y)
                    cubicTo(
                        origin.x + w * 0.33f, y + (wave - 0.5f) * 3.5f,
                        origin.x + w * 0.66f, y - (wave - 0.5f) * 3.0f,
                        origin.x + w, y
                    )
                }
                drawPath(path, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round))
            } else {
                drawLine(color, Offset(origin.x, y), Offset(origin.x + w, y), strokeWidth = stroke)
            }
        } else {
            val x = origin.x + w * frac
            if (palette.isWood) {
                val path = Path().apply {
                    moveTo(x, origin.y)
                    cubicTo(
                        x + (wave - 0.5f) * 3.5f, origin.y + h * 0.33f,
                        x - (wave - 0.5f) * 3.0f, origin.y + h * 0.66f,
                        x, origin.y + h
                    )
                }
                drawPath(path, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round))
            } else {
                drawLine(color, Offset(x, origin.y), Offset(x, origin.y + h), strokeWidth = stroke)
            }
        }
    }
}

// ============================================================================================
// 2. ARCHIVAL COTTON-RAG MUSEUM MAT BOARD & 3D RECESSED WINDOW
// ============================================================================================

private fun DrawScope.drawArchivalMatBoard(
    bezelPx: Float,
    matHorizPx: Float,
    matVertPx: Float,
    style: ArtFrameMatStyle
) {
    if (style == ArtFrameMatStyle.NONE || (matHorizPx <= 0f && matVertPx <= 0f)) return

    val (spotCenter, midColor, edgeColor) = when (style) {
        ArtFrameMatStyle.CLASSIC_CREAM -> Triple(Color(0xFFF6F1E6), Color(0xFFEDE6D6), Color(0xFFDDD4C0))
        ArtFrameMatStyle.GALLERY_WHITE -> Triple(Color(0xFFF9F9F7), Color(0xFFF0F0EC), Color(0xFFE0E0DA))
        ArtFrameMatStyle.CHARCOAL -> Triple(Color(0xFF2E2E31), Color(0xFF232326), Color(0xFF171719))
        ArtFrameMatStyle.NONE -> return
    }

    val rectTopLeft = Offset(bezelPx, bezelPx)
    val rectSize = Size(size.width - 2 * bezelPx, size.height - 2 * bezelPx)
    if (rectSize.width <= 0f || rectSize.height <= 0f) return

    // Overhead gallery spotlight across the archival paper mat
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to spotCenter,
                0.55f to midColor,
                1.0f to edgeColor
            ),
            center = Offset(size.width * 0.50f, size.height * 0.22f),
            radius = max(size.width, size.height) * 0.85f
        ),
        topLeft = rectTopLeft,
        size = rectSize
    )
}

private fun DrawScope.drawMuseumMatCutoutAndShadow(
    leftInset: Float,
    topInset: Float,
    style: ArtFrameMatStyle
) {
    val w = size.width - 2 * leftInset
    val h = size.height - 2 * topInset
    if (w <= 0f || h <= 0f) return

    val isDarkMat = style == ArtFrameMatStyle.CHARCOAL
    val topLeftBevel = if (isDarkMat) Color(0xFF55555A) else Color(0xFFCBC3B4)
    val bottomRightBevel = if (isDarkMat) Color(0xFF8A8A90) else Color(0xFFFFFEF9)

    // True 45° beveled white archival mat-core window cut (3.5px)
    val b = 3.5f
    drawLine(topLeftBevel, Offset(leftInset - b, topInset - b), Offset(leftInset + w + b, topInset - b), strokeWidth = b)
    drawLine(topLeftBevel, Offset(leftInset - b, topInset - b), Offset(leftInset - b, topInset + h + b), strokeWidth = b)
    drawLine(bottomRightBevel, Offset(leftInset - b, topInset + h + b), Offset(leftInset + w + b, topInset + h + b), strokeWidth = b)
    drawLine(bottomRightBevel, Offset(leftInset + w + b, topInset - b), Offset(leftInset + w + b, topInset + h + b), strokeWidth = b)

    // Hairline dark recess seam right where the mat core meets the artwork
    drawRect(
        color = Color.Black.copy(alpha = 0.55f),
        topLeft = Offset(leftInset, topInset),
        size = Size(w, h),
        style = Stroke(width = 1.2f)
    )

    // Multi-layered soft ambient occlusion shadow cast by the thick mat onto the canvas
    val deepShadow = 16f
    val softShadow = 7f
    drawRect(
        brush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent), topInset, topInset + softShadow),
        topLeft = Offset(leftInset, topInset),
        size = Size(w, softShadow)
    )
    drawRect(
        brush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent), topInset, topInset + deepShadow),
        topLeft = Offset(leftInset, topInset),
        size = Size(w, deepShadow)
    )
    drawRect(
        brush = Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.32f), Color.Transparent), leftInset, leftInset + softShadow),
        topLeft = Offset(leftInset, topInset),
        size = Size(softShadow, h)
    )
    drawRect(
        brush = Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent), leftInset, leftInset + deepShadow),
        topLeft = Offset(leftInset, topInset),
        size = Size(deepShadow, h)
    )
}

// ============================================================================================
// 3. MATTE ANTI-GLARE GALLERY FINISH & HEARTH GLOW
// ============================================================================================

private fun DrawScope.drawMatteGalleryFinish(
    leftInset: Float,
    topInset: Float
) {
    val w = size.width - 2 * leftInset
    val h = size.height - 2 * topInset
    if (w <= 0f || h <= 0f) return

    // Overhead museum track-light radial falloff so the artwork looks illuminated from the room, not backlit
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color(0x0BFFF8EA),
                0.60f to Color.Transparent,
                1.0f to Color(0x30080706)
            ),
            center = Offset(size.width * 0.5f, size.height * 0.34f),
            radius = max(w, h) * 0.78f
        ),
        topLeft = Offset(leftInset, topInset),
        size = Size(w, h)
    )

    // Subtle matte black-level lift (Samsung The Frame matte anti-glare print look)
    drawRect(
        color = Color(0x07F4EFE4),
        topLeft = Offset(leftInset, topInset),
        size = Size(w, h)
    )
}

private fun DrawScope.drawHearthGlow(
    leftInset: Float,
    topInset: Float,
    pulse: Float
) {
    val w = size.width - 2 * leftInset
    val h = size.height - 2 * topInset
    if (w <= 0f || h <= 0f) return

    val glowAlpha = 0.06f + (pulse * 0.08f)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFF8C24).copy(alpha = glowAlpha),
                Color(0xFFFF5A1F).copy(alpha = glowAlpha * 0.35f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.5f, size.height * 0.78f),
            radius = max(w, h) * 0.62f
        ),
        topLeft = Offset(leftInset, topInset),
        size = Size(w, h)
    )
}

// ============================================================================================
// 4. COMPACT MUSEUM PLACARD (UNDERSTATED FOR 65" TV)
// ============================================================================================

@Composable
private fun CompactMuseumPlacard(artwork: ArtArtwork) {
    Column(
        modifier = Modifier
            .widthIn(max = 310.dp)
            .background(
                color = Color(0xB811100F),
                shape = RoundedCornerShape(6.dp)
            )
            .border(
                width = 0.75.dp,
                color = Color(0x33F7F4EC),
                shape = RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = artwork.title,
            color = Color(0xFFF7F4EC),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val artistLine = buildString {
            append(artwork.artist)
            if (artwork.year.isNotBlank()) {
                append(" · ")
                append(artwork.year)
            }
        }
        Text(
            text = artistLine,
            color = Color(0xBFD4CEC2),
            fontSize = 10.sp,
            fontStyle = FontStyle.Italic,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
