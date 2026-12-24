package com.nuvio.tv.retrotv.ui.fake

import android.view.KeyEvent
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.retrotv.model.RetroChannel
import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.retrotv.schedule.BroadcastClockEngine
import com.nuvio.tv.retrotv.weather.RetroExtraChannelsRepository
import com.nuvio.tv.retrotv.weather.RetroGuideV2Ad
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val GuideBlueTop = Color(0xFF0A1466)
private val GuideBlueGrid = Color(0xFF0E1D7A)
private val GuideBlueRowAlt = Color(0xFF13258C)
private val GuideTeal = Color(0xFF1E7E8F)
private val GuideTealDark = Color(0xFF145668)
private val GuideHighlightYellow = Color(0xFFFFE047)
private val GuideMagentaLine = Color(0xFFD946EF)
private val GuideGridBorder = Color(0xFF4B6BD6)
private val GuideBevelLight = Color(0x5580D8FF)

private fun parseHexColor(hex: String, fallback: Color): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(fallback)

@DrawableRes
private fun localDrawableForAdKey(artKey: String): Int? = when (artKey.lowercase(Locale.US)) {
    "honest_norm" -> R.drawable.retro_guide_ad_honest_norm
    "video_store" -> R.drawable.retro_guide_ad_video_store
    "laser_muffler" -> R.drawable.retro_guide_ad_laser_muffler
    "beau_bistro" -> R.drawable.retro_guide_ad_beau_bistro
    "robo_wars" -> R.drawable.retro_guide_ad_robo_wars
    "donuts_taxidermy" -> R.drawable.retro_guide_ad_donuts_taxidermy
    "host_stormy" -> R.drawable.retro_host_stormy_closed
    "host_graham" -> R.drawable.knn_anchor_graham_closed
    "host_mazel" -> R.drawable.retro_host_mazel_closed
    "host_jax" -> R.drawable.retro_host_jax_closed
    "host_ella" -> R.drawable.retro_host_ella_closed
    "host_mickey" -> R.drawable.retro_host_mickey_closed
    else -> null
}

