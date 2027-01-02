package com.nuvio.tv.core.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.isNewYearSplashPeriod
import com.nuvio.tv.ui.components.resolveHolidaySeasonMode
import java.util.concurrent.Executors

object StartupSoundPlayer {
    private const val TAG = "StartupSoundPlayer"

    private val soundExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "NuvioStartupSound").apply { isDaemon = true }
    }

    @Volatile
    private var activePlayer: MediaPlayer? = null

    val isPlaying: Boolean
        get() = activePlayer?.runCatching { isPlaying }?.getOrDefault(false) ?: false

    internal fun resolveStartupSoundRes(
        holidayThemeEnabled: Boolean,
        date: java.time.LocalDate = java.time.LocalDate.now()
    ): Int {
        val mode = resolveHolidaySeasonMode(enabled = holidayThemeEnabled, date = date)
        return when {
            isNewYearSplashPeriod(mode) -> R.raw.nuvio_startup_newyear
            holidayThemeEnabled -> R.raw.nuvio_startup_holiday
            else -> R.raw.nuvio_startup
        }
    }

    fun play(context: Context) {
        val appContext = context.applicationContext ?: context
        // Run off Main Thread so cold-start MediaPlayer.prepare() never stalls Activity.onCreate().
        soundExecutor.execute {
            playInternal(appContext)
        }
    }

    private fun playInternal(appContext: Context) {
        try {
            val prefs = appContext.getSharedPreferences("nuvio_plus_prefs", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("enable_startup_sound", true)) {
                Log.d(TAG, "Startup sound disabled in preferences")
                return
            }

            // If an instance is already playing, let it finish uninterrupted
            val existing = activePlayer
            if (existing != null && runCatching { existing.isPlaying }.getOrDefault(false)) {
                Log.d(TAG, "Startup sound is already playing; ignoring duplicate play request")
                return
            }

            stop()

            val splashPrefs = appContext.getSharedPreferences("startup_splash", Context.MODE_PRIVATE)
            val savedEpoch = splashPrefs.getInt("holiday_theme_season_epoch", 0)
            val holidayThemeEnabled = if (savedEpoch == com.nuvio.tv.data.local.ThemeDataStore.HOLIDAY_THEME_SEASON_EPOCH) {
                splashPrefs.getBoolean(
                    "holiday_theme_enabled",
                    com.nuvio.tv.data.local.ThemeDataStore.DEFAULT_HOLIDAY_THEME_ENABLED
                )
            } else {
                com.nuvio.tv.data.local.ThemeDataStore.DEFAULT_HOLIDAY_THEME_ENABLED
            }
            val soundRes = resolveStartupSoundRes(holidayThemeEnabled)
            val afd = appContext.resources.openRawResourceFd(soundRes) ?: run {
                Log.w(TAG, "Could not open raw resource for startup chime")
                return
            }

            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .build()

            val player = MediaPlayer().apply {
                setAudioAttributes(audioAttributes)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                setVolume(1.0f, 1.0f)
                setOnCompletionListener { mp ->
                    Log.d(TAG, "Startup sound finished playing in full (${mp.duration}ms)")
                    releasePlayer(mp)
                }
                setOnErrorListener { mp, what, extra ->
                    Log.w(TAG, "Startup sound error: what=$what, extra=$extra")
                    releasePlayer(mp)
                    true
                }
            }
            afd.close()

            player.prepare()
            activePlayer = player
            player.start()
            Log.d(TAG, "Startup sound started successfully (duration=${player.duration}ms)")
        } catch (e: Throwable) {
            Log.w(TAG, "Could not play startup chime: ${e.message}", e)
            stop()
        }
    }

    fun stop() {
        activePlayer?.let { releasePlayer(it) }
    }

    private fun releasePlayer(player: MediaPlayer) {
        try {
            if (player.isPlaying) {
                player.stop()
            }
        } catch (_: Throwable) {}
        try {
            player.release()
        } catch (_: Throwable) {}
        if (activePlayer === player) {
            activePlayer = null
        }
    }
}
