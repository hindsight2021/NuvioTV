package com.nuvio.tv.retrotv.ui.fake

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private data class PirateSegment(
    val tag: String,
    val title: String,
    val body: String,
    val hotline: String,
    val accent: Color
)

private val PIRATE_SEGMENTS = listOf(
    PirateSegment(
        tag = "PIRATE INTERCEPT #01",
        title = "BEAUREGARD'S SQUIRREL CARTEL EXPOSED",
        body = "Sources in Kingsclear confirm one local Boston Terrier has been trading gourmet kibble for 4K squirrel footage on Channel 99. Authorities say he is 'too cute to prosecute.'",
        hotline = "TIP LINE: 1-900-GOOD-BOY (NO CATS ALLOWED)",
        accent = Color(0xFFFFD54F)
    ),
    PirateSegment(
        tag = "LATE NIGHT INFOMERCIAL",
        title = "GILBERT vs. ANNE: FLOOR WARS '97",
        body = "DOWNSTAIRS: Gilbert of Avonclean. UPSTAIRS: Anne Of Clean Gables. Two robot vacuums enter, zero dust bunnies leave! Pay-Per-View Sunday at 9 PM (or press OK on CH 66).",
        hotline = "CALL 1-800-MOP-RAGE • SPONSORED BY SHADY PINES",
        accent = Color(0xFF00E5FF)
    ),
    PirateSegment(
        tag = "CONFIDENTIAL HOTLINE",
        title = "1-900-SWTPNT • GREY SWEATPANTS WEATHER",
        body = "Scientifically proven: autumn temperatures drop 4°C faster whenever handsome men wear heather-grey joggers in Fredericton. Consult CH 37 & CH 89 immediately.",
        hotline = "ONLY \$9.99/MIN • MUST BE 18+ OR OWN A VCR",
        accent = Color(0xFFFF4081)
    ),
    PirateSegment(
        tag = "BREAKING CONSPIRACY",
        title = "THE COSTCO FREDERICTON GAS CARTEL",
        body = "Why is regular unleaded always 4 cents cheaper right AFTER you fill up? KNN's Graham MacAllister investigates live from the pump lane with a 1994 camcorder.",
        hotline = "PRESS OK TO CYCLE SECRET TRANSMISSION",
        accent = Color(0xFF39FF14)
    ),
    PirateSegment(
        tag = "FORBIDDEN ARCHIVE",
        title = "CHER'S SECRET 1998 MONCTON COLISEUM REHEARSAL",
        body = "Rumour has it Cher once demanded 400 pounds of glitter, a battleship, and two Donairs before singing 'Believe' in New Brunswick. Do you believe in life after cable?",
        hotline = "TUNE CH 64 FOR UNFILTERED CHER ENERGY",
        accent = Color(0xFFE040FB)
    ),
    PirateSegment(
        tag = "Y2K SURVIVAL BRIEF",
        title = "HONEST NORM'S SLIGHTLY-FLOODED BUNKER EMPORIUM",
        body = "Worried your 1994 VCR will forget how to blink 12:00 on Jan 1, 2000? Finance a damp basement bunker today at just 29.9% APR! Free dial-up AOL CD-ROM included!",
        hotline = "NO CREDIT? NO PROBLEM! CALL 555-0199",
        accent = Color(0xFFFF9100)
    )
)

@Composable
fun HiddenChannel100View(
    shouldHoldFocus: Boolean = true,
    modifier: Modifier = Modifier
) {
    var segIdx by remember { mutableIntStateOf(0) }
    var glitchTick by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(shouldHoldFocus) {
        if (shouldHoldFocus) runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(Unit) {
        var ticks = 0
        while (true) {
            glitchTick++
            if (ticks > 0 && ticks % 10 == 0) {
                segIdx = (segIdx + 1) % PIRATE_SEGMENTS.size
            }
            delay(1000L)
            ticks++
        }
    }

    val seg = PIRATE_SEGMENTS[segIdx % PIRATE_SEGMENTS.size]

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1A002B), Color(0xFF090014), Color(0xFF000000))))
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        segIdx = (segIdx + 1) % PIRATE_SEGMENTS.size
                        true
                    }
                    else -> false
                }
            }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Pirate UHF Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF2D004D), RoundedCornerShape(4.dp))
                .border(2.dp, seg.accent, RoundedCornerShape(4.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "CH 100 • THE KINGSCLEAR UNDERGROUND",
                    color = seg.accent,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    fontSize = 16.sp
                )
                Text(
                    text = "UNAUTHORIZED LATE-NIGHT PIRATE UHF SIGNAL  •  YOU FOUND THE SECRET CHANNEL!",
                    color = Color(0xFFE9D5FF),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp
                )
            }
            Text(
                text = if (glitchTick % 2 == 0) "● PIRATE LOCK" else "○ SIGNAL 99%",
                color = Color(0xFF39FF14),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp
            )
        }

        // Main Parody Broadcast Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color(0xFF140024), RoundedCornerShape(6.dp))
                .border(2.dp, seg.accent.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = " ${seg.tag} ",
                color = Color(0xFF090014),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
                modifier = Modifier
                    .background(seg.accent, RoundedCornerShape(2.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text(
                text = seg.title,
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 22.sp,
                lineHeight = 26.sp
            )
            Text(
                text = seg.body,
                color = Color(0xFFF3E8FF),
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "★ ${seg.hotline}",
                color = seg.accent,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp
            )
            Text(
                text = "PRESS [OK] FOR NEXT SECRET TRANSMISSION (${segIdx + 1}/${PIRATE_SEGMENTS.size})  •  CH+/- TO RETURN TO NORMAL CABLE",
                color = Color(0xFF94A3B8),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
        }

        // Bottom Pirate Ticker
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(seg.accent)
                .padding(vertical = 4.dp, horizontal = 8.dp)
        ) {
            Text(
                text = "★ SECRET CHANNEL 100 UNLOCKED ★ BEAUREGARD APPROVED ★ GILBERT & ANNE WATCHING ★ BE KIND, PLEASE REWIND ★ KINGSCLEAR PIRATE CABLEVISION 1997 ★",
                color = Color(0xFF090014),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
                maxLines = 1,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
            )
        }
    }
}
