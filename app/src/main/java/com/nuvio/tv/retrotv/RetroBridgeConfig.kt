package com.nuvio.tv.retrotv

import com.nuvio.tv.BuildConfig

/**
 * Central configuration for the Retro TV LAN bridge.
 *
 * Base URL and write token are injected via BuildConfig fields so the app
 * never hardcodes LAN credentials. LAN writes send X-RetroTV-Token only.
 */
object RetroBridgeConfig {
    val baseUrl: String
        get() = BuildConfig.RETRO_TV_BRIDGE_BASE_URL.trimEnd('/')

    val token: String
        get() = BuildConfig.RETRO_TV_BRIDGE_TOKEN

    fun resolve(pathOrUrl: String): String {
        if (pathOrUrl.isBlank()) return ""
        return if (pathOrUrl.startsWith("http://") || pathOrUrl.startsWith("https://")) {
            pathOrUrl
        } else {
            "$baseUrl$pathOrUrl"
        }
    }
}
