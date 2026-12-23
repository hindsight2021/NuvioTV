package com.nuvio.tv.ui.screens.player

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nuvio.tv.core.ai.PauseSlideImage
import com.nuvio.tv.core.ai.PauseTriviaFact
import com.nuvio.tv.core.ai.TriviaCategory
import com.nuvio.tv.ui.util.localizeEpisodeTitle
import kotlinx.coroutines.delay
import java.util.Date

private const val SLIDE_INTERVAL_MS = 14_000L
private const val FACT_DWELL_MS = 12_500
private const val KEN_BURNS_TARGET_SCALE = 1.08f

/**
 * Full-screen cinematic pause showcase displayed after 1 minute of paused playback.
 *
 * Features a slow Ken Burns slideshow blending AI-generated artwork with TMDB stills,
 * spoiler-free show & actor trivia cards ("Did You Know?", "Fun Fact", "Hilarious",
 * "Actor Spotlight", "Seriously Good"), and effortless single-press playback resume.
 */
@Composable
fun PauseTriviaSlideshowOverlay(
    visible: Boolean,
    title: String,
    logo: String?,
    episodeTitle: String?,
    season: Int?,
    episode: Int?,
    currentPositionMs: Long,
    durationMs: Long,
    facts: List<PauseTriviaFact>,
    slides: List<PauseSlideImage>,
    activeFactIndex: Int,
    isGeneratingArt: Boolean,
    showClock: Boolean,
    easterEggsEnabled: Boolean = true,
    onAdvanceFact: () -> Unit,
    onResume: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(900)),
        exit = fadeOut(animationSpec = tween(250)),
        modifier = modifier.fillMaxSize()
    ) {
        var slideIndex by remember(slides.map { it.id }) { mutableIntStateOf(0) }

        LaunchedEffect(visible, slides.size) {
            if (!visible || slides.size <= 1) return@LaunchedEffect
            while (true) {
                delay(SLIDE_INTERVAL_MS)
                slideIndex = (slideIndex + 1) % slides.size
            }
        }

        // Gently follow manual browsing if user flips through trivia cards and multiple slides exist.
        LaunchedEffect(activeFactIndex, slides.size) {
            if (slides.size > 1 && activeFactIndex > 0) {
                slideIndex = activeFactIndex % slides.size
            }
        }

        val currentSlide = slides.getOrNull(slideIndex.coerceIn(0, (slides.size - 1).coerceAtLeast(0)))

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF05060B))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onResume
                )
        ) {
            // Layer 1: Slow Ken Burns crossfading slideshow (AI scenes + TMDB backdrops)
            SlideshowBackdrop(currentSlide = currentSlide)

            // Layer 2: Multi-stop cinematic vignette scrims for crisp 10-foot legibility
            CinematicVignetteScrims()

            // Layer 3: Foreground metadata, trivia showcase card, and couch hint
            Box(modifier = Modifier.fillMaxSize()) {
                TopHeaderBar(
                    title = title,
                    logo = logo,
                    episodeTitle = episodeTitle,
                    season = season,
                    episode = episode,
                    currentPositionMs = currentPositionMs,
                    durationMs = durationMs,
                    currentSlide = currentSlide,
                    slideIndex = slideIndex,
                    totalSlides = slides.size,
                    isGeneratingArt = isGeneratingArt,
                    showClock = showClock,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(horizontal = 56.dp, vertical = 40.dp)
                )

                if (facts.isNotEmpty()) {
                    TriviaShowcaseCard(
                        facts = facts,
                        activeFactIndex = activeFactIndex,
                        onAdvanceFact = onAdvanceFact,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 56.dp, bottom = 46.dp, end = 56.dp)
                            .widthIn(max = 700.dp)
                    )
                }

                CouchHintPill(
                    canBrowse = facts.size > 1,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 56.dp, bottom = 48.dp)
                )
            }

            // Layer 4: Playful, non-disruptive 5-minute pause easter eggs (Boston Terrier, GoT, Pride, History)
            PauseEasterEggOverlay(
                visible = visible,
                enabled = easterEggsEnabled,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun SlideshowBackdrop(currentSlide: PauseSlideImage?) {
    if (currentSlide == null) {
        AtmosphericGradientBackdrop()
        return
    }

    AnimatedContent(
        targetState = currentSlide,
        transitionSpec = {
            fadeIn(animationSpec = tween(1800)) togetherWith fadeOut(animationSpec = tween(1800))
        },
        contentKey = { it.id },
        label = "pauseSlideCrossfade",
        modifier = Modifier.fillMaxSize()
    ) { slide ->
        KenBurnsSlide(slide = slide)
    }
}

@Composable
private fun KenBurnsSlide(slide: PauseSlideImage) {
    val transition = rememberInfiniteTransition(label = "kenBurns-${slide.id}")
    val scale by transition.animateFloat(
        initialValue = 1.00f,
        targetValue = KEN_BURNS_TARGET_SCALE,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "kenBurnsScale"
    )
    val driftX by transition.animateFloat(
        initialValue = -0.012f,
        targetValue = 0.012f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 26_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "kenBurnsDriftX"
    )
    val driftY by transition.animateFloat(
        initialValue = 0.010f,
        targetValue = -0.010f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 30_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "kenBurnsDriftY"
    )

    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(slide.model)
            .crossfade(true)
            .build(),
        contentDescription = slide.caption ?: "Paused scene artwork",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = size.width * driftX
                translationY = size.height * driftY
            }
    )
}

