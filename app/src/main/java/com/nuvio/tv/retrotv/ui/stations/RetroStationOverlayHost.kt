package com.nuvio.tv.retrotv.ui.stations

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.retrotv.model.RetroChannel
import com.nuvio.tv.retrotv.model.RetroStationOverlayMode
import com.nuvio.tv.retrotv.model.RetroTvSettings
import com.nuvio.tv.retrotv.model.ScheduledBroadcastSlot
import com.nuvio.tv.retrotv.schedule.RetroScheduleEngine
import kotlinx.coroutines.delay

/**
 * Authored station-identity overlay host for all 2027 hybrid video + broadcast graphics channels.
 *
 * Each station gets its own distinct color palette, corner bug, tune-in ident card (auto-hides
 * after 4.2 s so full-screen archive video stays clean), and daypart/metadata cues.
 */
@Composable
fun RetroStationOverlayHost(
    channel: RetroChannel,
    slot: ScheduledBroadcastSlot?,
    settings: RetroTvSettings,
    watchAffinityCue: String? = null,
    mallZoneOverrideIndex: Int? = null,
    sitcomThemeOffset: Int = 0,
    modifier: Modifier = Modifier
) {
    if (channel.overlayMode == RetroStationOverlayMode.NONE) return

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showIdent by remember(channel.id) { mutableStateOf(true) }
    var bulletinIndex by remember(channel.id) { mutableIntStateOf(0) }

    LaunchedEffect(channel.id) {
        showIdent = true
        delay(4_400L)
        showIdent = false
    }

    LaunchedEffect(channel.id) {
        while (true) {
            delay(15_000L)
            nowMs = System.currentTimeMillis()
            bulletinIndex++
        }
    }

    val reducedMotion = settings.reducedMotion
    val contentBadge = slot?.clip?.contentType?.name?.replace('_', ' ') ?: "ARCHIVE"
    val attribution = slot?.clip?.attribution?.takeIf { it.isNotBlank() }

    Box(modifier = modifier.fillMaxSize()) {
        when (channel.overlayMode) {
            RetroStationOverlayMode.TIMEWARP -> {
                val plan = remember(nowMs / 60_000L, settings.timewarpYearOverride) {
                    RetroScheduleEngine.resolveTimewarpYear(nowMs, settings.timewarpYearOverride)
                }
                val bulletin = plan.culturalBulletins.getOrNull(
                    if (plan.culturalBulletins.isEmpty()) 0 else bulletinIndex % plan.culturalBulletins.size
                ).orEmpty()

                // Top-left permanent clear simulated archive marker + analog flip year
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 26.dp, top = 22.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xD80A1238))
                        .border(1.5.dp, Color(0xFFE040FB), RoundedCornerShape(4.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xFFFFB300), RoundedCornerShape(3.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = plan.year.toString(),
                            color = Color(0xFF0A0F24),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp
                        )
                    }
                    Column {
                        Text(
                            text = plan.isSimulatedMarker,
                            color = Color(0xFF7CE7FF),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                        Text(
                            text = plan.daypartLabel,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                RetroStationIdentBanner(
                    visible = showIdent,
                    eyebrow = "CH 25 • WARP • ${plan.year}",
                    headline = "TIMEWARP — CABLE FROM ${plan.year}",
                    subline = bulletin.ifBlank { "Archival broadcast from the ${plan.year} time capsule." },
                    footer = attribution ?: contentBadge,
                    primaryColor = Color(0xFF0D1B6E),
                    accentColor = Color(0xFFFFB300),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 28.dp, bottom = 32.dp)
                )
            }

            RetroStationOverlayMode.AFTERSCHOOL_97 -> {
                RetroStationBug(
                    callSign = "AS97",
                    subLabel = "SCHOOL'S OUT • 90s",
                    primaryColor = Color(0xFF3B0764),
                    accentColor = Color(0xFF76FF03),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 26.dp, bottom = 26.dp)
                )
                RetroStationIdentBanner(
                    visible = showIdent,
                    eyebrow = "CH 32 • AFTERSCHOOL '97",
                    headline = "SCHOOL'S OUT CLUBHOUSE",
                    subline = slot?.clip?.title ?: "Animaniacs, Pinky & the Brain, Rugrats, Hey Arnold!, Magic School Bus & YTV",
                    footer = contentBadge,
                    primaryColor = Color(0xFF4C1D95),
                    accentColor = Color(0xFFFF9100),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 26.dp, top = 22.dp)
                )
            }

            RetroStationOverlayMode.TOON9_WARNER -> {
                RetroStationBug(
                    callSign = "TOON9",
                    subLabel = "CLASSIC 90s ANIMATION",
                    primaryColor = Color(0xFF0F265C),
                    accentColor = Color(0xFFFFCA28),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 26.dp, bottom = 26.dp)
                )
            }

            RetroStationOverlayMode.BACKLOT -> {
                RetroStationBug(
                    callSign = "BACKLOT",
                    subLabel = "BEHIND THE TV",
                    primaryColor = Color(0xFF1C1917),
                    accentColor = Color(0xFFF59E0B),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 26.dp, bottom = 26.dp)
                )
                RetroStationIdentBanner(
                    visible = showIdent,
                    eyebrow = "CH 38 • BACKLOT ARCHIVE",
                    headline = attribution ?: "TELEVISION ORAL HISTORY",
                    subline = watchAffinityCue ?: (slot?.clip?.title ?: "Cast interviews, writers & making-of retrospectives"),
                    footer = contentBadge,
                    primaryColor = Color(0xFF292524),
                    accentColor = Color(0xFFF59E0B),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 26.dp, top = 22.dp)
                )
            }

            RetroStationOverlayMode.MIDNIGHT_SOCIETY -> {
                val mood = remember(nowMs / 60_000L) {
                    RetroScheduleEngine.resolveMidnightSocietyMood(nowMs)
                }
                if (mood.isAfterSunset && !reducedMotion) {
                    val inf = rememberInfiniteTransition(label = "campfireGlow")
                    val flicker by inf.animateFloat(
                        initialValue = 0.08f,
                        targetValue = 0.17f,
                        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
                        label = "flicker"
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFFF6D00).copy(alpha = flicker), Color.Transparent),
                                center = Offset(size.width * 0.90f, size.height * 0.92f),
                                radius = size.minDimension * 0.42f
                            )
                        )
                    }
                }
                RetroStationBug(
                    callSign = "NIGHT",
                    subLabel = if (mood.isAfterSunset) "CAMPFIRE HOUR" else "MIDNIGHT SOCIETY",
                    primaryColor = Color(0xFF0A142E),
                    accentColor = if (mood.isAfterSunset) Color(0xFFFF6D00) else Color(0xFF38BDF8),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 26.dp, bottom = 26.dp)
                )
                RetroStationIdentBanner(
                    visible = showIdent,
                    eyebrow = "CH 39 • ${mood.label}",
                    headline = "THE MIDNIGHT SOCIETY",
                    subline = mood.hostIntroLine,
                    footer = attribution ?: contentBadge,
                    primaryColor = Color(0xFF0B132B),
                    accentColor = Color(0xFFFF6D00),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 26.dp, top = 22.dp)
                )
            }

            RetroStationOverlayMode.THE_MALL -> {
                val zone = remember(nowMs / 60_000L, mallZoneOverrideIndex) {
                    RetroScheduleEngine.resolveMallStore(nowMs, mallZoneOverrideIndex)
                }
                // Pastel 1996 Canadian mall wayfinding bug
                RetroStationBug(
                    callSign = "MALL '96",
                    subLabel = "${zone.name.uppercase()} • ${zone.hoursLabel}",
                    primaryColor = Color(0xFF3B1230),
                    accentColor = Color(zone.accentHex),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 26.dp, bottom = 26.dp)
                )
                RetroStationIdentBanner(
                    visible = showIdent,
                    eyebrow = "CH 40 • MAPLEWOOD PLAZA '96 • ${zone.floor.uppercase()}",
                    headline = zone.name.uppercase(),
                    subline = "${zone.tagline} • ${attribution ?: "Retrospective / Archival Footage"}",
                    footer = "AUTO-ROUTED STORE",
                    primaryColor = Color(0xFF4A153B),
                    accentColor = Color(0xFF4DB6AC),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 26.dp, top = 22.dp)
                )
            }

            RetroStationOverlayMode.SICK_DAY -> {
                val block = remember(nowMs / 60_000L, settings.sickDayFamilyMode) {
                    RetroScheduleEngine.resolveSickDayBlock(nowMs, settings.sickDayFamilyMode)
                }
                RetroStationBug(
                    callSign = "SICK DAY",
                    subLabel = if (settings.sickDayFamilyMode) "FAMILY MODE" else "CLASSIC DAYTIME",
                    primaryColor = Color(0xFF0E4D57),
                    accentColor = Color(0xFFFFD54F),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 26.dp, bottom = 26.dp)
                )
                RetroStationIdentBanner(
                    visible = showIdent,
                    eyebrow = "CH 42 • YOU STAYED HOME FROM SCHOOL",
                    headline = block.label.uppercase(),
                    subline = block.description,
                    footer = if (settings.sickDayFamilyMode) "FAMILY SAFE ON" else "CLASSIC TALK",
                    primaryColor = Color(0xFF134E4A),
                    accentColor = Color(0xFFFFCC80),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 26.dp, top = 22.dp)
                )
            }

            RetroStationOverlayMode.SITCOMVERSE -> {
                val theme = remember(nowMs / 60_000L, sitcomThemeOffset) {
                    RetroScheduleEngine.resolveDailySitcomverseTheme(nowMs, sitcomThemeOffset)
                }
                RetroStationBug(
                    callSign = "SITCOMV",
                    subLabel = theme.title.uppercase(),
                    primaryColor = Color(0xFF2E1065),
                    accentColor = Color(theme.accentHex),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 26.dp, bottom = 26.dp)
                )
                RetroStationIdentBanner(
                    visible = showIdent,
                    eyebrow = "CH 43 • SITCOMVERSE • ${if (settings.sitcomverseDiscoveryMode) "DISCOVERY" else "COMFORT"}",
                    headline = theme.title.uppercase(),
                    subline = theme.rationale,
                    footer = watchAffinityCue ?: contentBadge,
                    primaryColor = Color(0xFF3B0764),
                    accentColor = Color(theme.accentHex),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 26.dp, top = 22.dp)
                )
            }

            RetroStationOverlayMode.VIDEO_RENTAL -> {
                RetroStationBug(
                    callSign = "VRENT",
                    subLabel = "BE KIND • REWIND",
                    primaryColor = Color(0xFF1E1B6E),
                    accentColor = Color(0xFFFFEA00),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 26.dp, bottom = 26.dp)
                )
                RetroStationIdentBanner(
                    visible = showIdent,
                    eyebrow = "CH 46 • FRIDAY NIGHT VHS SHELF",
                    headline = "STAFF PICKS & COMING ATTRACTIONS",
                    subline = slot?.clip?.title ?: "Classic 1990s VHS opening previews & movie trailers",
                    footer = contentBadge,
                    primaryColor = Color(0xFF172554),
                    accentColor = Color(0xFFFFEA00),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 26.dp, top = 22.dp)
                )
            }

            RetroStationOverlayMode.BLOOP -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 26.dp, bottom = 26.dp)
                        .width(156.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xD618181B))
                        .border(1.5.dp, Color(0xFFFF5252), RoundedCornerShape(4.dp))
                ) {
                    RetroAnalogColorBarsStrip()
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                        Text(
                            text = "BLOOP! • OOPS",
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "CONTROL ROOM TAPE",
                            color = Color(0xFFFCA5A5),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                    }
                }
            }

            RetroStationOverlayMode.NFB_VAULT -> {
                val isEveningBlock = remember(nowMs / 60_000L) {
                    RetroScheduleEngine.atlanticHour(nowMs) >= 21
                }
                RetroStationBug(
                    callSign = "NFB VAULT",
                    subLabel = if (isEveningBlock && settings.nfbEveningLgbtqBlockEnabled) "CANADIAN ARCHIVE • EVENING" else "CANADIAN FILM CAPSULE",
                    primaryColor = Color(0xFF143622),
                    accentColor = Color(0xFFF5EBD8),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 26.dp, bottom = 26.dp)
                )
                RetroStationIdentBanner(
                    visible = showIdent,
                    eyebrow = "CH 48 • NATIONAL FILM BOARD ARCHIVE",
                    headline = slot?.clip?.title ?: "A Canadian Film Time Capsule",
                    subline = "Attribution: ${attribution ?: "National Film Board of Canada"} • Verified Canadian Collection",
                    footer = slot?.clip?.yearTag ?: "CANADA",
                    primaryColor = Color(0xFF1B3B2B),
                    accentColor = Color(0xFFF3E5AB),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 26.dp, top = 22.dp)
                )
            }

            RetroStationOverlayMode.CHANNEL_ZERO -> {
                val (today, tomorrow) = remember(nowMs / 60_000L, settings.channelZeroIdentityOverride) {
                    RetroScheduleEngine.resolveChannelZero(nowMs, settings.channelZeroIdentityOverride)
                }
                RetroStationBug(
                    callSign = "ZERO • ${today.callSign}",
                    subLabel = today.title.uppercase(),
                    primaryColor = Color(today.colorwayPrimaryHex),
                    accentColor = Color(today.colorwayAccentHex),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 26.dp, bottom = 26.dp)
                )
                RetroStationIdentBanner(
                    visible = showIdent,
                    eyebrow = "CH 93 • CHANNEL ZERO TODAY",
                    headline = today.title.uppercase(),
                    subline = "${today.tagline}  |  Tomorrow's hint: ${tomorrow.title}",
                    footer = today.daypartNote,
                    primaryColor = Color(today.colorwayPrimaryHex),
                    accentColor = Color(today.colorwayAccentHex),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 26.dp, top = 22.dp)
                )
            }

            RetroStationOverlayMode.THE_OTHER_CHANNEL -> {
                val alternatives = remember(channel.clips, nowMs / 60_000L) {
                    RetroScheduleEngine.buildOtherChannelGrid(channel.clips, nowMs)
                }
                RetroStationBug(
                    callSign = "OTHER",
                    subLabel = "ERA-INSPIRED ALT LINEUP",
                    primaryColor = Color(0xFF1F172A),
                    accentColor = Color(0xFFF59E0B),
                    reducedMotion = reducedMotion,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 26.dp, bottom = 26.dp)
                )
                if (showIdent) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 26.dp, top = 22.dp)
                            .width(620.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xEC0F172A))
                            .border(2.dp, Color(0xFFF59E0B), RoundedCornerShape(5.dp))
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "CH 94 • WHAT WERE YOU MISSING?",
                                color = Color(0xFFFDE047),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "ERA-INSPIRED ALTERNATIVE LINEUP",
                                color = Color(0xFF93C5FD),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        alternatives.forEach { alt ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .background(Color(0xFF1E293B), RoundedCornerShape(3.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${alt.eraYear} • ${alt.networkTag}",
                                    color = Color(0xFFF59E0B),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.width(128.dp)
                                )
                                Text(
                                    text = alt.programTitle,
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            RetroStationOverlayMode.NONE -> Unit
        }
    }
}
