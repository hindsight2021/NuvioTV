package com.nuvio.tv.retrotv.ui.fake

import android.view.KeyEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.retrotv.model.RetroChannel
import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.retrotv.schedule.BroadcastClockEngine
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val GuideBlueTop = Color(0xFF0A1466)
private val GuideBlueGrid = Color(0xFF0E1D7A)
private val GuideBlueRowAlt = Color(0xFF13258C)
private val GuideTeal = Color(0xFF1E7E8F)
private val GuideTealDark = Color(0xFF165F70)
private val GuideHighlightYellow = Color(0xFFFFE047)
private val GuideMagentaLine = Color(0xFFD946EF)
private val GuideGridBorder = Color(0xFF4B6BD6)

private data class RetroGuideAd(
    val badge: String,
    val headline: String,
    val subline: String,
    val footer: String,
    val bgTop: Color,
    val bgBottom: Color,
    val accent: Color
)

private val KINGSCLEAR_GUIDE_ADS = listOf(
    RetroGuideAd(
        badge = "CH 02 • LIVE",
        headline = "THE WEATHER NETWORK '94",
        subline = "Live Fredericton Radar, Home Sensors & Local on the 8s!",
        footer = "TUNE TO CHANNEL 02 NOW",
        bgTop = Color(0xFF003B8E),
        bgBottom = Color(0xFF00143D),
        accent = Color(0xFFFFD54F)
    ),
    RetroGuideAd(
        badge = "CH 18 • 54 • 55",
        headline = "STAR TREK 24/7 MARATHON",
        subline = "Full Episodes Non-Stop: TNG, Deep Space Nine & Voyager!",
        footer = "ENGAGE WARP FACTOR 9 • FREE ON CABLE",
        bgTop = Color(0xFF1C104A),
        bgBottom = Color(0xFF05081F),
        accent = Color(0xFF38BDF8)
    ),
    RetroGuideAd(
        badge = "CH 13 • LOCAL",
        headline = "KINGSCLEAR & AREA EVENTS",
        subline = "Concerts, Markets, Skating & Weekend Happenings Updated Live!",
        footer = "CABLE 13 COMMUNITY BULLETIN",
        bgTop = Color(0xFF3D0C5E),
        bgBottom = Color(0xFF140729),
        accent = Color(0xFF39FF14)
    ),
    RetroGuideAd(
        badge = "CH 20 • LIVE WIRE",
        headline = "CFN '94 CABLE FINANCE",
        subline = "Investments, Savings Growth & Bay Street Market Commentary!",
        footer = "CHANNEL 20 • 24-HOUR FINANCIAL DESK",
        bgTop = Color(0xFF064E3B),
        bgBottom = Color(0xFF021A14),
        accent = Color(0xFF00E676)
    ),
    RetroGuideAd(
        badge = "CH 90 • FRIDAY NIGHT",
        headline = "BE KIND, PLEASE REWIND!",
        subline = "2 New Releases + 1 Classic VHS for \$5.99 All Weekend Long!",
        footer = "KINGSCLEAR VIDEO & SNACK BAR",
        bgTop = Color(0xFF0C2D94),
        bgBottom = Color(0xFF061242),
        accent = Color(0xFFFFE047)
    ),
    RetroGuideAd(
        badge = "CH 14 • CLASSIC",
        headline = "THE OLD TIME CHANNEL",
        subline = "Little House, Anne of Green Gables, Road to Avonlea & Lassie!",
        footer = "COZY CLASSICS ALL DAY ON CH 14",
        bgTop = Color(0xFF5D2E18),
        bgBottom = Color(0xFF211008),
        accent = Color(0xFFFFB74D)
    ),
    RetroGuideAd(
        badge = "SPECIAL OFFER",
        headline = "SUPER-DELUXE CABLE BOX",
        subline = "Unlock 80+ Channels Including Secret CH 100 & Late-Night UHF!",
        footer = "CALL 555-0194 • KINGSCLEAR CABLEVISION",
        bgTop = Color(0xFF6B0F3A),
        bgBottom = Color(0xFF1F0414),
        accent = Color(0xFFFF4081)
    ),
    RetroGuideAd(
        badge = "HONEST NORM'S",
        headline = "SLIGHTLY-FLOODED USED CARS",
        subline = "1993 Pontiac Sunbird! Only 290,000 km! Smells faintly of the Saint John River!",
        footer = "NO CREDIT? WE'LL TAKE YOUR VCR! • HWY 102",
        bgTop = Color(0xFF7C2D12),
        bgBottom = Color(0xFF270E05),
        accent = Color(0xFFFACC15)
    ),
    RetroGuideAd(
        badge = "1-900-MOOSE-FAX",
        headline = "LIVE MOOSE SIGHTINGS BY FAX!",
        subline = "Get instant thermal-paper alerts whenever a moose looks at Route 102!",
        footer = "ONLY \$4.99/PAGE • ASK YOUR PARENTS FIRST",
        bgTop = Color(0xFF14532D),
        bgBottom = Color(0xFF052E16),
        accent = Color(0xFF4ADE80)
    ),
    RetroGuideAd(
        badge = "BOB'S CLINIC",
        headline = "DISCOUNT LASER EYE & MUFFLER",
        subline = "20/20 Vision AND a Brand-New Exhaust While You Wait! Free Coffee!",
        footer = "TWO GREAT SERVICES, ONE GARAGE • FREDERICTON",
        bgTop = Color(0xFF1E3A8A),
        bgBottom = Color(0xFF0F172A),
        accent = Color(0xFF38BDF8)
    ),
    RetroGuideAd(
        badge = "Y2K READY!",
        headline = "DAMP BASEMENT BUNKER LOANS",
        subline = "Will your VCR survive Jan 1, 2000? Finance canned beans at just 29.9% APR!",
        footer = "FREE AOL 4.0 CD-ROM WITH EVERY BUNKER!",
        bgTop = Color(0xFF4C1D95),
        bgBottom = Color(0xFF1E1B4B),
        accent = Color(0xFFE879F9)
    ),
    RetroGuideAd(
        badge = "BEAU'S BISTRO",
        headline = "GOURMET SQUIRREL WATCHING",
        subline = "Approved by Beauregard the Boston Terrier! 4K Birds & Squirrels on CH 99!",
        footer = "PRESS CH- FROM GUIDE FOR INSTANT BEAU TV",
        bgTop = Color(0xFF78350F),
        bgBottom = Color(0xFF291204),
        accent = Color(0xFFFFAB00)
    ),
    RetroGuideAd(
        badge = "CD-ROM '97",
        headline = "FREDERICTON BRIDGE SIMULATOR",
        subline = "Experience realistic 5 PM rush hour gridlock on 14 floppy disks for Windows 95!",
        footer = "REQUIRES 4MB RAM & IMMENSE PATIENCE",
        bgTop = Color(0xFF0F766E),
        bgBottom = Color(0xFF042F2E),
        accent = Color(0xFF2DD4BF)
    ),
    RetroGuideAd(
        badge = "KINGSCLEAR SPA",
        headline = "DONUTS, TANNING & TAXIDERMY",
        subline = "Get a fresh cruller, a golden glow, and mount a bass — all before noon!",
        footer = "OPEN 24 HOURS • NEXT TO THE GAS BAR",
        bgTop = Color(0xFF831843),
        bgBottom = Color(0xFF31081A),
        accent = Color(0xFFF472B6)
    ),
    RetroGuideAd(
        badge = "ROBO WARS '97",
        headline = "GILBERT vs. ANNE LIVE ON CH 66",
        subline = "Main Floor vs. Upstairs! Dispatch your robot vacuum right from your remote!",
        footer = "ZERO DUST BUNNIES SURVIVE • TUNE CH 66",
        bgTop = Color(0xFF0C4A6E),
        bgBottom = Color(0xFF082F49),
        accent = Color(0xFF00E5FF)
    ),
    RetroGuideAd(
        badge = "MARITIME LUXURY",
        headline = "AUTHENTIC FOG-IN-A-CAN™",
        subline = "Miss Saint John Harbour? Spray 100% pure Atlantic drizzle right in your living room!",
        footer = "3 CANS FOR \$19.95 • FREE DONAIR SAUCE PACKET",
        bgTop = Color(0xFF334155),
        bgBottom = Color(0xFF0F172A),
        accent = Color(0xFF94A3B8)
    )
)

