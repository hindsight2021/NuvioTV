package com.nuvio.tv.retrotv.ui.fake

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.ui.AspectRatioFrameLayout
import com.nuvio.tv.retrotv.weather.RetroReelzFeed
import kotlinx.coroutines.delay

/**
 * CH 07: 4ReelZ TV — 24/7 Non-Stop Viral Shorts (Handsome Men, Hilarious Comedy, Pets & Chaos).
 *
 * Streams direct MP4 reels via CT 111's hardened proxy into native Media3 ExoPlayer —
 * ZERO YouTube WebView Error 153, ZERO manual input required: auto-plays back-to-back
 * seamlessly, skips broken items in <300ms, and keeps the semi-transparent "4ReelZ TV"
 * watermark anchored bottom-right at all times!
 */
@Composable
fun ReelzChannelView(
    feed: RetroReelzFeed?,
    volume: Float = 0.85f,
    modifier: Modifier = Modifier
) {
    val reels = feed?.reels.orEmpty()
    var idx by remember(feed?.updatedAt) {
        mutableIntStateOf((feed?.startIndex ?: 0).coerceAtLeast(0))
    }
    var isBuffering by remember { mutableStateOf(true) }
    val current = if (reels.isNotEmpty()) reels[idx % reels.size] else null

    // Safety cap: if any reel stalls or runs past 62s, auto-advance cleanly so 4ReelZ never hangs!
    LaunchedEffect(idx, current?.youtubeId, reels.size) {
        if (current == null || reels.isEmpty()) return@LaunchedEffect
        isBuffering = true
        delay(62_000L)
        idx = (idx + 1) % reels.size
    }

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF04060D))) {
        if (current != null && current.streamUrl.isNotBlank()) {
            RetroDirectVideoPlayer(
                url = current.streamUrl,
                muted = false,
                volume = volume,
                loop = false,
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT,
                onVideoReady = { isBuffering = false },
                onEnded = {
                    if (reels.isNotEmpty()) idx = (idx + 1) % reels.size
                },
                onError = {
                    if (reels.isNotEmpty()) idx = (idx + 1) % reels.size
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "LOADING 4REELZ 24/7 VIRAL FEED...",
                    color = Color(0xFF38BDF8),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp
                )
            }
        }

        if (isBuffering && current != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xB8090E1E))
                    .border(1.dp, Color(0x8838BDF8), RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "NEXT REEL LOADING  •  ${current.category}",
                    color = Color(0xFF38BDF8),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
            }
        }

        // Top-Left Live Category & Title Pill
        if (current != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xB80F172A))
                    .border(1.dp, Color(0xAA38BDF8), RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "🔥 ${current.category}",
                    color = Color(0xFFFACC15),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp
                )
                Text(
                    text = current.title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Bottom-Left Hashtag Strip
            Text(
                text = current.tags,
                color = Color(0xD8FFFFFF),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = 14.dp)
            )
        }

        // Permanent Semi-Transparent "4ReelZ TV" Brand Watermark Bug — Bottom Right ALWAYS!
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 14.dp)
                .alpha(0.76f)
                .clip(RoundedCornerShape(9.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xCC0F172A), Color(0xBBEC4899))))
                .border(1.5.dp, Color(0x88FFFFFF), RoundedCornerShape(9.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "4ReelZ",
                color = Color(0xFF38BDF8),
                fontWeight = FontWeight.Black,
                fontSize = 16.sp,
                letterSpacing = 0.8.sp
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFEC4899))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "TV",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp
                )
            }
        }
    }
}