@Composable
private fun AtmosphericGradientBackdrop() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1D2746),
                            Color(0xFF0E1326),
                            Color(0xFF05060B)
                        ),
                        center = Offset(size.width * 0.38f, size.height * 0.28f),
                        radius = size.maxDimension * 0.95f
                    )
                )
            }
    )
}

@Composable
private fun CinematicVignetteScrims() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                // Soft top scrim for logo and clock
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.62f),
                            Color.Black.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.34f
                    )
                )
                // Deep bottom-left radial spotlight scrim behind the trivia card
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.84f),
                            Color.Black.copy(alpha = 0.42f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.96f),
                        radius = size.maxDimension * 0.78f
                    )
                )
                // Gentle bottom floor scrim
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.52f)
                        ),
                        startY = size.height * 0.68f,
                        endY = size.height
                    )
                )
            }
    )
}

@Composable
private fun TopHeaderBar(
    title: String,
    logo: String?,
    episodeTitle: String?,
    season: Int?,
    episode: Int?,
    currentPositionMs: Long,
    durationMs: Long,
    currentSlide: PauseSlideImage?,
    slideIndex: Int,
    totalSlides: Int,
    isGeneratingArt: Boolean,
    showClock: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f, fill = false)) {
            ShowLogoOrTitle(title = title, logo = logo)
            Spacer(modifier = Modifier.height(8.dp))
            EpisodeMetaLine(season = season, episode = episode, episodeTitle = episodeTitle)
            Spacer(modifier = Modifier.height(14.dp))
            PausedStatusPill(currentPositionMs = currentPositionMs, durationMs = durationMs)
        }

        Column(horizontalAlignment = Alignment.End) {
            if (showClock) {
                PauseAmbientClock()
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (currentSlide?.isAiGenerated == true) {
                AiSceneBadge()
            } else if (isGeneratingArt) {
                PaintingAiSceneBadge()
            } else if (totalSlides > 1) {
                SlideIndicatorPill(current = slideIndex + 1, total = totalSlides)
            }

            currentSlide?.caption?.takeIf { it.isNotBlank() }?.let { caption ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ShowLogoOrTitle(title: String, logo: String?) {
    var logoFailed by remember(logo) { mutableStateOf(false) }
    if (!logo.isNullOrBlank() && !logoFailed) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(logo)
                .memoryCacheKey(logo)
                .crossfade(true)
                .build(),
            contentDescription = title,
            contentScale = ContentScale.Fit,
            alignment = Alignment.CenterStart,
            modifier = Modifier.height(66.dp),
            onError = { logoFailed = true }
        )
    } else {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EpisodeMetaLine(season: Int?, episode: Int?, episodeTitle: String?) {
    val context = LocalContext.current
    val parts = buildList {
        if (season != null && episode != null) add("S$season E$episode")
        episodeTitle?.takeIf { it.isNotBlank() }?.let { add(it.localizeEpisodeTitle(context)) }
    }
    if (parts.isEmpty()) return
    Text(
        text = parts.joinToString(" • "),
        style = MaterialTheme.typography.titleMedium,
        color = Color.White.copy(alpha = 0.78f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun PausedStatusPill(currentPositionMs: Long, durationMs: Long) {
    val pulse = rememberInfiniteTransition(label = "pausedPlayPulse")
    val iconAlpha by pulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pausedIconAlpha"
    )

    val timeSuffix = if (durationMs > 0L) {
        " • ${formatPauseTime(currentPositionMs)} / ${formatPauseTime(durationMs)}"
    } else {
        ""
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xB310141F))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = Color.White.copy(alpha = iconAlpha),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "PAUSED$timeSuffix",
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp
            ),
            color = Color.White.copy(alpha = 0.92f)
        )
    }
}

@Composable
private fun PauseAmbientClock() {
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    val context = LocalContext.current
    val formatter = remember(context) { DateFormat.getTimeFormat(context) }

    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMillis = current
            val delayMs = (60_000L - (current % 60_000L)).coerceAtLeast(1_000L)
            delay(delayMs)
        }
    }

    Text(
        text = formatter.format(Date(nowMillis)),
        style = MaterialTheme.typography.headlineSmall.copy(
            fontWeight = FontWeight.Light,
            fontSize = 34.sp
        ),
        color = Color.White.copy(alpha = 0.94f)
    )
}

