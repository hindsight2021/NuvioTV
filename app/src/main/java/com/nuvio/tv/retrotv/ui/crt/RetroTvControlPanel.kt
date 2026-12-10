@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.retrotv.ui.crt

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import kotlin.math.cos
import kotlin.math.sin

private val PanelGunmetalTop = Color(0xFF2B2E33)
private val PanelGunmetalBottom = Color(0xFF141619)
private val PanelBorder = Color(0xFF4B5058)
private val KnobCollar = Color(0xFF0C0D0F)
private val KnobCapLight = Color(0xFFC2C6CC)
private val KnobCapMid = Color(0xFF6B7078)
private val KnobCapDark = Color(0xFF24272C)
private val LedWindowBg = Color(0xFF070907)
private val LedRed = Color(0xFFFF3B30)
private val LedGreen = Color(0xFF39FF14)
private val AmberBacklight = Color(0xFFFFC400)
private val AmberBacklightDim = Color(0xFF9C6D00)
private val PhosphorFocus = Color(0xFF39FF14)

/**
 * 3D-shaded, animated knurled 1980s/90s CRT television rotary knob.
 */
@Composable
fun RetroRotaryKnob(
    label: String,
    rotationDegrees: Float,
    accentColor: Color,
    indicatorFraction: Float? = null,
    size: Dp = 68.dp,
    modifier: Modifier = Modifier
) {
    val animatedAngle by animateFloatAsState(
        targetValue = rotationDegrees,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "retroKnobRotation"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = this.size.minDimension / 2f
            val collarRadius = radius
            val faceRadius = radius * 0.88f
            val capRadius = radius * 0.64f

            // Outer recessed collar
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF2B2D31), KnobCollar),
                    center = center,
                    radius = collarRadius
                ),
                radius = collarRadius,
                center = center
            )
            drawCircle(
                color = Color.Black,
                radius = collarRadius,
                center = center,
                style = Stroke(width = radius * 0.055f)
            )

            // 12 radial dial tick marks
            for (i in 0 until 12) {
                val angleRad = Math.toRadians((i * 30.0) - 90.0)
                val outer = faceRadius * 0.98f
                val inner = faceRadius * 0.80f
                drawLine(
                    color = Color(0xFF9EA4AC),
                    start = Offset(
                        center.x + (cos(angleRad) * inner).toFloat(),
                        center.y + (sin(angleRad) * inner).toFloat()
                    ),
                    end = Offset(
                        center.x + (cos(angleRad) * outer).toFloat(),
                        center.y + (sin(angleRad) * outer).toFloat()
                    ),
                    strokeWidth = radius * 0.032f,
                    cap = StrokeCap.Round
                )
            }

            // Optional glowing segmented volume arc around collar
            if (indicatorFraction != null) {
                val fraction = indicatorFraction.coerceIn(0f, 1f)
                val segments = 16
                val litSegments = (fraction * segments).toInt()
                val arcRadius = faceRadius * 0.72f
                val startAngle = 135f
                val segSweep = 270f / segments
                for (s in 0 until segments) {
                    val segStart = startAngle + (s * segSweep) + (segSweep * 0.16f)
                    val segSweepDraw = segSweep * 0.68f
                    val segColor = if (s < litSegments) accentColor else accentColor.copy(alpha = 0.16f)
                    drawArc(
                        color = segColor,
                        startAngle = segStart,
                        sweepAngle = segSweepDraw,
                        useCenter = false,
                        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                        size = Size(arcRadius * 2f, arcRadius * 2f),
                        style = Stroke(width = radius * 0.068f, cap = StrokeCap.Round)
                    )
                }
            }

            // Rotating metallic knurled knob cap
            rotate(degrees = animatedAngle, pivot = center) {
                val notchCount = 24
                for (i in 0 until notchCount) {
                    val angleRad = Math.toRadians((i * (360.0 / notchCount)) - 90.0)
                    val notchOuter = capRadius * 1.03f
                    val notchInner = capRadius * 0.89f
                    drawLine(
                        color = Color(0xFF14161A),
                        start = Offset(
                            center.x + (cos(angleRad) * notchInner).toFloat(),
                            center.y + (sin(angleRad) * notchInner).toFloat()
                        ),
                        end = Offset(
                            center.x + (cos(angleRad) * notchOuter).toFloat(),
                            center.y + (sin(angleRad) * notchOuter).toFloat()
                        ),
                        strokeWidth = radius * 0.045f,
                        cap = StrokeCap.Round
                    )
                }

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(KnobCapLight, KnobCapMid, KnobCapDark),
                        center = Offset(center.x - capRadius * 0.25f, center.y - capRadius * 0.25f),
                        radius = capRadius * 1.4f
                    ),
                    radius = capRadius,
                    center = center
                )
                drawCircle(
                    color = Color(0xFF0A0B0C),
                    radius = capRadius,
                    center = center,
                    style = Stroke(width = radius * 0.045f)
                )

                val pointerPath = Path().apply {
                    val tipY = center.y - capRadius * 0.90f
                    val baseY = center.y - capRadius * 0.50f
                    moveTo(center.x, tipY)
                    lineTo(center.x - radius * 0.065f, baseY)
                    lineTo(center.x + radius * 0.065f, baseY)
                    close()
                }
                drawPath(path = pointerPath, color = Color.White)
                drawPath(
                    path = pointerPath,
                    color = accentColor.copy(alpha = 0.85f),
                    style = Stroke(width = radius * 0.02f)
                )
            }
        }

        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = Color(0xFFC2C7CE),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp
        )
    }
}

