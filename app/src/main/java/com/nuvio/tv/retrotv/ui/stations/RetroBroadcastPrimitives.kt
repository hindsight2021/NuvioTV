package com.nuvio.tv.retrotv.ui.stations

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared 1980s/1990s analog broadcast UI primitives for Nuvio+ RetroTV 2027 stations.
 * Designed for 1080p couch legibility, broadcast-safe margins, and reduced-motion accessibility.
 */
@Composable
fun RetroStationBug(
    callSign: String,
    subLabel: String,
    primaryColor: Color,
    accentColor: Color,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val pulseAlpha = if (reducedMotion) {
        0.92f
    } else {
        val inf = rememberInfiniteTransition(label = "bugPulse")
        val v by inf.animateFloat(
            initialValue = 0.78f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Reverse),
            label = "bugAlpha"
        )
        v
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(primaryColor.copy(alpha = 0.78f))
            .border(1.5.dp, accentColor.copy(alpha = 0.85f * pulseAlpha), RoundedCornerShape(4.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accentColor.copy(alpha = pulseAlpha))
        )
        Column {
            Text(
                text = callSign,
                style = TextStyle(
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    letterSpacing = 1.4.sp,
                    shadow = Shadow(Color.Black, Offset(2f, 2f), 0f)
                ),
                maxLines = 1
            )
            if (subLabel.isNotBlank()) {
                Text(
                    text = subLabel,
                    color = accentColor,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Short 3-4 second animated station ident card shown cleanly on tune-in (never restarts
 * on player reconnect, immediately yields to channel surf).
 */
@Composable
fun RetroStationIdentBanner(
    visible: Boolean,
    eyebrow: String,
    headline: String,
    subline: String,
    footer: String,
    primaryColor: Color,
    accentColor: Color,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) fadeIn(tween(140)) else slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(220)),
        exit = if (reducedMotion) fadeOut(tween(180)) else slideOutVertically(tween(240)) { it / 2 } + fadeOut(tween(220)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .width(560.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            primaryColor.copy(alpha = 0.94f),
                            Color(0xEE0B0E17)
                        )
                    )
                )
                .border(2.dp, accentColor, RoundedCornerShape(5.dp))
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .background(accentColor, RoundedCornerShape(2.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = eyebrow,
                        color = Color(0xFF0A0D14),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp
                    )
                }
                if (footer.isNotBlank()) {
                    Text(
                        text = footer,
                        color = accentColor.copy(alpha = 0.92f),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = headline,
                style = TextStyle(
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 19.sp,
                    shadow = Shadow(Color.Black, Offset(2f, 2f), 0f)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subline.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subline,
                    color = Color(0xFFE2E8F0),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Muted vintage broadcast color-bar strip (used for BLOOP! control-room identity).
 */
@Composable
fun RetroAnalogColorBarsStrip(modifier: Modifier = Modifier) {
    val bars = listOf(
        Color(0xFFB5B5B5), Color(0xFFD4C14A), Color(0xFF4AB8C2),
        Color(0xFF4CA85E), Color(0xFFB353A7), Color(0xFFC24A4A), Color(0xFF4259B8)
    )
    Canvas(modifier = modifier.height(5.dp).fillMaxWidth()) {
        val w = size.width / bars.size
        bars.forEachIndexed { i, c ->
            drawRect(c, Offset(i * w, 0f), Size(w + 1f, size.height))
        }
    }
}
