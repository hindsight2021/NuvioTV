package com.nuvio.tv.data.local

import com.nuvio.tv.TestPreferencesStore
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.domain.model.WatchedItem
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchedItemsPreferencesCacheTest {

    @Test
    fun `metadata only edits do not trigger redundant Gson re-parsing`() = runTest {
        val preferences = createPreferences()
        preferences.markAsWatched(item("tt19854762", 1, 3, 1000L), profileId = 1)

        val initial = preferences.observeAllItems(1).first()
        assertEquals(1, initial.size)
        val afterInitialRead = preferences.parseCountForTesting.get()

        preferences.advanceLastSuccessfulPushMs(2000L, profileId = 1)
        preferences.setDeltaState(cursor = 42L, initialized = true, profileId = 1)
        delay(50)

        assertEquals(1, preferences.observeAllItems(1).first().size)
        assertEquals(1, preferences.getAllItems(1).size)
        assertEquals(afterInitialRead, preferences.parseCountForTesting.get())
    }

    @Test
    fun `multiple concurrent readers share a single cached parse`() = runTest {
        val preferences = createPreferences()
        val watched = item("tt19854762", 1, 3, 1000L)
        preferences.markAsWatched(watched, profileId = 1)

        // Prime cache
        assertEquals(listOf(watched), preferences.observeAllItems(1).first())
        val baseline = preferences.parseCountForTesting.get()

        val results = (1..12).map { idx ->
            async {
                if (idx % 2 == 0) preferences.observeAllItems(1).first()
                else preferences.getAllItems(1)
            }
        }.awaitAll()

        results.forEach { list ->
            assertEquals(listOf(watched), list)
        }
        assertEquals(baseline, preferences.parseCountForTesting.get())
    }

    @Test
    fun `markAsWatched is immediately visible to getAllItems without stale cache`() = runTest {
        val preferences = createPreferences()
        val first = item("tt19854762", 1, 2, 1000L)
        val second = item("tt19854762", 1, 3, 2000L)

        preferences.markAsWatched(first, profileId = 1)
        assertEquals(listOf(first), preferences.getAllItems(1))

        preferences.markAsWatched(second, profileId = 1)
        val afterSecond = preferences.getAllItems(1)
        assertEquals(2, afterSecond.size)
        assertTrue(afterSecond.contains(first))
        assertTrue(afterSecond.contains(second))
    }

    private fun createPreferences(): WatchedItemsPreferences {
        val activeProfile = MutableStateFlow(1)
        val stores = mutableMapOf<Int, TestPreferencesStore>()
        val factory = mockk<ProfileDataStoreFactory>()
        every { factory.get(any(), any()) } answers {
            stores.getOrPut(firstArg()) { TestPreferencesStore() }
        }
        val profileManager = mockk<ProfileManager>()
        every { profileManager.activeProfileId } returns activeProfile
        return WatchedItemsPreferences(factory, profileManager)
    }

    private fun item(contentId: String, season: Int, episode: Int, watchedAt: Long) = WatchedItem(
        contentId = contentId,
        contentType = "series",
        title = contentId,
        season = season,
        episode = episode,
        watchedAt = watchedAt
    )
}