/**
 * Physical right-hand 1990s CRT TV control deck mounted into the television bezel:
 * - Illuminated top-right BACK TO GUIDE push-button
 * - Glowing 7-segment LED channel window
 * - Rotating CHANNEL dial + tactile CH ▲ / CH ▼ buttons
 * - Rotating VOLUME dial + glowing level arc + tactile VOL + / VOL − buttons
 * - Molded speaker grille louvers & glowing power LED
 */
@Composable
fun RetroTvControlPanel(
    channelFormatted: String,
    channelNumber: Int,
    volumeFraction: Float,
    isMuted: Boolean,
    isWoodgrain: Boolean,
    powerProgress: Float,
    guideFocusRequester: FocusRequester,
    onOpenGuide: () -> Unit,
    onChannelUp: () -> Unit,
    onChannelDown: () -> Unit,
    onVolumeUp: () -> Unit,
    onVolumeDown: () -> Unit,
    onExitPanelLeft: () -> Unit,
    modifier: Modifier = Modifier
) {
    val panelTop = if (isWoodgrain) Color(0xFF3E2918) else PanelGunmetalTop
    val panelBottom = if (isWoodgrain) Color(0xFF21150C) else PanelGunmetalBottom
    val borderColor = if (isWoodgrain) Color(0xFF6B472B) else PanelBorder

    Column(
        modifier = modifier
            .width(142.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.verticalGradient(listOf(panelTop, panelBottom)))
            .border(1.5.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 12.dp)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                    onExitPanelLeft()
                    true
                } else {
                    false
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Top-Right Back-to-Guide Illuminated Push-Button
        RetroGuidePushButton(
            label = "BACK TO GUIDE",
            focusRequester = guideFocusRequester,
            onClick = onOpenGuide,
            modifier = Modifier.fillMaxWidth()
        )

        // 2. Dark Tinted 7-Segment LED Channel Window
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(LedWindowBg)
                .border(1.5.dp, Color(0xFF2A2D32), RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "CH $channelFormatted",
                color = LedRed,
                fontSize = 18.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp
            )
        }

        // 3. CHANNEL Rotary Dial + Vertical Tactile Buttons (clean single-column D-Pad navigation)
        RetroRotaryKnob(
            label = "VHF / CH",
            rotationDegrees = channelNumber * 28f,
            accentColor = LedGreen,
            size = 64.dp
        )
        PanelActionButton(label = "CH  ▲  UP", onClick = onChannelUp)
        PanelActionButton(label = "CH  ▼  DOWN", onClick = onChannelDown)

        Spacer(modifier = Modifier.height(2.dp))

        // 4. VOLUME Rotary Dial + Vertical Tactile Buttons
        RetroRotaryKnob(
            label = if (isMuted) "VOL (MUTE)" else "VOLUME",
            rotationDegrees = -135f + (if (isMuted) 0f else volumeFraction.coerceIn(0f, 1f)) * 270f,
            accentColor = LedGreen,
            indicatorFraction = if (isMuted) 0f else volumeFraction,
            size = 64.dp
        )
        PanelActionButton(label = "VOL  +", onClick = onVolumeUp)
        PanelActionButton(label = "VOL  −", onClick = onVolumeDown)

        Spacer(modifier = Modifier.weight(1f))

        // 5. Classic Molded Speaker Grille Louvers + Power LED
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
            ) {
                val slots = 5
                val slotH = size.height / (slots * 2f - 1f)
                for (i in 0 until slots) {
                    val y = i * slotH * 2f
                    drawRoundRect(
                        color = Color(0xFF090A0C),
                        topLeft = Offset(0f, y),
                        size = Size(size.width, slotH),
                        cornerRadius = CornerRadius(slotH / 2f, slotH / 2f)
                    )
                }
            }

            // Glowing power LED
            Canvas(modifier = Modifier.size(16.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val ledColor = if (isWoodgrain) Color(0xFFFF4D2E) else LedGreen
                val alpha = 0.35f + 0.65f * powerProgress.coerceIn(0f, 1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ledColor.copy(alpha = alpha), Color.Transparent),
                        center = c,
                        radius = size.minDimension / 2f
                    ),
                    radius = size.minDimension / 2f,
                    center = c
                )
                drawCircle(color = Color.White.copy(alpha = alpha * 0.85f), radius = 3.2f, center = c)
            }
        }
    }
}

/**
 * Illuminated retro push-button used both on the physical TV panel and as a compact
 * top-right floating button in 16:9 / clean modes.
 */
@Composable
fun RetroGuidePushButton(
    label: String,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val mod = modifier
        .height(36.dp)
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
        .onFocusChanged { focused = it.isFocused }

    Card(
        onClick = onClick,
        modifier = mod,
        shape = CardDefaults.shape(RoundedCornerShape(4.dp)),
        colors = CardDefaults.colors(
            containerColor = Color(0xFF4A3300),
            focusedContainerColor = AmberBacklight
        ),
        border = CardDefaults.border(
            border = Border(BorderStroke(1.2.dp, AmberBacklightDim), shape = RoundedCornerShape(4.dp)),
            focusedBorder = Border(BorderStroke(2.dp, PhosphorFocus), shape = RoundedCornerShape(4.dp))
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (focused) Color(0xFF141000) else Color(0xFFFFE7A0),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.7.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PanelActionButton(
    label: String,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .onFocusChanged { focused = it.isFocused },
        shape = CardDefaults.shape(RoundedCornerShape(4.dp)),
        colors = CardDefaults.colors(
            containerColor = Color(0xFF22252A),
            focusedContainerColor = Color(0xFF234D2A)
        ),
        border = CardDefaults.border(
            border = Border(BorderStroke(1.dp, Color(0xFF454A52)), shape = RoundedCornerShape(4.dp)),
            focusedBorder = Border(BorderStroke(2.dp, PhosphorFocus), shape = RoundedCornerShape(4.dp))
        )
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (focused) Color.White else Color(0xFFD0D5DC),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
    }
}
