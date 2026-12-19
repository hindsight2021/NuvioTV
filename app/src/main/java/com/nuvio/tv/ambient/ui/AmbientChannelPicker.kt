package com.nuvio.tv.ambient.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.ambient.AmbientChannel
import com.nuvio.tv.ambient.AmbientScreensaverMode
import com.nuvio.tv.ambient.ArtFrameBezelStyle
import com.nuvio.tv.ambient.ArtFrameCategory
import com.nuvio.tv.ambient.nb.NbScenePromptBuilder

/**
 * Bottom modal overlay allowing the user to switch between Screensaver Modes
 * (4K Video Ambient, Art Frame, Animated NB Scene) and pick mode-specific themes/options
 * via D-pad while the screensaver is active.
 */
@Composable
fun AmbientChannelPicker(
    isOpen: Boolean,
    currentChannel: AmbientChannel,
    onChannelSelected: (AmbientChannel) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    currentMode: AmbientScreensaverMode = AmbientScreensaverMode.VIDEO_AMBIENT,
    onModeSelected: (AmbientScreensaverMode) -> Unit = {},
    currentArtCategory: ArtFrameCategory = ArtFrameCategory.RANDOM,
    onArtCategorySelected: (ArtFrameCategory) -> Unit = {},
    currentBezelStyle: ArtFrameBezelStyle = ArtFrameBezelStyle.WARM_OAK,
    onBezelStyleSelected: (ArtFrameBezelStyle) -> Unit = {},
    currentNbLocationId: String? = null,
    onNbLocationSelected: (Int) -> Unit = {}
) {
    BackHandler(enabled = isOpen) { onDismiss() }

    AnimatedVisibility(
        visible = isOpen,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = tween(durationMillis = 300)
        ) + fadeIn(animationSpec = tween(durationMillis = 300)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(durationMillis = 250)
        ) + fadeOut(animationSpec = tween(durationMillis = 250)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.75f))
                .clickable(
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                ) { onDismiss() },
            contentAlignment = Alignment.BottomCenter
        ) {
            ModeAndChannelPickerSheet(
                currentMode = currentMode,
                onModeSelected = onModeSelected,
                currentChannel = currentChannel,
                onChannelSelected = onChannelSelected,
                currentArtCategory = currentArtCategory,
                onArtCategorySelected = onArtCategorySelected,
                currentBezelStyle = currentBezelStyle,
                onBezelStyleSelected = onBezelStyleSelected,
                currentNbLocationId = currentNbLocationId,
                onNbLocationSelected = onNbLocationSelected
            )
        }
    }
}

@Composable
private fun ModeAndChannelPickerSheet(
    currentMode: AmbientScreensaverMode,
    onModeSelected: (AmbientScreensaverMode) -> Unit,
    currentChannel: AmbientChannel,
    onChannelSelected: (AmbientChannel) -> Unit,
    currentArtCategory: ArtFrameCategory,
    onArtCategorySelected: (ArtFrameCategory) -> Unit,
    currentBezelStyle: ArtFrameBezelStyle,
    onBezelStyleSelected: (ArtFrameBezelStyle) -> Unit,
    currentNbLocationId: String?,
    onNbLocationSelected: (Int) -> Unit
) {
    val selectedFocusRequester = remember { FocusRequester() }

    LaunchedEffect(currentMode) {
        runCatching { selectedFocusRequester.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            ) { /* consume clicks inside sheet */ }
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0E0E0E).copy(alpha = 0.98f),
                        Color(0xFF000000)
                    )
                ),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            )
            .padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // --- Row 1: Screensaver Mode Switcher ---
        Column(modifier = Modifier.padding(horizontal = 32.dp)) {
            Text(
                text = "Screensaver Mode",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AmbientScreensaverMode.entries.forEach { mode ->
                    val isSelected = mode == currentMode
                    PickerChip(
                        label = mode.displayName,
                        isSelected = isSelected,
                        focusRequester = if (isSelected) selectedFocusRequester else null,
                        onClick = { onModeSelected(mode) }
                    )
                }
            }
        }

        // --- Row 2: Mode-Specific Themes / Options ---
        when (currentMode) {
            AmbientScreensaverMode.VIDEO_AMBIENT -> {
                val channels = remember { AmbientChannel.entries }
                val listState = rememberLazyListState()
                Text(
                    text = "Ambient Video Channels",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 32.dp)
                )
                LazyRow(
                    state = listState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(channels, key = { it.name }) { channel ->
                        PickerCard(
                            title = channel.displayName,
                            description = channel.description,
                            isSelected = channel == currentChannel,
                            onClick = { onChannelSelected(channel) }
                        )
                    }
                }
            }

            AmbientScreensaverMode.ART_FRAME -> {
                Text(
                    text = "Art Frame Collection",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 32.dp)
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(ArtFrameCategory.entries, key = { it.name }) { cat ->
                        PickerCard(
                            title = cat.displayName,
                            description = cat.description,
                            isSelected = cat == currentArtCategory,
                            onClick = { onArtCategorySelected(cat) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.padding(horizontal = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Frame:",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    ArtFrameBezelStyle.entries.forEach { bezel ->
                        PickerChip(
                            label = bezel.displayName,
                            isSelected = bezel == currentBezelStyle,
                            onClick = { onBezelStyleSelected(bezel) }
                        )
                    }
                }
            }

            AmbientScreensaverMode.ANIMATED_NB_SCENE -> {
                Text(
                    text = "New Brunswick Vistas (Live Home Assistant Weather)",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 32.dp)
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    itemsIndexed(NbScenePromptBuilder.locations, key = { _, loc -> loc.id }) { idx, loc ->
                        PickerCard(
                            title = loc.name,
                            description = loc.region,
                            isSelected = loc.id == currentNbLocationId,
                            onClick = { onNbLocationSelected(idx) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    var isFocused by remember { mutableStateOf(false) }

    val borderColor = when {
        isFocused -> Color.White
        isSelected -> Color(0xFFE50914)
        else -> Color.White.copy(alpha = 0.2f)
    }
    val backgroundColor = when {
        isSelected -> Color(0xFFE50914).copy(alpha = 0.25f)
        isFocused -> Color.White.copy(alpha = 0.14f)
        else -> Color.White.copy(alpha = 0.06f)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(backgroundColor)
            .border(width = if (isFocused) 2.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(20.dp))
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = if (isSelected || isFocused) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun PickerCard(
    title: String,
    description: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    val borderColor = when {
        isFocused -> Color.White
        isSelected -> Color(0xFFE50914)
        else -> Color.White.copy(alpha = 0.15f)
    }
    val borderWidth = if (isFocused) 2.dp else 1.dp

    val backgroundColor = when {
        isSelected -> Color(0xFFE50914).copy(alpha = 0.2f)
        isFocused -> Color.White.copy(alpha = 0.08f)
        else -> Color.White.copy(alpha = 0.04f)
    }

    Box(
        modifier = Modifier
            .width(220.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(backgroundColor)
            .border(
                width = borderWidth,
                color = borderColor,
                shape = RoundedCornerShape(12.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable { onClick() }
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Start
            )
            Text(
                text = description,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 12.sp,
                textAlign = TextAlign.Start
            )
        }
    }
}
