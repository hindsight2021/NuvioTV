package com.nuvio.tv.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.core.ha.HomeAssistantWeatherService
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val HomeClockPillShape = RoundedCornerShape(14.dp)
private val HomeClockGlassBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0x52121828),
        Color(0x3D090C16)
    )
)
private val HomeClockRimBrush = Brush.horizontalGradient(
    colors = listOf(
        Color(0x475EEBFF),
        Color(0x38B57BFF)
    )
)

@Composable
fun HomeClockWithDate(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var currentTime by remember { mutableStateOf(LocalDateTime.now()) }
    val weatherState by HomeAssistantWeatherService.weatherState.collectAsState()

    // Align clock updates to minute boundaries instead of recomposing every second.
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalDateTime.now()
            val millisIntoMinute = System.currentTimeMillis() % 60_000L
            val delayMs = (60_000L - millisIntoMinute).coerceIn(500L, 60_000L) + 50L
            delay(delayMs)
        }
    }

    // Home Assistant weather refresh loop (brief startup grace so Home/CW get network priority)
    LaunchedEffect(Unit) {
        delay(3_500L)
        while (true) {
            HomeAssistantWeatherService.refresh()
            delay(60_000L)
        }
    }

    val locale = remember { Locale.getDefault() }
    val is24Hour = remember(context) {
        DateFormat.is24HourFormat(context)
    }

    val timeFormatter = remember(is24Hour, locale) {
        DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm", locale)
    }
    val amPmFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("a", locale)
    }
    val dateFormatter = remember(locale) {
        val pattern = DateFormat.getBestDateTimePattern(locale, "EEEEMMMd")
        DateTimeFormatter.ofPattern(pattern, locale)
    }

    val minuteKey = remember(currentTime) {
        (currentTime.year * 1000 + currentTime.dayOfYear) * 1440 + currentTime.hour * 60 + currentTime.minute
    }
    val dayKey = remember(currentTime) {
        currentTime.year * 1000 + currentTime.dayOfYear
    }

    val timeDigits = remember(minuteKey, timeFormatter) {
        currentTime.format(timeFormatter)
    }

    val amPmIndicator = remember(minuteKey, is24Hour, amPmFormatter) {
        if (is24Hour) "" else {
            currentTime.format(amPmFormatter)
                .uppercase()
                .replace(".", "")
                .trim()
        }
    }

    val dateString = remember(dayKey, dateFormatter) {
        currentTime.format(dateFormatter)
    }

    val scandiShadow = remember {
        Shadow(
            color = Color(0x99000000),
            offset = Offset(0f, 1f),
            blurRadius = 4f
        )
    }

    Column(
        modifier = modifier
            .background(
                brush = HomeClockGlassBrush,
                shape = HomeClockPillShape
            )
            .border(
                width = 0.75.dp,
                brush = HomeClockRimBrush,
                shape = HomeClockPillShape
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Line 1: Time • Outdoor Weather
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            Text(
                text = timeDigits,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    fontFeatureSettings = "tnum",
                    shadow = scandiShadow
                ),
                color = Color(0xFFF7FAFF)
            )

            if (amPmIndicator.isNotBlank()) {
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = amPmIndicator,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = 0.5.sp,
                        shadow = scandiShadow
                    ),
                    color = Color(0xB3FFFFFF)
                )
            }

            if (weatherState.isAvailable && (weatherState.outdoorTemp.isNotBlank() || weatherState.condition.isNotBlank())) {
                Text(
                    text = "  •  ",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 10.sp,
                        shadow = scandiShadow
                    ),
                    color = Color(0x40FFFFFF)
                )

                if (weatherState.conditionIcon.isNotBlank()) {
                    Text(
                        text = weatherState.conditionIcon,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(end = 3.dp)
                    )
                }

                if (weatherState.outdoorTemp.isNotBlank()) {
                    Text(
                        text = weatherState.outdoorTemp,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal,
                            shadow = scandiShadow
                        ),
                        color = Color(0xFFEEEEF0)
                    )
                }

                if (weatherState.condition.isNotBlank()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = weatherState.condition,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Light,
                            shadow = scandiShadow
                        ),
                        color = Color(0xB3FFFFFF)
                    )
                }
            }
        }

        // Line 2: Date • Indoor Climate
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            Text(
                text = dateString,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.2.sp,
                    shadow = scandiShadow
                ),
                color = Color(0x99FFFFFF)
            )

            if (weatherState.isAvailable && weatherState.indoorTemp.isNotBlank()) {
                Text(
                    text = "  •  ",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 10.sp,
                        shadow = scandiShadow
                    ),
                    color = Color(0x40FFFFFF)
                )

                Text(
                    text = "🏠",
                    fontSize = 10.sp,
                    modifier = Modifier.padding(end = 3.dp)
                )

                Text(
                    text = weatherState.indoorTemp,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.2.sp,
                        shadow = scandiShadow
                    ),
                    color = Color(0xFF81D4FA)
                )
            }
        }
    }
}