private val FALLBACK_GUIDE_V2_ADS = listOf(
    RetroGuideV2Ad(
        id = "promo_weather", badge = "CH 02 • LIVE RADAR", channelNum = 2,
        headline = "STORMY MCDANIELS LIVE AT THE WALL",
        subline = "Full-Screen Fredericton Doppler Radar, Snow Totals & Maritimes Map!",
        footer = "THE WEATHER NETWORK • TUNE CH 02 NOW", artKey = "host_stormy", artUrl = "",
        bgTopHex = "#003B8E", bgBottomHex = "#00143D", accentHex = "#FFD54F", tag = "LIVE PROMO"
    ),
    RetroGuideV2Ad(
        id = "local_honest_norm", badge = "HONEST NORM'S", channelNum = null,
        headline = "SLIGHTLY-FLOODED USED CARS",
        subline = "1993 Pontiac Sunbird! Only 290,000 km! Smells faintly of the Saint John River!",
        footer = "NO CREDIT? WE TAKE YOUR VCR! • HWY 102", artKey = "honest_norm", artUrl = "",
        bgTopHex = "#7C2D12", bgBottomHex = "#270E05", accentHex = "#FACC15", tag = "LOCAL 95 AD"
    ),
    RetroGuideV2Ad(
        id = "promo_knn", badge = "CH 03 • BREAKING", channelNum = 3,
        headline = "KNN MARITIMES NEWS DESK",
        subline = "Graham MacAllister & Nadine Doucet — NB, World, AI & Economy Hourly!",
        footer = "KINGSCLEAR NEWS NETWORK • CH 03", artKey = "host_graham", artUrl = "",
        bgTopHex = "#7F1D1D", bgBottomHex = "#1F0709", accentHex = "#FCA5A5", tag = "LIVE PROMO"
    ),
    RetroGuideV2Ad(
        id = "local_video_store", badge = "FRIDAY NIGHT VHS", channelNum = 4,
        headline = "BE KIND, PLEASE REWIND!",
        subline = "2 New Releases + 1 Classic VHS + Jumbo Popcorn for \$5.99 All Weekend!",
        footer = "KINGSCLEAR VIDEO & SNACK BAR", artKey = "video_store", artUrl = "",
        bgTopHex = "#0C2D94", bgBottomHex = "#061242", accentHex = "#FFE047", tag = "LOCAL 95 AD"
    ),
    RetroGuideV2Ad(
        id = "promo_marquee", badge = "CH 04 • TONIGHT", channelNum = 4,
        headline = "THE MARQUEE W/ MAZEL MOVIETON",
        subline = "Your Simkl Watch Calendar, Live Movie Trailers & Cozy Rewatch Picks!",
        footer = "HOLLYWOOD EVERY EVENING • CH 04", artKey = "host_mazel", artUrl = "",
        bgTopHex = "#581C87", bgBottomHex = "#1A0529", accentHex = "#FDE047", tag = "TONIGHT"
    ),
    RetroGuideV2Ad(
        id = "local_laser_muffler", badge = "BOB'S CLINIC", channelNum = null,
        headline = "DISCOUNT LASER EYE & MUFFLER",
        subline = "20/20 Vision AND a Brand-New Exhaust While You Wait! Free Coffee!",
        footer = "TWO GREAT SERVICES, ONE GARAGE • FREDERICTON", artKey = "laser_muffler", artUrl = "",
        bgTopHex = "#1E3A8A", bgBottomHex = "#0F172A", accentHex = "#38BDF8", tag = "LOCAL 95 AD"
    ),
    RetroGuideV2Ad(
        id = "promo_eclipse", badge = "CH 05 • TOP 10", channelNum = 5,
        headline = "ECLIPSE TOP 10 W/ JAX & ZARA",
        subline = "Hindsight's Hit List | 10 for Mike — Real Bios, Videos & Instant Drops!",
        footer = "TURN IT UP ON CHANNEL 05", artKey = "host_jax", artUrl = "",
        bgTopHex = "#701A75", bgBottomHex = "#1C0524", accentHex = "#F472B6", tag = "LIVE PROMO"
    ),
    RetroGuideV2Ad(
        id = "local_beau_bistro", badge = "CH 99 • BEAU TV", channelNum = 99,
        headline = "BEAU'S GOURMET SQUIRREL TV",
        subline = "Approved by Beauregard the Boston Terrier! Live 4K Birds & Squirrels!",
        footer = "PRESS CH- FROM GUIDE FOR INSTANT BEAU TV", artKey = "beau_bistro", artUrl = "",
        bgTopHex = "#78350F", bgBottomHex = "#291204", accentHex = "#FFAB00", tag = "LOCAL 95 AD"
    ),
    RetroGuideV2Ad(
        id = "promo_ella", badge = "CH 06 • MED 2027", channelNum = 6,
        headline = "DEPARTURE LOUNGE W/ ELLA",
        subline = "Rome, Celebrity Ascent, Santorini & Queer Mediterranean Gems!",
        footer = "GOING PLACES, FABULOUSLY • CH 06", artKey = "host_ella", artUrl = "",
        bgTopHex = "#0F766E", bgBottomHex = "#042F2E", accentHex = "#FDE047", tag = "LIVE PROMO"
    ),
    RetroGuideV2Ad(
        id = "local_robo_wars", badge = "CH 66 • LIVE PPV", channelNum = 66,
        headline = "ROBO WARS '97: GILBERT vs ANNE",
        subline = "Main Floor vs. Upstairs! Dispatch your robot vacuum from your remote!",
        footer = "ZERO DUST BUNNIES SURVIVE • TUNE CH 66", artKey = "robo_wars", artUrl = "",
        bgTopHex = "#0C4A6E", bgBottomHex = "#082F49", accentHex = "#00E5FF", tag = "LOCAL 95 AD"
    ),
    RetroGuideV2Ad(
        id = "promo_finance", badge = "CH 20 • LIVE WIRE", channelNum = 20,
        headline = "CFN FINANCE W/ MICKEY MONEY",
        subline = "TSX, S&P 500, Bank of Canada Rates, Bitcoin & Your Live Portfolio!",
        footer = "24-HOUR FINANCIAL DESK • CH 20", artKey = "host_mickey", artUrl = "",
        bgTopHex = "#064E3B", bgBottomHex = "#021A14", accentHex = "#00E676", tag = "LIVE PROMO"
    ),
    RetroGuideV2Ad(
        id = "local_donuts_taxidermy", badge = "KINGSCLEAR SPA", channelNum = null,
        headline = "DONUTS, TANNING & TAXIDERMY",
        subline = "Get a fresh cruller, a golden glow, and mount a bass — all before noon!",
        footer = "OPEN 24 HOURS • NEXT TO THE GAS BAR", artKey = "donuts_taxidermy", artUrl = "",
        bgTopHex = "#831843", bgBottomHex = "#31081A", accentHex = "#F472B6", tag = "LOCAL 95 AD"
    )
)

