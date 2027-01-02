package com.nuvio.tv.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nuvio.tv.R
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private val Splash2027Cyan = Color(0xFF5EEBFF)
private val Splash2027ElectricCyan = Color(0xFF7BE8FF)
private val Splash2027Violet = Color(0xFFB57BFF)
private val Splash2027Platinum = Color(0xFFEAF4FF)
private val Splash2027PillShape = RoundedCornerShape(999.dp)
private val Splash2027PillBg = Color(0x8A080C16)
private val Splash2027PillBorderBrush = Brush.horizontalGradient(
    colors = listOf(
        Splash2027Cyan.copy(alpha = 0.65f),
        Splash2027Violet.copy(alpha = 0.65f)
    )
)
private val Splash2027LeftHairlineBrush = Brush.horizontalGradient(
    colors = listOf(Color.Transparent, Splash2027Cyan.copy(alpha = 0.45f))
)
private val Splash2027RightHairlineBrush = Brush.horizontalGradient(
    colors = listOf(Splash2027Violet.copy(alpha = 0.45f), Color.Transparent)
)
private val Splash2027MotePalette = arrayOf(
    Splash2027Cyan,
    Splash2027Violet,
    Splash2027Platinum
)

private data class SplashPrismMote(
    val baseX: Float,
    val baseY: Float,
    val radiusDp: Float,
    val swayAmpDp: Float,
    val swayCycles: Int,
    val phase: Float,
    val alpha: Float,
    val colorIndex: Int
)

private val SplashPrismMotes: Array<SplashPrismMote> = run {
    val rnd = Random(2027)
    Array(18) {
        SplashPrismMote(
            baseX = 0.08f + rnd.nextFloat() * 0.84f,
            baseY = rnd.nextFloat(),
            radiusDp = 1.1f + rnd.nextFloat() * 1.9f,
            swayAmpDp = 4f + rnd.nextFloat() * 10f,
            swayCycles = 1 + rnd.nextInt(2),
            phase = rnd.nextFloat() * (2f * PI.toFloat()),
            alpha = 0.14f + rnd.nextFloat() * 0.24f,
            colorIndex = rnd.nextInt(Splash2027MotePalette.size)
        )
    }
}

@Composable
private fun SplashPrismAtmosphereOverlay(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "splashPrism2027")
    val loopProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "prismLoop"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        val twoPi = 2f * PI.toFloat()
        for (i in SplashPrismMotes.indices) {
            val mote = SplashPrismMotes[i]
            val yFrac = (mote.baseY - loopProgress + 1f) % 1f
            // Fade softly near top and bottom edges so motes stay subtle and uncluttered
            val edgeFade = when {
                yFrac < 0.14f -> yFrac / 0.14f
                yFrac > 0.80f -> ((1f - yFrac) / 0.20f).coerceIn(0f, 1f)
                else -> 1f
            }
            val twinkle = 0.68f + 0.32f * sin(loopProgress * twoPi * 2f + mote.phase)
            val alpha = (mote.alpha * edgeFade * twinkle).coerceIn(0f, 0.42f)
            if (alpha <= 0.01f) continue

            val swayPx = sin(loopProgress * twoPi * mote.swayCycles + mote.phase) * mote.swayAmpDp.dp.toPx()
            val x = (mote.baseX * width + swayPx).coerceIn(0f, width)
            val y = yFrac * height
            val r = mote.radiusDp.dp.toPx()
            val color = Splash2027MotePalette[mote.colorIndex]

            drawCircle(
                color = color.copy(alpha = alpha * 0.32f),
                radius = r * 2.5f,
                center = Offset(x, y)
            )
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = r,
                center = Offset(x, y)
            )
        }

        // Subtle zero-allocation specular glint gliding softly across the water reflection band
        val glintX = (-0.10f + loopProgress * 1.20f) * width
        val glintY = height * 0.725f
        val glintFade = sin(loopProgress * PI.toFloat()).coerceIn(0f, 1f)
        if (glintFade > 0.02f) {
            val outerW = width * 0.26f
            val outerH = 14.dp.toPx()
            drawOval(
                color = Splash2027Cyan.copy(alpha = 0.06f * glintFade),
                topLeft = Offset(glintX - outerW * 0.5f, glintY - outerH * 0.5f),
                size = Size(outerW, outerH)
            )
            val innerW = width * 0.11f
            val innerH = 4.dp.toPx()
            drawOval(
                color = Splash2027Platinum.copy(alpha = 0.14f * glintFade),
                topLeft = Offset(glintX - innerW * 0.5f, glintY - innerH * 0.5f),
                size = Size(innerW, innerH)
            )
        }
    }
}

