package com.nuvio.tv.ambient.settings

import com.nuvio.tv.ambient.AmbientChannel
import com.nuvio.tv.ambient.AmbientScreensaverMode
import com.nuvio.tv.ambient.ArtFrameBezelStyle
import com.nuvio.tv.ambient.ArtFrameCategory
import com.nuvio.tv.ambient.ArtFrameMatStyle

/**
 * Immutable data class representing all user-configurable settings for the
 * Nuvio TV ambient mode feature.
 *
 * Defaults are chosen to provide a pleasant out-of-the-box experience while
 * keeping resource usage conservative.
 */
data class AmbientSettings(
    val isEnabled: Boolean = true,
    /** Active screensaver mode: 4K Video Ambient, Art Frame, or Animated NB Scene. */
    val screensaverMode: AmbientScreensaverMode = AmbientScreensaverMode.VIDEO_AMBIENT,
    /** Idle timeout in minutes. 0 means "Off" (never auto-start). */
    val idleTimeoutMinutes: Int = 5,
    val defaultChannel: AmbientChannel = AmbientChannel.AUTO,
    val resumeLastChannel: Boolean = true,
    val prefer4k: Boolean = true,
    val preferHdr: Boolean = true,
    val allowDolbyVision: Boolean = false,
    val maxResolution: String = "4K",
    val minVideoLengthMinutes: Int = 20,
    val preloadNextVisual: Boolean = true,
    val crossfadeDurationMs: Long = 3000L,
    /** Always true; ambient video audio is permanently muted and cannot be changed. */
    val videoMuteLockedOn: Boolean = true,
    val weatherAwareness: Boolean = true,
    val timeAwareness: Boolean = true,
    val seasonAwareness: Boolean = true,
    val haAwareness: Boolean = true,
    val recentWatchAwareness: Boolean = true,
    val aiAmbientEnabled: Boolean = true,
    val holidayEventsEnabled: Boolean = true,
    val showClock: Boolean = true,
    val showDate: Boolean = true,
    val showWeather: Boolean = true,
    val showLocation: Boolean = true,
    val showMediaSuggestions: Boolean = true,
    val overlayIntervalSeconds: Int = 180,
    val oledProtectionEnabled: Boolean = true,
    val dimAfterExtendedIdle: Boolean = true,
    val avoidRepeats: Boolean = true,
    val repeatCooldownDays: Int = 7,
    /** Home Assistant lighting sync mode: "off", "subtle", or "dynamic". */
    val haLightingSync: String = "off",
    val lastChannelName: String = "auto",
    // --- Art Frame Mode Settings ---
    val artFrameCategory: ArtFrameCategory = ArtFrameCategory.RANDOM,
    val artFrameBezelStyle: ArtFrameBezelStyle = ArtFrameBezelStyle.WARM_OAK,
    val artFrameMatStyle: ArtFrameMatStyle = ArtFrameMatStyle.CLASSIC_CREAM,
    /** Slow rotation interval in minutes for Art Frame mode. */
    val artFrameRotationMinutes: Int = 10,
    /** Applies realistic matte canvas texture & warm gallery lighting (Samsung Frame / TCL Art TV look). */
    val artFrameMatteFinish: Boolean = true,
    /** Shows subtle museum title/artist placard briefly on rotation or D-pad Down. */
    val artFrameShowPlacard: Boolean = true,
    // --- Animated NB Scene Settings ---
    /** How often to regenerate/refresh the AI New Brunswick scene in minutes. */
    val nbSceneRefreshMinutes: Int = 30,
    /** Show live Home Assistant weather HUD over the Animated NB Scene. */
    val nbSceneShowWeatherHud: Boolean = true
)