/**
 * CH 01: Kingsclear TV Program Guide V2 (Authentic 1995 Prevue Channel).
 * - Top-right Prevue Commercial Video Monitor with full-bleed 1995 illustrated local commercials,
 *   live AI channel host promos, slow Ken Burns motion, VHS tracking flash on cut, and live
 *   DeepSeek-enriched Kingsclear ad copy pulled from CT 111 (`/api/lan/retrotv/guide/ads`).
 * - Authentic 1995 3D beveled SGI/Amiga grid cells, LIVE AI channel badges, real-time show
 *   progress bars, and live scrolling Prevue bottom marquee!
 */
@Composable
fun KingsclearTvGuideView(
    allChannels: List<RetroChannel>,
    deadYoutubeIds: Set<String>,
    onSelectChannel: (RetroChannel) -> Unit,
    shouldHoldFocus: Boolean = true,
    modifier: Modifier = Modifier
) {
    val guideChannels = remember(allChannels) {
        allChannels.filter { it.kind != RetroChannelKind.PREVUE_GUIDE }
    }
    val pageSize = 5
    val totalPages = remember(guideChannels.size) {
        ((guideChannels.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    }

    var pageIndex by remember { mutableIntStateOf(0) }
    var rowInPage by remember { mutableIntStateOf(0) }
    var adIndex by remember { mutableIntStateOf(0) }
    var trackingFlash by remember { mutableStateOf(false) }
    var lastManualInputMs by remember { mutableLongStateOf(0L) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var dateTimeLabel by remember { mutableStateOf("") }
    var halfHourLabels by remember { mutableStateOf(listOf("8:00 PM", "8:30 PM", "9:00 PM", "9:30 PM")) }
    var halfHourProgress by remember { mutableStateOf(0.35f) }

    var liveAds by remember { mutableStateOf(FALLBACK_GUIDE_V2_ADS) }
    var liveTicker by remember {
        mutableStateOf("KINGSCLEAR TV PREVUE GUIDE V2   ◆   CH 02 STORMY WEATHER   ◆   CH 03 KNN NEWS   ◆   CH 04 THE MARQUEE   ◆   CH 05 ECLIPSE TOP 10   ◆   CH 06 DEPARTURE LOUNGE   ◆   SELECT ANY ROW TO TUNE LIVE")
    }

    val focusRequester = remember { FocusRequester() }
    val repo = remember { RetroExtraChannelsRepository() }

    LaunchedEffect(shouldHoldFocus) {
        if (shouldHoldFocus) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    // Fetch live DeepSeek-powered Guide V2 ads & real-time data hooks from CT 111
    LaunchedEffect(Unit) {
        while (true) {
            runCatching { repo.fetchGuideV2Ads() }.getOrNull()?.let { payload ->
                if (payload.ads.isNotEmpty()) liveAds = payload.ads
                if (payload.ticker.isNotBlank()) liveTicker = payload.ticker
            }
            delay(180_000L)
        }
    }

    // Clock + half-hour progress + auto-page (6s) + rotating commercials (7.5s w/ VHS tracking flash)
    LaunchedEffect(totalPages, liveAds.size) {
        val dtFmt = SimpleDateFormat("EEE, MMM d, yyyy   h:mm:ss a", Locale.US)
        val slotFmt = SimpleDateFormat("h:mm a", Locale.US)
        var ticks = 0
        while (true) {
            val t = System.currentTimeMillis()
            nowMs = t
            dateTimeLabel = dtFmt.format(Date(t))
            val cal = Calendar.getInstance().apply {
                timeInMillis = t
                val m = get(Calendar.MINUTE)
                val sec = get(Calendar.SECOND)
                halfHourProgress = (((m % 30) * 60 + sec) / 1800f).coerceIn(0.05f, 0.98f)
                set(Calendar.MINUTE, if (m < 30) 0 else 30)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            halfHourLabels = List(4) { i ->
                val c = (cal.clone() as Calendar).apply { add(Calendar.MINUTE, i * 30) }
                slotFmt.format(c.time)
            }

            if (ticks > 0 && ticks % 6 == 0) {
                if (t - lastManualInputMs >= 12_000L && totalPages > 1) {
                    pageIndex = (pageIndex + 1) % totalPages
                    rowInPage = 0
                }
            }
            if (ticks > 0 && ticks % 8 == 0 && liveAds.isNotEmpty()) {
                trackingFlash = true
                delay(140L)
                adIndex = (adIndex + 1) % liveAds.size
                delay(120L)
                trackingFlash = false
            }
            delay(1000L)
            ticks++
        }
    }

    val kenBurns by rememberInfiniteTransition(label = "guideKenBurns").animateFloat(
        initialValue = 1.00f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(tween(7500, easing = LinearEasing), RepeatMode.Reverse),
        label = "guideKbScale"
    )

    val startIdx = (pageIndex * pageSize).coerceIn(0, (guideChannels.size - 1).coerceAtLeast(0))
    val visibleChannels = guideChannels.drop(startIdx).take(pageSize)
    val clampedRow = rowInPage.coerceIn(0, (visibleChannels.size - 1).coerceAtLeast(0))
    val selectedChannel = visibleChannels.getOrNull(clampedRow) ?: guideChannels.firstOrNull()
    val selectedSlot = remember(selectedChannel?.id, nowMs, deadYoutubeIds) {
        selectedChannel?.takeIf { !it.isFakeChannel }?.let {
            BroadcastClockEngine.resolveNow(it, nowMs, deadYoutubeIds)
        }
    }
    val ad = liveAds[adIndex % liveAds.size.coerceAtLeast(1)]
    val adBgTop = parseHexColor(ad.bgTopHex, Color(0xFF0C2D94))
    val adBgBottom = parseHexColor(ad.bgBottomHex, Color(0xFF061242))
    val adAccent = parseHexColor(ad.accentHex, GuideHighlightYellow)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(GuideBlueTop, GuideBlueGrid, Color(0xFF060E46))))
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        lastManualInputMs = System.currentTimeMillis()
                        if (clampedRow + 1 < visibleChannels.size) {
                            rowInPage = clampedRow + 1
                        } else {
                            pageIndex = (pageIndex + 1) % totalPages
                            rowInPage = 0
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        lastManualInputMs = System.currentTimeMillis()
                        if (clampedRow > 0) {
                            rowInPage = clampedRow - 1
                        } else {
                            pageIndex = (pageIndex - 1 + totalPages) % totalPages
                            val prevCount = guideChannels.drop(pageIndex * pageSize).take(pageSize).size
                            rowInPage = (prevCount - 1).coerceAtLeast(0)
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        selectedChannel?.let(onSelectChannel)
                        true
                    }
                    else -> false
                }
            }
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        // -----------------------------------------------------------------
        // TOP HALF: Kingsclear TV Logo + Synopsis | Date + Illustrated 90s Prevue Video Monitor
        // -----------------------------------------------------------------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.45f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left: Glossy Chrome 1995 Logo + Selected Show Info
            Column(
                modifier = Modifier
                    .weight(0.52f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RetroMiniTvLogo(modifier = Modifier.size(width = 50.dp, height = 40.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "KINGSCLEAR TV",
                                color = Color.White,
                                fontFamily = FontFamily.SansSerif,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.Black,
                                fontSize = 19.sp,
                                letterSpacing = 1.sp
                            )
                            Box(
                                modifier = Modifier
                                    .background(GuideMagentaLine, RoundedCornerShape(3.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "PREVUE V2",
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 8.5.sp
                                )
                            }
                        }
                        Text(
                            text = "24-HOUR MARITIME CABLE GUIDE  •  CH 01",
                            color = Color(0xFFBAE6FD),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp
                        )
                    }
                }

                // Glowing magenta & cyan dual broadcast divider rule
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(GuideMagentaLine, Color(0xFF38BDF8), Color.Transparent)
                            )
                        )
                )

                // Selected Channel / Show Synopsis Card (beveled 1995 box)
                if (selectedChannel != null) {
                    val showTitle = selectedSlot?.clip?.title ?: selectedChannel.name
                    val timeSpan = "${halfHourLabels.firstOrNull().orEmpty()} - ${halfHourLabels.getOrNull(2).orEmpty()}"
                    val isAiLive = selectedChannel.isFakeChannel && selectedChannel.number in listOf(2, 3, 4, 5, 6, 7, 13, 20, 66)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x55040B38))
                            .border(1.dp, GuideBevelLight, RoundedCornerShape(4.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CH ${selectedChannel.number.toString().padStart(2, '0')}  •  ${selectedChannel.callSign}",
                                color = Color(0xFF7DD3FC),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                            if (isAiLive) {
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xFF15803D), RoundedCornerShape(3.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text("● LIVE AI STUDIO", color = Color(0xFFBBF7D0), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 8.5.sp)
                                }
                            }
                        }
                        Text(
                            text = showTitle,
                            color = GuideHighlightYellow,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$timeSpan  •  ${selectedChannel.category.uppercase(Locale.US)}",
                            color = Color(0xFFBFDBFE),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp
                        )
                        Text(
                            text = selectedChannel.tagline,
                            color = Color(0xFFF1F5F9),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            lineHeight = 13.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Right: Live Clock + FULL-COLOR ILLUSTRATED 1995 PREVUE COMMERCIAL MONITOR!
            Column(
                modifier = Modifier
                    .weight(0.48f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "● PREVUE SPOTLIGHT  (${adIndex + 1}/${liveAds.size})",
                        color = GuideHighlightYellow,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 9.5.sp
                    )
                    Text(
                        text = dateTimeLabel,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Brush.verticalGradient(listOf(adBgTop, adBgBottom)))
                        .border(2.dp, adAccent, RoundedCornerShape(5.dp))
                        .clickable {
                            ad.channelNum?.let { targetNum ->
                                guideChannels.firstOrNull { it.number == targetNum }?.let(onSelectChannel)
                            }
                        }
                ) {
                    Crossfade(
                        targetState = ad,
                        animationSpec = tween(320),
                        label = "guideAdArt",
                        modifier = Modifier.fillMaxSize()
                    ) { curAd ->
                        val localRes = localDrawableForAdKey(curAd.artKey)
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (localRes != null) {
                                Image(
                                    painter = painterResource(localRes),
                                    contentDescription = curAd.headline,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = kenBurns
                                            scaleY = kenBurns
                                        }
                                )
                            } else if (curAd.artUrl.isNotBlank()) {
                                AsyncImage(
                                    model = curAd.artUrl,
                                    contentDescription = curAd.headline,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = kenBurns
                                            scaleY = kenBurns
                                        }
                                )
                            }
                            // Cinematic broadcast gradient overlay so commercial typography pops crisply
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0f to Color(0x68000820),
                                            0.38f to Color(0x14000820),
                                            0.62f to Color(0xB8040B28),
                                            1f to Color(0xEE04091E)
                                        )
                                    )
                            )
                            // Subtle 1995 CRT phosphor scanlines over commercial monitor
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                var y = 0f
                                while (y < size.height) {
                                    drawLine(Color(0x18000000), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                    y += 4f
                                }
                            }
                        }
                    }

                    // Top bar badges (Ad Badge + Tag pill)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopStart)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .background(adAccent, RoundedCornerShape(3.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = ad.badge,
                                color = Color(0xFF070C20),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .background(Color(0xCC0A0F2C), RoundedCornerShape(3.dp))
                                .border(1.dp, adAccent.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = ad.tag,
                                color = adAccent,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 8.sp
                            )
                        }
                    }

                    // Bottom 1995 Commercial Lower-Third Copy
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = ad.headline,
                            color = Color.White,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = ad.subline,
                            color = Color(0xFFE2E8F0),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            lineHeight = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = ad.footer,
                            color = adAccent,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 8.8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Brief 1995 VHS tracking noise band on commercial cut
                    if (trackingFlash) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        0.38f to Color(0xAAFFFFFF),
                                        0.48f to Color(0x6638BDF8),
                                        0.56f to Color(0x88E879F9),
                                        1f to Color.Transparent
                                    )
                                )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        // -----------------------------------------------------------------
        // MIDDLE: Authentic 1995 Beveled 3D Teal & Cobalt 5-Channel Page Grid
        // -----------------------------------------------------------------
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.46f)
                .border(1.5.dp, GuideGridBorder)
        ) {
            // Time Slot Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .background(Brush.verticalGradient(listOf(Color(0xFF289CB0), GuideTeal)))
                    .border(1.dp, GuideBevelLight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(0.24f)
                        .fillMaxHeight()
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "CHANNEL",
                        color = GuideHighlightYellow,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )
                }
                halfHourLabels.forEachIndexed { i, slotTime ->
                    Box(
                        modifier = Modifier
                            .weight(0.19f)
                            .fillMaxHeight()
                            .border(0.5.dp, Color(0xFF0E4D5C))
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = if (i == 0) "▶ $slotTime" else slotTime,
                            color = if (i == 0) GuideHighlightYellow else Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            // 5 Channel Rows with smooth upward 5-block slide transition + 3D bevels + live progress bar!
            AnimatedContent(
                targetState = pageIndex,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                transitionSpec = {
                    (slideInVertically(tween(460, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(280)))
                        .togetherWith(
                            slideOutVertically(tween(460, easing = FastOutSlowInEasing)) { -it } + fadeOut(tween(220))
                        )
                },
                label = "guide_block_slide"
            ) { animatedPage ->
                val pageStart = (animatedPage * pageSize).coerceIn(0, (guideChannels.size - 1).coerceAtLeast(0))
                val pageChannels = guideChannels.drop(pageStart).take(pageSize)
                Column(modifier = Modifier.fillMaxSize()) {
                    for (idx in 0 until pageSize) {
                        val ch = pageChannels.getOrNull(idx)
                        val isSelected = animatedPage == pageIndex && idx == clampedRow && ch != null
                        val isLiveAi = ch != null && ch.isFakeChannel && ch.number in listOf(2, 3, 4, 5, 6, 7, 13, 20, 66)
                        val slot = ch?.takeIf { !it.isFakeChannel }?.let {
                            BroadcastClockEngine.resolveNow(it, nowMs, deadYoutubeIds)
                        }
                        val nowTitle = slot?.clip?.title ?: ch?.name.orEmpty()
                        val nextTitle = slot?.nextClip?.title ?: ch?.tagline.orEmpty()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .background(
                                    when {
                                        isSelected -> GuideHighlightYellow
                                        isLiveAi -> Color(0xFF0E3366)
                                        idx % 2 == 0 -> GuideBlueGrid
                                        else -> GuideBlueRowAlt
                                    }
                                )
                                .border(0.5.dp, GuideGridBorder)
                                .clickable(enabled = ch != null) {
                                    ch?.let(onSelectChannel)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Beveled Teal Channel Number & Callsign Column
                            Row(
                                modifier = Modifier
                                    .weight(0.24f)
                                    .fillMaxHeight()
                                    .background(
                                        when {
                                            isSelected -> Color(0xFF2AA2B5)
                                            isLiveAi -> Color(0xFF0F6B7A)
                                            else -> GuideTealDark
                                        }
                                    )
                                    .border(0.5.dp, GuideBevelLight)
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                if (ch != null) {
                                    Text(
                                        text = ch.number.toString().padStart(2, '0'),
                                        color = if (isSelected) GuideHighlightYellow else Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = ch.callSign,
                                        color = if (isSelected) Color.White else Color(0xFFE0F7FA),
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isLiveAi) {
                                        Text("●", color = Color(0xFF4ADE80), fontSize = 9.sp)
                                    }
                                }
                            }

                            // Current Program Block with live ON-NOW progress strip along bottom edge
                            Box(
                                modifier = Modifier
                                    .weight(0.46f)
                                    .fillMaxHeight()
                                    .border(0.5.dp, GuideGridBorder)
                            ) {
                                if (ch != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .fillMaxWidth(halfHourProgress)
                                            .height(2.5.dp)
                                            .background(if (isSelected) Color(0xFF0A1466) else Color(0xFF38BDF8))
                                    )
                                    Text(
                                        text = nowTitle,
                                        color = if (isSelected) Color(0xFF0A0F2C) else Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .padding(horizontal = 8.dp)
                                    )
                                }
                            }

                            // Up Next Block
                            Box(
                                modifier = Modifier
                                    .weight(0.30f)
                                    .fillMaxHeight()
                                    .border(0.5.dp, GuideGridBorder)
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (ch != null) {
                                    Text(
                                        text = nextTitle,
                                        color = if (isSelected) Color(0xFF1E293B) else Color(0xFFC7D2FE),
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        // -----------------------------------------------------------------
        // BOTTOM LIVE PREVUE SCROLLING MARQUEE + PAGE INDICATOR
        // -----------------------------------------------------------------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .background(Brush.horizontalGradient(listOf(GuideTealDark, GuideTeal, GuideTealDark)))
                .border(1.dp, GuideBevelLight)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "PREVUE",
                color = Color(0xFF060E46),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 9.5.sp,
                modifier = Modifier
                    .background(GuideHighlightYellow, RoundedCornerShape(2.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
            Text(
                text = "  $liveTicker   ◆   $liveTicker  ",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                maxLines = 1,
                modifier = Modifier.weight(1f).basicMarquee(iterations = Int.MAX_VALUE)
            )
            Text(
                text = "PG ${pageIndex + 1}/$totalPages • OK=TUNE",
                color = GuideHighlightYellow,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 9.5.sp
            )
        }
    }
}

@Composable
private fun RetroMiniTvLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawLine(Color(0xFFE0E7FF), Offset(w * 0.32f, h * 0.04f), Offset(w * 0.48f, h * 0.24f), strokeWidth = 2.4f)
        drawLine(Color(0xFFE0E7FF), Offset(w * 0.68f, h * 0.04f), Offset(w * 0.52f, h * 0.24f), strokeWidth = 2.4f)
        val boxTop = h * 0.24f
        val boxH = h * 0.72f
        drawRoundRect(
            color = Color(0xFFE2E8F0),
            topLeft = Offset(2f, boxTop),
            size = Size(w - 4f, boxH),
            cornerRadius = CornerRadius(6f, 6f),
            style = Stroke(width = 3f)
        )
        val bars = listOf(
            Color(0xFFC0C0C0), Color(0xFFFFFF00), Color(0xFF00FFFF),
            Color(0xFF00FF00), Color(0xFFFF00FF), Color(0xFFFF0000), Color(0xFF0000FF)
        )
        val innerLeft = 6f
        val innerTop = boxTop + 4f
        val innerW = (w - 12f) / bars.size
        val innerH = boxH - 8f
        bars.forEachIndexed { i, c ->
            drawRect(color = c, topLeft = Offset(innerLeft + i * innerW, innerTop), size = Size(innerW + 0.5f, innerH))
        }
    }
}