@Composable
private fun Edition2027Badge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 1.dp)
                .background(Splash2027LeftHairlineBrush)
        )

        Row(
            modifier = Modifier
                .padding(horizontal = 14.dp)
                .clip(Splash2027PillShape)
                .background(Splash2027PillBg)
                .border(width = 0.8.dp, brush = Splash2027PillBorderBrush, shape = Splash2027PillShape)
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "HOME CINEMA",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 3.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Splash2027Platinum.copy(alpha = 0.92f)
            )
            Text(
                text = "•",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Splash2027ElectricCyan,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            Text(
                text = "2027",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 3.5.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = Splash2027ElectricCyan
            )
        }

        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 1.dp)
                .background(Splash2027RightHairlineBrush)
        )
    }
}

@Composable
fun StartupSplashScreen(
    profileColorHex: String?,
    profileBackgroundUrl: String?,
    backgroundCacheKey: String? = null,
    skipGradient: Boolean = false,
    brandWordmarkRes: Int? = null,
    holidayThemeEnabled: Boolean = false,
    holidaySeasonMode: HolidaySeasonMode = HolidaySeasonMode.OFF,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "splashKenBurns")
    val bgScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "theatreScale"
    )

    val hasProfileBackground = !profileBackgroundUrl.isNullOrBlank()

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        if (holidayThemeEnabled) {
            val effectiveSeasonMode = if (holidaySeasonMode == HolidaySeasonMode.OFF) {
                HolidaySeasonMode.HOLIDAY
            } else {
                holidaySeasonMode
            }
            val useNewYearEdition = isNewYearSplashPeriod(effectiveSeasonMode)
            val splashRes = if (useNewYearEdition) {
                R.drawable.splash_newyear_nuvio
            } else {
                R.drawable.splash_holiday_nuvio
            }

            // Seasonal Cinema Edition splash: Titanium Lotus + live fireworks (Dec 26–Jan 1) or snow
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = bgScale
                        scaleY = bgScale
                    }
            ) {
                Image(
                    painter = painterResource(splashRes),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }

            HolidayAtmosphereOverlay(
                enabled = true,
                showTopLights = false,
                seasonMode = effectiveSeasonMode,
                fireworksIntensity = if (useNewYearEdition) 1.0f else 0f,
                isSplashMode = true
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = if (useNewYearEdition) {
                        "NEW YEAR CINEMA EDITION"
                    } else {
                        "HOLIDAY CINEMA EDITION"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 4.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color(0xF0FFE3A3)
                )

                Spacer(modifier = Modifier.height(16.dp))

                LoadingIndicator(
                    modifier = Modifier.size(36.dp),
                    color = Color(0xFFFFD873)
                )
            }
        } else if (hasProfileBackground) {
            val imageData: Any = if (profileBackgroundUrl!!.startsWith("file:")) {
                java.io.File(java.net.URI(profileBackgroundUrl))
            } else {
                profileBackgroundUrl
            }
            val request = ImageRequest.Builder(LocalContext.current)
                .data(imageData)
                .crossfade(false)
            if (backgroundCacheKey != null) {
                request.memoryCacheKey(backgroundCacheKey)
                    .diskCacheKey(backgroundCacheKey)
                    .placeholderMemoryCacheKey(backgroundCacheKey)
            }
            AsyncImage(
                model = request.build(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            // Scrim for custom profile backdrops
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0x33000000),
                                Color(0x88000000),
                                Color(0xF206060A)
                            ),
                            radius = 1100f
                        )
                    )
            )

            // Centered brand mark & spinner for custom profile backgrounds
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(260.dp, 110.dp)
                            .background(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0x555EEBFF),
                                        Color(0x33B57BFF),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    BrandWordmark(
                        modifier = Modifier.height(52.dp),
                        contentDescription = stringResource(R.string.cd_nuvio_logo),
                        drawableOverride = brandWordmarkRes
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Edition2027Badge()

                Spacer(modifier = Modifier.height(26.dp))

                LoadingIndicator(
                    modifier = Modifier.size(36.dp),
                    color = Splash2027ElectricCyan
                )
            }
        } else if (!skipGradient) {
            // Default 2027 splash: Obsidian-Prism Titanium Lotus with subtle Ken Burns + prism motes
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = bgScale
                        scaleY = bgScale
                    }
            ) {
                Image(
                    painter = painterResource(R.drawable.splash_2027_nuvio),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }

            SplashPrismAtmosphereOverlay()

            // Elegant bottom-aligned 2027 cinema pill and spinner below lotus water reflections
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Edition2027Badge()

                Spacer(modifier = Modifier.height(16.dp))

                LoadingIndicator(
                    modifier = Modifier.size(36.dp),
                    color = Splash2027ElectricCyan
                )
            }
        }
    }
}
