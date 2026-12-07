package com.nuvio.tv.data.repository

import android.content.Context
import com.nuvio.tv.core.auth.AuthManager
import com.nuvio.tv.core.sync.AddonSyncService
import com.nuvio.tv.data.local.AddonPreferences
import com.nuvio.tv.data.remote.api.AddonApi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddonDeadHostPruningTest {

    private val deadHost = "trakt-upnext-stremio2.onrender.com"

    @Test
    fun `isDeprecatedDeadAddonUrl matches dead host case-insensitively and ignores healthy addons`() {
        assertTrue(isDeprecatedDeadAddonUrl("http://$deadHost/api/stremio/abc/manifest.json"))
        assertTrue(isDeprecatedDeadAddonUrl("https://$deadHost/api/stremio/abc"))
        assertTrue(isDeprecatedDeadAddonUrl("HTTP://TRAKT-UPNEXT-STREMIO2.ONRENDER.COM/MANIFEST.JSON"))
        assertTrue(isDeprecatedDeadAddonUrl("https://Trakt-Upnext-Stremio2.OnRender.Com"))

        assertFalse(isDeprecatedDeadAddonUrl("https://mytrakt.elfhosted.com/addon/abc"))
        assertFalse(isDeprecatedDeadAddonUrl("https://v3-cinemeta.strem.io"))
        assertFalse(isDeprecatedDeadAddonUrl("https://aiometadata.fortheweak.cloud/stremio/abc"))
    }

    @Test
    fun `reconcileWithRemoteAddonUrls strips dead host keeps healthy addons and pushes when authenticated`() =
        runTest {
            val deadUrl = "http://$deadHost/api/stremio/abc/manifest.json"
            val healthyUrl = "https://mytrakt.elfhosted.com/addon/abc"
            val cinemetaUrl = "https://v3-cinemeta.strem.io/manifest.json"

            val api = mockk<AddonApi>(relaxed = true)
            val preferences = mockk<AddonPreferences>(relaxed = true)
            val addonSyncService = mockk<AddonSyncService>(relaxed = true)
            val authManager = mockk<AuthManager>(relaxed = true)
            val context = mockk<Context>(relaxed = true)

            every { preferences.installedAddonUrls } returns MutableStateFlow(emptyList())
            every { preferences.userSetNames } returns flowOf(emptyMap())
            every { preferences.addonEnabledStates } returns flowOf(emptyMap())
            coEvery { preferences.setAddonOrder(any()) } returns true
            every { authManager.isAuthenticated } returns true
            coEvery { addonSyncService.pushToRemote() } returns Result.success(Unit)

            val repository = AddonRepositoryImpl(
                api = api,
                preferences = preferences,
                addonSyncService = addonSyncService,
                authManager = authManager,
                context = context,
                dispatcher = UnconfinedTestDispatcher(testScheduler),
                clock = { 0L }
            )

            repository.reconcileWithRemoteAddonUrls(
                remoteUrls = listOf(deadUrl, healthyUrl, cinemetaUrl),
                removeMissingLocal = true
            )

            coVerify(exactly = 1) {
                preferences.setAddonOrder(
                    listOf(
                        "https://mytrakt.elfhosted.com/addon/abc",
                        "https://v3-cinemeta.strem.io"
                    )
                )
            }
            coVerify(exactly = 1) { addonSyncService.pushToRemote() }
        }
}