/**
 * CH 01: Authentic 1995 Kingsclear TV Program Guide.
 * - Modeled directly on the classic 1995 cobalt-blue & teal cable guide aesthetic.
 * - Auto-flips through 5-channel blocks every 6 seconds when left alone (no continuous scrolling),
 *   while still allowing full manual D-Pad Up/Down selection, Left/Right page flipping, and OK tune.
 * - Top-right rotating graphic/text 90s cable ads + live date/time.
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
    var lastManualInputMs by remember { mutableLongStateOf(0L) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var dateTimeLabel by remember { mutableStateOf("") }
    var halfHourLabels by remember { mutableStateOf(listOf("8:00 PM", "8:30 PM", "9:00 PM", "9:30 PM")) }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(shouldHoldFocus) {
        if (shouldHoldFocus) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    // Clock + half-hour grid slots + auto-page (every 6s when idle) + rotating ads (every 6.5s)
    LaunchedEffect(totalPages) {
        val dtFmt = SimpleDateFormat("EEE, MMM d, yyyy   h:mm a", Locale.US)
        val slotFmt = SimpleDateFormat("h:mm a", Locale.US)
        var ticks = 0
        while (true) {
            val t = System.currentTimeMillis()
            nowMs = t
            dateTimeLabel = dtFmt.format(Date(t))
            val cal = Calendar.getInstance().apply {
                timeInMillis = t
                val m = get(Calendar.MINUTE)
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
            if (ticks > 0 && ticks % 7 == 0) {
                adIndex = (adIndex + 1) % KINGSCLEAR_GUIDE_ADS.size
            }
            delay(1000L)
            ticks++
        }
    }

    val startIdx = (pageIndex * pageSize).coerceIn(0, (guideChannels.size - 1).coerceAtLeast(0))
    val visibleChannels = guideChannels.drop(startIdx).take(pageSize)
    val clampedRow = rowInPage.coerceIn(0, (visibleChannels.size - 1).coerceAtLeast(0))
    val selectedChannel = visibleChannels.getOrNull(clampedRow) ?: guideChannels.firstOrNull()
    val selectedSlot = remember(selectedChannel?.id, nowMs, deadYoutubeIds) {
        selectedChannel?.takeIf { !it.isFakeChannel }?.let {
            BroadcastClockEngine.resolveNow(it, nowMs, deadYoutubeIds)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(GuideBlueTop, GuideBlueGrid, Color(0xFF081252))))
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
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // -----------------------------------------------------------------
        // TOP HALF: Kingsclear TV Logo + Selected Show Info | Date + Ads Box
        // -----------------------------------------------------------------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.42f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left: Logo + Program Details
            Column(
                modifier = Modifier
                    .weight(0.57f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RetroMiniTvLogo(modifier = Modifier.size(width = 48.dp, height = 38.dp))
                    Column {
                        Text(
                            text = "KINGSCLEAR TV",
                            color = Color.White,
                            fontFamily = FontFamily.SansSerif,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.Black,
                            fontSize = 19.sp,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "PROGRAM GUIDE",
                            color = Color(0xFFE0E7FF),
                            fontFamily = FontFamily.SansSerif,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            letterSpacing = 1.2.sp
                        )
                    }
                }

                // Glowing magenta divider rule from 1995 design guide
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(GuideMagentaLine, Color(0xFF9333EA), Color.Transparent)
                            )
                        )
                )

                // Selected Channel / Show Synopsis
                if (selectedChannel != null) {
                    val showTitle = selectedSlot?.clip?.title ?: selectedChannel.name
                    val timeSpan = "${halfHourLabels.firstOrNull().orEmpty()} - ${halfHourLabels.getOrNull(2).orEmpty()}"
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${selectedChannel.number}   ${selectedChannel.name}",
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = showTitle,
                            color = GuideHighlightYellow,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$timeSpan  •  ${selectedChannel.category.uppercase(Locale.US)}",
                            color = Color(0xFFBFDBFE),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Text(
                            text = selectedChannel.tagline,
                            color = Color(0xFFF1F5F9),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Right: Date/Time + Rotating 1990s Graphic/Text Cable Ads Window
            Column(
                modifier = Modifier
                    .weight(0.43f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = dateTimeLabel,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.End)
                )

                val ad = KINGSCLEAR_GUIDE_ADS[adIndex % KINGSCLEAR_GUIDE_ADS.size]
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Brush.verticalGradient(listOf(ad.bgTop, ad.bgBottom)))
                        .border(2.dp, Color(0xFF93C5FD))
                        .padding(10.dp)
                ) {
                    // Subtle retro color-bar accent strip along top right
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .width(42.dp)
                            .height(5.dp)
                    ) {
                        listOf(
                            Color(0xFFFFFFFF),
                            Color(0xFFFFFF00),
                            Color(0xFF00FFFF),
                            Color(0xFF00FF00),
                            Color(0xFFFF00FF),
                            Color(0xFFFF0000)
                        ).forEach { c ->
                            Box(modifier = Modifier.weight(1f).fillMaxHeight().background(c))
                        }
                    }

                    // Retro 1995 Cable Ad Graphic Canvas (diagonal broadcast stripes + 12-point starburst seal)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        // Subtle retro diagonal accent stripes
                        for (i in -2..6) {
                            val x = i * (w * 0.22f)
                            drawLine(
                                color = ad.accent.copy(alpha = 0.09f),
                                start = Offset(x, 0f),
                                end = Offset(x - h * 0.6f, h),
                                strokeWidth = 14f
                            )
                        }
                        // Glowing 12-point starburst seal in top-right corner
                        val cx = w - 34f
                        val cy = 30f
                        val outerR = 24f
                        val innerR = 14f
                        val starPath = androidx.compose.ui.graphics.Path()
                        for (p in 0 until 24) {
                            val angle = (p * Math.PI / 12.0)
                            val rad = if (p % 2 == 0) outerR else innerR
                            val px = cx + (kotlin.math.cos(angle) * rad).toFloat()
                            val py = cy + (kotlin.math.sin(angle) * rad).toFloat()
                            if (p == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                        }
                        starPath.close()
                        drawPath(starPath, color = ad.accent.copy(alpha = 0.92f))
                        drawCircle(Color(0xFF0A0F2C), radius = 11f, center = Offset(cx, cy))
                    }

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(ad.accent, RoundedCornerShape(2.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = ad.badge,
                                    color = Color.Black,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.sp
                                )
                            }
                            Text(
                                text = "90s",
                                color = ad.accent,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 8.sp,
                                modifier = Modifier.padding(end = 10.dp)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = ad.headline,
                                color = Color.White,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = ad.subline,
                                color = Color(0xFFF1F5F9),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ad.footer,
                                color = ad.accent,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "AD ${adIndex + 1}/${KINGSCLEAR_GUIDE_ADS.size}",
                                color = Color(0xFF94A3B8),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 8.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // -----------------------------------------------------------------
        // MIDDLE: Classic 1995 Teal & Cobalt 5-Channel Page Grid
        // -----------------------------------------------------------------
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.50f)
                .border(1.5.dp, GuideGridBorder)
        ) {
            // Time Slot Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(GuideTeal)
                    .border(1.dp, Color(0xFF67E8F9).copy(alpha = 0.45f)),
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
                        text = "Today",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                }
                halfHourLabels.forEach { slotTime ->
                    Box(
                        modifier = Modifier
                            .weight(0.19f)
                            .fillMaxHeight()
                            .border(0.5.dp, Color(0xFF0E4D5C))
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = slotTime,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            // 5 Channel Rows with smooth upward 5-block slide transition!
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
                    // Teal Channel Number & Callsign Column
                    Row(
                        modifier = Modifier
                            .weight(0.24f)
                            .fillMaxHeight()
                            .background(if (isSelected) Color(0xFF2896A8) else GuideTealDark)
                            .border(0.5.dp, GuideGridBorder)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (ch != null) {
                            Text(
                                text = ch.number.toString().padStart(2, ' '),
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                            Text(
                                text = ch.callSign,
                                color = if (isSelected) GuideHighlightYellow else Color(0xFFE0F7FA),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Current Program Block (2 half-hour slots)
                    Box(
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                            .border(0.5.dp, GuideGridBorder)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (ch != null) {
                            Text(
                                text = nowTitle,
                                color = if (isSelected) Color(0xFF0A0F2C) else Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Up Next Block (remaining 2 half-hour slots)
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
                                fontSize = 11.sp,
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

        Spacer(modifier = Modifier.height(6.dp))

        // -----------------------------------------------------------------
        // BOTTOM TEAL STATUS & NAVIGATION BAR
        // -----------------------------------------------------------------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .background(GuideTeal)
                .border(1.dp, Color(0xFF67E8F9).copy(alpha = 0.5f))
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "▲▼ = Move    ◄ = Guide    ► = TV Controls    SELECT = Tune",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
            Text(
                text = "PAGE ${pageIndex + 1}/$totalPages  •  ♪ THEME",
                color = GuideHighlightYellow,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun RetroMiniTvLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Rabbit ears antenna
        drawLine(
            color = Color(0xFFE0E7FF),
            start = Offset(w * 0.32f, h * 0.04f),
            end = Offset(w * 0.48f, h * 0.24f),
            strokeWidth = 2.4f
        )
        drawLine(
            color = Color(0xFFE0E7FF),
            start = Offset(w * 0.68f, h * 0.04f),
            end = Offset(w * 0.52f, h * 0.24f),
            strokeWidth = 2.4f
        )
        // Outer white CRT shell
        val boxTop = h * 0.24f
        val boxH = h * 0.72f
        drawRoundRect(
            color = Color(0xFFE2E8F0),
            topLeft = Offset(2f, boxTop),
            size = Size(w - 4f, boxH),
            cornerRadius = CornerRadius(6f, 6f),
            style = Stroke(width = 3f)
        )
        // Inner NTSC color bars
        val bars = listOf(
            Color(0xFFC0C0C0),
            Color(0xFFFFFF00),
            Color(0xFF00FFFF),
            Color(0xFF00FF00),
            Color(0xFFFF00FF),
            Color(0xFFFF0000),
            Color(0xFF0000FF)
        )
        val innerLeft = 6f
        val innerTop = boxTop + 4f
        val innerW = (w - 12f) / bars.size
        val innerH = boxH - 8f
        bars.forEachIndexed { i, c ->
            drawRect(
                color = c,
                topLeft = Offset(innerLeft + i * innerW, innerTop),
                size = Size(innerW + 0.5f, innerH)
            )
        }
    }
}
