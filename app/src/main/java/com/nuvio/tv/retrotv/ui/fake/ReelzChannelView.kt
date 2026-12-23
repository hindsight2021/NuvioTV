package com.nuvio.tv.retrotv.ui.fake

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.viewinterop.AndroidView
import com.nuvio.tv.retrotv.weather.RetroReelzFeed
import kotlinx.coroutines.delay

/**
 * CH 07: 4ReelZ TV — 24/7 Non-Stop Viral Shorts (Handsome Men, Hilarious Comedy, Viral Chaos).
 * Constantly updated via CT 111 backend, auto-advancing seamlessly with the permanent
 * semi-transparent "4ReelZ TV" brand watermark bug anchored bottom-right at all times!
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ReelzChannelView(
    feed: RetroReelzFeed?,
    modifier: Modifier = Modifier
) {
    val reels = feed?.reels.orEmpty()
    var idx by remember(feed?.updatedAt) {
        mutableIntStateOf((feed?.startIndex ?: 0).coerceAtLeast(0))
    }
    val current = if (reels.isNotEmpty()) reels[idx % reels.size] else null

    // Seamless auto-advance through viral shorts so 4ReelZ never stalls or repeats!
    LaunchedEffect(idx, current?.youtubeId, reels.size) {
        if (current == null || reels.isEmpty()) return@LaunchedEffect
        val waitMs = ((current.durationSec.coerceIn(28, 60)) * 1000L)
        delay(waitMs)
        idx = (idx + 1) % reels.size
    }

    val webViewHolder = remember { arrayOfNulls<WebView>(1) }
    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewHolder[0]?.stopLoading()
                webViewHolder[0]?.loadUrl("about:blank")
                webViewHolder[0]?.destroy()
                webViewHolder[0] = null
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF04060D))) {
        if (current != null) {
            val embedUrl = "https://www.youtube.com/embed/${current.youtubeId}?autoplay=1&controls=0&rel=0&modestbranding=1&playsinline=1"
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(android.graphics.Color.BLACK)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        webViewClient = WebViewClient()
                        webChromeClient = WebChromeClient()
                        webViewHolder[0] = this
                        loadUrl(embedUrl)
                    }
                },
                update = { wv ->
                    if (wv.tag != current.youtubeId) {
                        wv.tag = current.youtubeId
                        wv.loadUrl(embedUrl)
                    }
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
                .alpha(0.74f)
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
