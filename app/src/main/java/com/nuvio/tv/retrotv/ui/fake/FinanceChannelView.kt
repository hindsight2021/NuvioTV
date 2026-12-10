package com.nuvio.tv.retrotv.ui.fake

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.retrotv.weather.RetroFinanceSnapshot
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

private val FinBgTop = Color(0xFF04262E)
private val FinBgMid = Color(0xFF073E3A)
private val FinBgBot = Color(0xFF021619)
private val FinGreen = Color(0xFF00FF87)
private val FinGold = Color(0xFFFFD54F)
private val FinCyan = Color(0xFF00E5FF)
private val FinRed = Color(0xFFFF5252)
private val FinCardBg = Color(0xCC031A1F)
private val FinBorder = Color(0xFF00E5B4)

/**
 * CH 20: 1990s Cable Financial Network (CFN '94) — Fully Animated Portfolio & Savings Broadcast
 * with live Bay Street AI Anchor Desk, VU meter, classical music interlude, and glowing CRT chart.
 */
@Composable
fun FinanceChannelView(
    finance: RetroFinanceSnapshot?,
    isHostSpeaking: Boolean = false,
    modifier: Modifier = Modifier
) {
    val data = finance ?: remember { RetroFinanceSnapshot.genericDefault() }
    val moneyFmt = remember {
        NumberFormat.getCurrencyInstance(Locale.US).apply { maximumFractionDigits = 0 }
    }
    var rightSlide by remember { mutableIntStateOf(0) }
    var segIdx by remember(data.hostSegments.size) { mutableIntStateOf(0) }
    var tickerIdx by remember { mutableIntStateOf(0) }
    var chartReveal by remember { mutableFloatStateOf(0f) }
    var pulseTick by remember { mutableIntStateOf(0) }
    var clock by remember { mutableStateOf("") }

    LaunchedEffect(data.hostSegments.size) {
        val fmt = SimpleDateFormat("EEE MMM d  h:mm:ss a", Locale.US)
        var sec = 0
        while (true) {
            clock = fmt.format(Date()).uppercase(Locale.US)
            if (sec > 0 && sec % 9 == 0) rightSlide = (rightSlide + 1) % 2
            if (sec > 0 && sec % 8 == 0 && data.hostSegments.isNotEmpty()) {
                segIdx = (segIdx + 1) % data.hostSegments.size
            }
            if (sec > 0 && sec % 5 == 0 && data.tickerItems.isNotEmpty()) {
                tickerIdx = (tickerIdx + 1) % data.tickerItems.size
            }
            delay(1000L)
            sec++
        }
    }

    // Smooth animated chart draw-in + pulsing live dot (~20fps)
    LaunchedEffect(data.live) {
        chartReveal = 0f
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last == 0L || now - last >= 50_000_000L) {
                    last = now
                    pulseTick = (pulseTick + 1) and 0x7FFFFFFF
                    if (chartReveal < 1f) {
                        chartReveal = (chartReveal + 0.045f).coerceAtMost(1f)
                    }
                }
            }
        }
    }

    val sum = data.summary
    val isPositive = sum.growthDelta >= 0.0

    Column(
        modifier = modifier.background(Brush.verticalGradient(listOf(FinBgTop, FinBgMid, FinBgBot)))
    ) {
        // 1990s CNBC / ROBtv Broadcast Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(Brush.horizontalGradient(listOf(Color(0xFF063B2B), Color(0xFF0A5740), Color(0xFF063B2B))))
                .border(1.5.dp, FinGold)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Custom 1997 ROBTv / CFN Bull-Market Vector Logo
                Canvas(modifier = Modifier.size(30.dp)) {
                    val w = size.width
                    val h = size.height
                    drawRect(Color(0xFF021A14), size = size)
                    drawRect(FinGold, size = size, style = Stroke(2f))
                    val p = Path().apply {
                        moveTo(w * 0.14f, h * 0.76f)
                        lineTo(w * 0.38f, h * 0.56f)
                        lineTo(w * 0.56f, h * 0.66f)
                        lineTo(w * 0.86f, h * 0.22f)
                    }
                    drawPath(p, color = FinGreen, style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawCircle(FinGold, radius = 3f, center = Offset(w * 0.86f, h * 0.22f))
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFFE57F), Color(0xFFD49B00))))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "CFN '97 • BAY STREET",
                        color = Color(0xFF031711),
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (data.live) Color(0xFF00695C) else Color(0xFF37474F))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (pulseTick % 14 < 9) FinGreen else FinGreen.copy(alpha = 0.3f))
                    )
                    Text(
                        text = if (data.live) "LIVE MONARCH" else "1994 WIRE",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                }

                Text(
                    text = data.sourceLabel,
                    color = Color(0xFFB2DFDB),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }

            Text(
                text = clock,
                color = FinGold,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }

        // Top KPI Ribbon (Investments | Cash & Savings | YTD Savings | Savings Rate)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xAA02100C))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FinKpiCard("INVESTMENTS", moneyFmt.format(sum.totalInvestments), FinGreen, Modifier.weight(1f))
            FinKpiCard("CASH & SAVINGS", moneyFmt.format(sum.totalCashSavings), FinCyan, Modifier.weight(1f))
            FinKpiCard("YTD SAVINGS", "+${moneyFmt.format(sum.ytdSavings)}", FinGold, Modifier.weight(1f))
            FinKpiCard(
                "SAVINGS RATE",
                String.format(Locale.US, "%.1f%%", sum.savingsRatePct),
                if (sum.savingsRatePct >= 15.0) FinGreen else FinGold,
                Modifier.weight(1f)
            )
        }

        // Main Split Studio: Left Animated Growth Chart + Right Account Breakdown / Cashflow
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LEFT: Animated Glowing CRT Portfolio Growth Chart
            Column(
                modifier = Modifier
                    .weight(1.3f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(FinCardBg)
                    .border(1.5.dp, FinBorder.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "INVESTMENT & SAVINGS GROWTH",
                        color = FinGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%s %s (%.1f%%)",
                            if (isPositive) "▲" else "▼",
                            moneyFmt.format(kotlin.math.abs(sum.growthDelta)),
                            sum.growthPct
                        ),
                        color = if (isPositive) FinGreen else FinRed,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                }

                // Animated CRT Vector Line & Area Chart
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    val pts = data.chartPoints
                    if (pts.size < 2) return@Canvas
                    val w = size.width
                    val h = size.height
                    val minV = pts.minOf { it.value } * 0.985
                    val maxV = pts.maxOf { it.value } * 1.015
                    val span = (maxV - minV).coerceAtLeast(1.0)

                    // CRT Horizontal & Vertical Gridlines
                    for (g in 0..4) {
                        val gy = h * g / 4f
                        drawLine(Color(0x2800E676), Offset(0f, gy), Offset(w, gy), 1f)
                    }
                    for (g in 0 until pts.size) {
                        val gx = w * g / (pts.size - 1).toFloat()
                        drawLine(Color(0x1800E676), Offset(gx, 0f), Offset(gx, h), 1f)
                    }

                    val visibleCount = ((pts.size - 1) * chartReveal).toInt().coerceIn(1, pts.size - 1)
                    val linePath = Path()
                    val fillPath = Path()

                    var lastX = 0f
                    var lastY = h
                    for (i in 0..visibleCount) {
                        val x = w * i / (pts.size - 1).toFloat()
                        val norm = ((pts[i].value - minV) / span).toFloat().coerceIn(0f, 1f)
                        val y = h - norm * h
                        if (i == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, h)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                        lastX = x
                        lastY = y
                    }
                    fillPath.lineTo(lastX, h)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(FinGreen.copy(alpha = 0.36f), Color.Transparent),
                            startY = 0f,
                            endY = h
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = FinGreen,
                        style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Pulsing glowing live marker at tip of chart
                    val pulseR = if (pulseTick % 16 < 8) 7f else 10f
                    drawCircle(FinGreen.copy(alpha = 0.35f), pulseR, Offset(lastX, lastY))
                    drawCircle(FinGold, 4.5f, Offset(lastX, lastY))
                }

                // X-Axis Labels
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val pts = data.chartPoints
                    listOfNotNull(pts.firstOrNull(), pts.getOrNull(pts.size / 2), pts.lastOrNull()).forEach { p ->
                        Text(
                            text = p.label,
                            color = Color(0xFF80CBC4),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // RIGHT: Rotating Holdings Breakdown & Cashflow Overview
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(FinCardBg)
                    .border(1.5.dp, FinBorder.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                if (rightSlide == 0) {
                    Text(
                        text = "TOP ACCOUNTS & HOLDINGS",
                        color = FinGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        data.accounts.take(6).forEach { acc ->
                            val barColor = if (acc.bucket == "INVEST") FinGreen else FinCyan
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = acc.name.uppercase(Locale.US),
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = moneyFmt.format(acc.balance),
                                        color = barColor,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color(0x28FFFFFF))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth((acc.sharePct.toFloat() / 100f).coerceIn(0.04f, 1f))
                                            .background(barColor)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "TOTAL ASSETS: ${moneyFmt.format(sum.totalAssets)} ${data.currency}",
                        color = FinGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                } else {
                    Text(
                        text = "YTD CASHFLOW & WEALTH",
                        color = FinGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CashflowRow("TOTAL ASSETS", moneyFmt.format(sum.totalAssets), FinGreen)
                        CashflowRow("INVESTMENTS", moneyFmt.format(sum.totalInvestments), FinGreen)
                        CashflowRow("LIQUID CASH", moneyFmt.format(sum.totalCashSavings), FinCyan)
                        CashflowRow("YTD INCOME", moneyFmt.format(sum.ytdIncome), Color.White)
                        CashflowRow("YTD SAVINGS", "+${moneyFmt.format(sum.ytdSavings)}", FinGold)
                        CashflowRow("SAVINGS RATE", String.format(Locale.US, "%.1f%%", sum.savingsRatePct), FinGreen)
                    }
                    // Live CFN '94 Anchor Desk Strip with VU meter & commentary
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x99021216))
                            .border(1.dp, if (isHostSpeaking) FinGold else FinBorder.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${data.hostName.uppercase(Locale.US)}  •  ${if (isHostSpeaking) "ON AIR" else "CFN DESK"}",
                                color = if (isHostSpeaking) FinGold else FinCyan,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.sp,
                                maxLines = 1
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.Bottom,
                                modifier = Modifier.height(14.dp)
                            ) {
                                for (b in 0 until 5) {
                                    val lv = if (isHostSpeaking) {
                                        0.25f + 0.75f * abs(sin((pulseTick * 0.4f) + b * 1.1f))
                                    } else {
                                        0.18f + 0.18f * abs(sin((pulseTick * 0.12f) + b * 0.7f))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .fillMaxHeight(lv)
                                            .background(if (lv > 0.75f) FinGold else FinGreen)
                                    )
                                }
                            }
                        }
                        val caption = data.hostSegments.getOrNull(segIdx)
                            ?: "Live CFN '94 portfolio telemetry and savings growth monitor."
                        Text(
                            text = "“$caption”",
                            color = Color(0xFFE0F7FA),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            lineHeight = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Bottom 1990s Glowing Wall Street Ticker Tape + Classical Music Credit
        val ticker = data.tickerItems.getOrNull(tickerIdx) ?: "CFN '94 MARKET WIRE • LIVE PORTFOLIO TRACKER"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .background(Color(0xFF020E12))
                .border(1.dp, FinGreen.copy(alpha = 0.75f))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "TICKER",
                color = Color(0xFF031711),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 10.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(FinGreen)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text(
                text = ticker,
                color = FinGreen,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!data.musicTitle.isNullOrBlank()) {
                Text(
                    text = "♪ ${data.musicTitle}",
                    color = FinGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x55004D40))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun FinKpiCard(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xAA06261D))
            .border(1.dp, FinBorder.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = Color(0xFF80CBC4),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp
        )
        Text(
            text = value,
            color = valueColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            fontSize = 15.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun CashflowRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0x55004D40))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFFB2DFDB), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        Text(value, color = valueColor, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 13.sp)
    }
}
