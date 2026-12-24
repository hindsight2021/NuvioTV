package com.nuvio.tv.retrotv.ui.fake

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import com.nuvio.tv.retrotv.weather.RetroFinanceRundownTurn
import com.nuvio.tv.retrotv.weather.RetroFinanceSnapshot
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val FinGreen = Color(0xFF00E676)
private val FinGold = Color(0xFFFFD54F)
private val FinRed = Color(0xFFF87171)
private val FinCyan = Color(0xFF38BDF8)

/**
 * CH 20: MONEY 20 — Mickey Money Financial Live!
 * Animated Wall Street / Bay Street studio with Mickey Money (high-energy ex-crypto host),
 * real Market Flex TV intro, live TSX/S&P 500/NASDAQ/CAD-USD, Bitcoin/ETH/SOL desk,
 * Bank of Canada Policy Rate & CPI Inflation, CBC Business News, and Monarch Portfolio!
 */
@Composable
fun FinanceChannelView(
    finance: RetroFinanceSnapshot?,
    isHostSpeaking: Boolean = false,
    getNarrationPositionMs: () -> Long? = { null },
    modifier: Modifier = Modifier
) {
    val data = finance ?: remember { RetroFinanceSnapshot.genericDefault() }
    val latestFin by rememberUpdatedState(data)
    val latestPos by rememberUpdatedState(getNarrationPositionMs)

    val moneyFmt = remember { NumberFormat.getCurrencyInstance(Locale.US).apply { maximumFractionDigits = 0 } }

    var clock by remember { mutableStateOf("") }
    var activeTurn by remember { mutableStateOf<RetroFinanceRundownTurn?>(null) }
    var inIntro by remember { mutableStateOf(false) }
    var fallbackIdx by remember { mutableIntStateOf(0) }

    val slides = listOf("markets", "crypto", "rates", "headlines", "portfolio")

    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("EEE MMM d  •  h:mm:ss a", Locale.US)
        var ticks = 0
        while (true) {
            clock = fmt.format(Date()).uppercase(Locale.US)
            val rd = latestFin.rundown
            val posMs = latestPos()
            if (posMs != null && rd.isNotEmpty()) {
                inIntro = posMs < rd.first().startMs
                activeTurn = rd.firstOrNull { posMs >= it.startMs && posMs < it.endMs }
            } else {
                inIntro = false
                activeTurn = null
                if (ticks > 0 && ticks % 40 == 0) {
                    fallbackIdx = (fallbackIdx + 1) % slides.size
                }
            }
            delay(250L)
            ticks++
        }
    }

    val isActivelySpeaking = isHostSpeaking && !inIntro && (activeTurn != null || data.rundown.isEmpty())
    val activeSlide = activeTurn?.slide?.lowercase(Locale.US)?.takeIf { it in slides } ?: slides[fallbackIdx]
    val caption = activeTurn?.text
        ?: if (inIntro) "MARKET FLEX • MICKEY MONEY FINANCIAL LIVE — BAY ST & WALL ST..."
        else data.hostSegments.firstOrNull() ?: "BOOM! Mickey Money checking TSX, S&P 500, Bitcoin & Bank of Canada rates..."
    val ticker = data.tickerItems.takeIf { it.isNotEmpty() }?.joinToString("   ◆   ")
        ?: "MONEY 20 • MICKEY MONEY FINANCIAL LIVE • TSX • S&P 500 • BITCOIN • BANK OF CANADA"

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF021210))) {
        AnimatedStudioHostStage(
            host = StudioHostId.MICKEY,
            isActivelySpeaking = isActivelySpeaking,
            vignetteBottomColor = Color(0xF002100E),
            getAudioPositionMs = getNarrationPositionMs,
            lipSyncFrames = data.lipSyncFrames,
            lipSyncFps = data.lipSyncFps,
            lipSyncChoreo = data.lipSyncChoreo,
            modifier = Modifier.fillMaxSize()
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Top MONEY 20 Network Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Color(0xF0064E3B), Color(0xE0042F2E), Color(0xCC021210))))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .background(FinGreen, RoundedCornerShape(3.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("MONEY 20", color = Color(0xFF022C22), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                    }
                    Text("MICKEY MONEY FINANCIAL LIVE", color = FinGold, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isActivelySpeaking) "● ON AIR" else "● LIVE WIRE",
                        color = if (isActivelySpeaking) FinGreen else FinGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                    Text(clock, color = FinGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }

            // Right-Side Giant Financial Command Wall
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
                        .background(Color(0xEA031412))
                        .border(2.dp, FinGreen.copy(alpha = 0.88f), RoundedCornerShape(8.dp))
                ) {
                    Row(modifier = Modifier.fillMaxWidth().background(Color(0xFF02201A))) {
                        listOf("markets" to "MARKETS", "crypto" to "CRYPTO", "rates" to "BoC", "headlines" to "NEWS", "portfolio" to "PORTFOLIO").forEach { (key, lbl) ->
                            val sel = activeSlide == key
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(if (sel) FinGreen else Color.Transparent)
                                    .padding(vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (sel) Color(0xFF022C22) else Color(0xFF6EE7B7),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.5.sp
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (activeSlide) {
                            "crypto" -> {
                                val c = data.crypto
                                Text("₿ 24/7 CRYPTO DESK", color = FinGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0x28F59E0B))
                                        .border(1.5.dp, Color(0xFFF59E0B), RoundedCornerShape(6.dp))
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("BITCOIN (BTC)", color = FinGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                        Text("CAD ${moneyFmt.format(c.btcCad)}", color = Color(0xFFCBD5E1), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(moneyFmt.format(c.btcUsd), color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 20.sp)
                                        val up = c.btcChange24h >= 0
                                        Text("${if (up) "▲" else "▼"} ${String.format(Locale.US, "%.2f", abs(c.btcChange24h))}%", color = if (up) FinGreen else FinRed, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CryptoMiniBox("ETHEREUM (ETH)", moneyFmt.format(c.ethUsd), c.ethChange24h, FinCyan, Modifier.weight(1f))
                                    CryptoMiniBox("SOLANA (SOL)", "$${String.format(Locale.US, "%.2f", c.solUsd)}", c.solChange24h, Color(0xFFD8B4FE), Modifier.weight(1f))
                                }
                            }

                            "rates" -> {
                                val m = data.macro
                                Text("🇨🇦 BANK OF CANADA & INFLATION", color = FinGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0x2000E676))
                                            .border(1.5.dp, FinGreen, RoundedCornerShape(6.dp))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("BoC POLICY RATE", color = Color(0xFF6EE7B7), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                        Spacer(Modifier.height(6.dp))
                                        Text(m.policyRatePct?.let { "${String.format(Locale.US, "%.2f", it)}%" } ?: "--", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 32.sp)
                                        Text(m.policyDate.ifBlank { "BANK OF CANADA" }, color = Color(0xFFA7F3D0), fontFamily = FontFamily.Monospace, fontSize = 9.5.sp)
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0x20FACC15))
                                            .border(1.5.dp, FinGold, RoundedCornerShape(6.dp))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("CANADA CPI", color = FinGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                        Spacer(Modifier.height(6.dp))
                                        Text(m.cpiInflationPct?.let { "${String.format(Locale.US, "%.1f", it)}%" } ?: "--", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 32.sp)
                                        Text(m.cpiDate.ifBlank { "ANNUAL YOY" }, color = Color(0xFFFEF08A), fontFamily = FontFamily.Monospace, fontSize = 9.5.sp)
                                    }
                                }
                            }

                            "headlines" -> {
                                Text("📰 CANADIAN BUSINESS & ECONOMY", color = FinGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                data.newsHeadlines.take(3).forEach { h ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(Color(0x55000000))
                                            .border(1.dp, FinGreen.copy(alpha = 0.4f), RoundedCornerShape(5.dp))
                                            .padding(8.dp)
                                    ) {
                                        Text(h.title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(2.dp))
                                        Text(h.summary, color = Color(0xFFA7F3D0), fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }

                            "portfolio" -> {
                                val s = data.summary
                                Text("💼 PERSONAL PORTFOLIO WIRE (MONARCH)", color = FinGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PortfolioKpi("INVESTMENTS", moneyFmt.format(s.totalInvestments), FinGreen, Modifier.weight(1f))
                                    PortfolioKpi("CASH", moneyFmt.format(s.totalCashSavings), FinGold, Modifier.weight(1f))
                                    PortfolioKpi("SAVE ${s.savingsRatePct.toInt()}%", moneyFmt.format(s.ytdSavings), FinCyan, Modifier.weight(1f))
                                }
                                // 30-day growth sparkline
                                val vals = data.chartPoints.map { it.value }
                                if (vals.size >= 2) {
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(Color(0x55000000))
                                            .padding(8.dp)
                                    ) {
                                        val minV = vals.minOrNull() ?: 0.0
                                        val maxV = vals.maxOrNull() ?: 1.0
                                        val span = (maxV - minV).coerceAtLeast(1.0)
                                        val path = Path()
                                        vals.forEachIndexed { idx, v ->
                                            val x = (idx.toFloat() / (vals.size - 1)) * size.width
                                            val y = size.height - (((v - minV) / span).toFloat() * size.height)
                                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                        }
                                        drawPath(path, FinGreen, style = Stroke(3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                    }
                                }
                            }

                            else -> {
                                Text("📈 BAY STREET & WALL STREET LIVE", color = FinGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                val list = data.markets.take(4)
                                Column(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    list.chunked(2).forEach { rowItems ->
                                        Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            rowItems.forEach { m ->
                                                val up = m.changePct >= 0
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color(0x55000000))
                                                        .border(1.dp, (if (up) FinGreen else FinRed).copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                                        .padding(10.dp),
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Text(m.name, color = Color(0xFFA7F3D0), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                                    Text(
                                                        text = m.price?.let {
                                                            if (m.unit == "FX") "$${String.format(Locale.US, "%.4f", it)}"
                                                            else String.format(Locale.US, "%,.1f", it)
                                                        } ?: "--",
                                                        color = Color.White,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Black,
                                                        fontSize = 18.sp
                                                    )
                                                    Text(
                                                        text = "${if (up) "▲" else "▼"} ${String.format(Locale.US, "%.2f", abs(m.changePct))}%",
                                                        color = if (up) FinGreen else FinRed,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Black,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Mickey Money Lower-Third Chyron
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                Box(
                    modifier = Modifier
                        .background(Color(0xFF059669), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "MICKEY MONEY  •  ${activeTurn?.badge ?: "MARKETS LIVE"}",
                        color = FinGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.5.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp, topEnd = 4.dp))
                        .background(Color(0xEB021210))
                        .border(1.5.dp, FinGreen, RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp, topEnd = 4.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "“$caption”",
                        color = Color(0xFFD1FAE5),
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Wall Street & Crypto Ticker
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(Color(0xFF042F2E))
                    .border(1.dp, FinGreen),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(FinGreen)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("MONEY", color = Color(0xFF022C22), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.sp)
                }
                Text(
                    text = "  $ticker   ◆   $ticker  ",
                    color = FinGreen,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f).basicMarquee(iterations = Int.MAX_VALUE)
                )
            }
        }
    }
}

@Composable
private fun CryptoMiniBox(title: String, price: String, chg: Double, accent: Color, modifier: Modifier = Modifier) {
    val up = chg >= 0
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0x55000000))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(10.dp)
    ) {
        Text(title, color = accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.sp)
        Text(price, color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 16.sp)
        Text("${if (up) "▲" else "▼"} ${String.format(Locale.US, "%.1f", abs(chg))}%", color = if (up) FinGreen else FinRed, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
    }
}

@Composable
private fun PortfolioKpi(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0x55000000))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = Color(0xFFA7F3D0), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 9.sp)
        Text(value, color = accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 14.sp)
    }
}