@Composable
private fun AiSceneBadge() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFFF59E0B).copy(alpha = 0.24f),
                        Color(0xFFA78BFA).copy(alpha = 0.24f)
                    )
                )
            )
            .border(1.dp, Color(0xFFFBBF24).copy(alpha = 0.50f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = null,
            tint = Color(0xFFFBBF24),
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = "AI Scene",
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp
            ),
            color = Color(0xFFFEF3C7)
        )
    }
}

@Composable
private fun PaintingAiSceneBadge() {
    val pulse = rememberInfiniteTransition(label = "paintingAiScene")
    val alpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "paintingAlpha"
    )

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x99121724))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = null,
            tint = Color(0xFFA78BFA).copy(alpha = alpha),
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = "Creating AI scene…",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.78f * alpha)
        )
    }
}

@Composable
private fun SlideIndicatorPill(current: Int, total: Int) {
    Text(
        text = "SCENE $current / $total",
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.sp,
            fontWeight = FontWeight.Medium
        ),
        color = Color.White.copy(alpha = 0.62f),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x7310141F))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    )
}

@Composable
private fun TriviaShowcaseCard(
    facts: List<PauseTriviaFact>,
    activeFactIndex: Int,
    onAdvanceFact: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeIndex = activeFactIndex.coerceIn(0, (facts.size - 1).coerceAtLeast(0))
    val currentFact = facts.getOrNull(safeIndex) ?: return
    val accent = categoryAccent(currentFact.category)

    val progress = remember { Animatable(0f) }
    LaunchedEffect(safeIndex, facts.size) {
        progress.snapTo(0f)
        if (facts.size <= 1) return@LaunchedEffect
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = FACT_DWELL_MS, easing = LinearEasing)
        )
        onAdvanceFact()
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xCC0D1018))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
    ) {
        AnimatedContent(
            targetState = safeIndex to currentFact,
            transitionSpec = {
                (fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 6 }) togetherWith
                    (fadeOut(tween(260)) + slideOutVertically(tween(260)) { -it / 8 })
            },
            contentKey = { (idx, fact) -> "$idx:${fact.headline}:${fact.body.hashCode()}" },
            label = "triviaCardTransition"
        ) { (index, fact) ->
            val cardAccent = categoryAccent(fact.category)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp, vertical = 22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryPill(category = fact.category, accent = cardAccent)
                    Text(
                        text = "${index + 1} / ${facts.size}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.6.sp
                        ),
                        color = Color.White.copy(alpha = 0.56f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!fact.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(fact.avatarUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = fact.subjectName ?: fact.headline,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .border(2.dp, cardAccent.copy(alpha = 0.78f), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = fact.headline,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 29.sp
                            ),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(7.dp))
                        Text(
                            text = fact.body,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 18.sp,
                                lineHeight = 25.sp
                            ),
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Slim dwell progress bar along the bottom edge of the glass card
        if (facts.size > 1) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(accent.copy(alpha = 0.65f), accent)
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun CategoryPill(category: TriviaCategory, accent: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(50))
            .padding(horizontal = 13.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = categoryIcon(category),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = category.label.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp
            ),
            color = accent
        )
    }
}

@Composable
private fun CouchHintPill(
    canBrowse: Boolean,
    modifier: Modifier = Modifier
) {
    val hintText = if (canBrowse) {
        "OK / Play  Resume   •   ◀ ▶  Trivia   •   Back  Controls"
    } else {
        "OK / Play  Resume   •   Back  Controls"
    }

    Text(
        text = hintText,
        style = MaterialTheme.typography.labelMedium.copy(
            letterSpacing = 0.3.sp
        ),
        color = Color.White.copy(alpha = 0.64f),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x880B0E17))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
            .padding(horizontal = 18.dp, vertical = 9.dp)
    )
}

private fun categoryAccent(category: TriviaCategory): Color = when (category) {
    TriviaCategory.DID_YOU_KNOW -> Color(0xFFF59E0B)     // Warm amber gold
    TriviaCategory.FUN_FACT -> Color(0xFF22D3EE)         // Bright cyan
    TriviaCategory.HILARIOUS -> Color(0xFFFB7185)        // Playful coral pink
    TriviaCategory.ACTOR_SPOTLIGHT -> Color(0xFFA78BFA)  // Rich violet
    TriviaCategory.SERIOUSLY_GOOD -> Color(0xFF34D399)   // Cinema emerald
}

private fun categoryIcon(category: TriviaCategory): ImageVector = when (category) {
    TriviaCategory.DID_YOU_KNOW -> Icons.Filled.Lightbulb
    TriviaCategory.FUN_FACT -> Icons.Filled.AutoStories
    TriviaCategory.HILARIOUS -> Icons.Filled.EmojiEmotions
    TriviaCategory.ACTOR_SPOTLIGHT -> Icons.Filled.Person
    TriviaCategory.SERIOUSLY_GOOD -> Icons.Filled.Stars
}

internal fun formatPauseTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}
