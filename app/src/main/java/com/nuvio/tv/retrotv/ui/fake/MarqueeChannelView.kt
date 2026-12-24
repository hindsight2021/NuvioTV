package com.nuvio.tv.retrotv.ui.fake

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.tv.retrotv.weather.RetroMarqueeBroadcast
import com.nuvio.tv.retrotv.weather.RetroMarqueeRundownTurn
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MarqueeVelvet = Color(0xFF14070D)
private val MarqueeGold = Color(0xFFFBBF24)
private val MarqueeGoldLight = Color(0xFFFEF3C7)
private val MarqueeCrimson = Color(0xFF991B1B)

/**
 * CH 04: The Marquee — Personalized Daily What-To-Watch TV & Movie Show with Mazel Movieton!
 * Full-bleed glamorous velvet-and-gold Hollywood studio with animated Mazel Movieton,
 * posters, IMDb/TMDB ratings, episode discussions, YOUR tracked shows, and a 7-day calendar.
 */
@Composable
fun MarqueeChannelView(
    marquee: RetroMarqueeBroadcast?,
    isHostSpeaking: Boolean,
    getNarrationPositionMs: () -> Long? = { null },
    modifier: Modifier = Modifier
) {
    val latestMarquee by rememberUpdatedState(marquee)
    val latestPos by rememberUpdatedState(getNarrationPositionMs)

    var clockText by remember { mutableStateOf("") }
    var activeTurn by remember { mutableStateOf<RetroMarqueeRundownTurn?>(null) }
    var inIntro by remember { mutableStateOf(false) }
    var fallbackSlideIdx by remember { mutableStateOf(0) }

    val slideOrder = listOf("tonight", "movies", "calendar", "picks")

    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("EEE MMM d  •  h:mm:ss a", Locale.US)
        var ticks = 0
        while (true) {
            clockText = fmt.format(Date())
            val rd = latestMarquee?.rundown.orEmpty()
            val posMs = latestPos()
            if (posMs != null && rd.isNotEmpty()) {
                inIntro = posMs < rd.first().startMs
                activeTurn = rd.firstOrNull { posMs >= it.startMs && posMs < it.endMs }
            } else {
                inIntro = false
                activeTurn = null
                if (ticks > 0 && ticks % 40 == 0) {
                    fallbackSlideIdx = (fallbackSlideIdx + 1) % slideOrder.size
                }
            }
            delay(250L)
            ticks++
        }
    }

    val isActivelySpeaking = isHostSpeaking && !inIntro && (activeTurn != null || marquee?.rundown.isNullOrEmpty())
    val activeSlide = activeTurn?.slide?.lowercase(Locale.US) ?: slideOrder[fallbackSlideIdx]
    val tonightTv = marquee?.tonightTv.orEmpty()
    val newMovies = marquee?.newMovies.orEmpty()
    val topPicks = marquee?.topPicks.orEmpty()
    val calendar = marquee?.calendar.orEmpty()

    val featuredList = when (activeSlide) {
        "movies" -> newMovies
        "picks" -> topPicks
        else -> tonightTv
    }
    val hero = featuredList.getOrNull(activeTurn?.featuredIndex ?: 0) ?: featuredList.firstOrNull()

    val caption = activeTurn?.text
        ?: if (inIntro) "★ THE WATCH LIST • LIVE FROM SUNSET STRIP STUDIO 4 W/ MAZEL MOVIETON ★"
        else marquee?.hostSegments?.firstOrNull()
            ?: "Darling, pouring the bubbly and loading tonight's must-watch TV & cinema guide..."

    val ticker = marquee?.tickerItems?.takeIf { it.isNotEmpty() }?.joinToString("   ★   ")
        ?: "THE MARQUEE • WHAT TO WATCH W/ MAZEL MOVIETON • DAILY TV & MOVIE PREMIERES"

    Box(modifier = modifier.fillMaxSize().background(MarqueeVelvet)) {
        // Full-bleed glamorous animated Mazel Movieton studio with real audio-synced lip-sync!
        AnimatedStudioHostStage(
            host = StudioHostId.MAZEL,
            isActivelySpeaking = isActivelySpeaking,
            vignetteBottomColor = Color(0xF0120408),
            getAudioPositionMs = getNarrationPositionMs,
            lipSyncFrames = marquee?.lipSyncFrames.orEmpty(),
            lipSyncFps = marquee?.lipSyncFps ?: 15,
            lipSyncChoreo = marquee?.lipSyncChoreo.orEmpty(),
            modifier = Modifier.fillMaxSize()
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Hollywood Gold Network Bug
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Color(0xEE92400E), Color(0xE07F1D1D), Color(0xCC14070D))))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .background(MarqueeGold, RoundedCornerShape(3.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "★ THE MARQUEE",
                            color = Color(0xFF1C0A04),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = "WHAT TO WATCH  •  MAZEL MOVIETON",
                        color = MarqueeGoldLight,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isActivelySpeaking) "● ON AIR" else "● DAILY GUIDE",
                        color = if (isActivelySpeaking) MarqueeGold else Color(0xFF4ADE80),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                    Text(
                        text = clockText,
                        color = MarqueeGoldLight,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }

            // Right-Side Giant Art Deco Hollywood Display Wall
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .fillMaxWidth(0.54f)
                        .fillMaxHeight(0.86f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xE8160710))
                        .border(2.dp, MarqueeGold.copy(alpha = 0.9f), RoundedCornerShape(8.dp))
                ) {
                    // Section Tab Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF280B18))
                    ) {
                        listOf("tonight" to "TONIGHT TV", "movies" to "NEW MOVIES", "calendar" to "7-DAY CAL", "picks" to "TOP PICKS").forEach { (key, lbl) ->
                            val sel = activeSlide == key
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(if (sel) MarqueeGold else Color.Transparent)
                                    .padding(vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (sel) Color(0xFF1C0A04) else MarqueeGoldLight,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    // Active Slide Content
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (activeSlide == "calendar") {
                            Text(
                                text = "📅 7-DAY UPCOMING EPISODES & MOVIE PREMIERES",
                                color = MarqueeGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                            calendar.take(6).forEach { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (entry.isTracked) Color(0x33F59E0B) else Color(0x16FFFFFF))
                                        .border(
                                            1.dp,
                                            if (entry.isTracked) MarqueeGold else MarqueeGold.copy(alpha = 0.25f),
                                            RoundedCornerShape(5.dp)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .background(if (entry.dayTag == "TODAY") MarqueeCrimson else Color(0xFF78350F), RoundedCornerShape(3.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = entry.dayTag.take(10),
                                            color = Color.White,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.5.sp
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title,
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                append(entry.episodeCode)
                                                if (entry.episodeTitle.isNotBlank()) append(" • ${entry.episodeTitle}")
                                            },
                                            color = MarqueeGoldLight,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "★ ${String.format(Locale.US, "%.1f", entry.rating)}",
                                        color = MarqueeGold,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        } else {
                            if (hero != null) {
                                val showSilentTrailer = (activeSlide == "movies" || activeSlide == "picks") && hero.trailerStreamUrl.isNotBlank()
                                if (showSilentTrailer) {
                                    // Silent Official Movie/Pick Trailer playing inside Mazel's studio window while she talks!
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(176.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black)
                                            .border(2.dp, MarqueeGold, RoundedCornerShape(8.dp))
                                    ) {
                                        if (hero.posterUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = hero.posterUrl,
                                                contentDescription = hero.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        RetroDirectVideoPlayer(
                                            url = hero.trailerStreamUrl,
                                            muted = true,
                                            loop = true,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        // Top-left gold TRAILER badge + rating
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(6.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color(0xD814070D))
                                                .border(1.dp, MarqueeGold, RoundedCornerShape(4.dp))
                                                .padding(horizontal = 7.dp, vertical = 2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (hero.isRewatch) "♻️ COZY REWATCH TRAILER" else "🎬 OFFICIAL TRAILER (MUTED)",
                                                color = MarqueeGold,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 9.sp
                                            )
                                            Text(
                                                text = "★ ${String.format(Locale.US, "%.1f", hero.rating)}",
                                                color = Color.White,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 9.5.sp
                                            )
                                        }
                                        // Bottom title gradient overlay
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .fillMaxWidth()
                                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE80A0308))))
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Column {
                                                Text(
                                                    text = hero.title,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 15.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${hero.episodeCode.ifBlank { hero.mediaType.uppercase(Locale.US) }}  •  ${hero.overview}",
                                                    color = MarqueeGoldLight,
                                                    fontSize = 10.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        if (hero.posterUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = hero.posterUrl,
                                                contentDescription = hero.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .width(110.dp)
                                                    .height(162.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .border(2.dp, MarqueeGold, RoundedCornerShape(8.dp))
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .background(
                                                            when {
                                                                hero.isRewatch -> Color(0xFF059669)
                                                                hero.isTracked -> Color(0xFF16A34A)
                                                                else -> MarqueeCrimson
                                                            },
                                                            RoundedCornerShape(4.dp)
                                                        )
                                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = when {
                                                            hero.isRewatch -> "COZY REWATCH"
                                                            hero.isTracked -> "YOUR SHOW"
                                                            else -> hero.episodeCode.ifBlank { hero.mediaType.uppercase(Locale.US) }
                                                        },
                                                        color = Color.White,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Black,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                                Text(
                                                    text = "★ ${String.format(Locale.US, "%.1f", hero.rating)}/10  ${hero.stars}",
                                                    color = MarqueeGold,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 11.5.sp
                                                )
                                            }
                                            Spacer(Modifier.height(5.dp))
                                            Text(
                                                text = hero.title,
                                                color = Color.White,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 17.sp,
                                                lineHeight = 20.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (hero.episodeTitle.isNotBlank()) {
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = "${hero.episodeCode} • “${hero.episodeTitle}”",
                                                    color = MarqueeGold,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.height(5.dp))
                                            Text(
                                                text = hero.overview,
                                                color = Color(0xFFF3ECE4),
                                                fontSize = 11.5.sp,
                                                lineHeight = 15.sp,
                                                maxLines = 4,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.weight(1f))

                            // Crisp 3-Card Poster Strip (larger & readable from couch, zero text cut-off!)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                featuredList.drop(1).take(3).forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0x22FFFFFF))
                                            .border(1.dp, MarqueeGold.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                            .padding(5.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (item.posterUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = item.posterUrl,
                                                contentDescription = item.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .width(42.dp)
                                                    .height(62.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 10.5.sp,
                                                lineHeight = 13.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "★ ${String.format(Locale.US, "%.1f", item.rating)}",
                                                color = MarqueeGold,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Glamorous Lower-Third Chyron
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                Box(
                    modifier = Modifier
                        .background(MarqueeGold, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "MAZEL MOVIETON  •  ${activeTurn?.badge ?: "HOLLYWOOD DESK"}",
                        color = Color(0xFF1C0A04),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.5.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp, topEnd = 4.dp))
                        .background(Color(0xEB180710))
                        .border(1.5.dp, MarqueeGold, RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp, topEnd = 4.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "“$caption”",
                        color = MarqueeGoldLight,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Gold Hollywood Marquee Scrolling Ticker
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(Color(0xFF78350F))
                    .border(1.dp, MarqueeGold),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(MarqueeGold)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "MARQUEE",
                        color = Color(0xFF1C0A04),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                }
                Text(
                    text = "  $ticker   ★   $ticker  ",
                    color = Color(0xFFFEF9C3),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .basicMarquee(iterations = Int.MAX_VALUE)
                )
            }
        }
    }
}
