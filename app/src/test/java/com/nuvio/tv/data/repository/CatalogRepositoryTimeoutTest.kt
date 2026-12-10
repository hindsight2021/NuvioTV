package com.nuvio.tv.data.repository

import android.content.Context
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.data.remote.api.AddonApi
import com.nuvio.tv.data.remote.dto.CatalogResponseDto
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class CatalogRepositoryTimeoutTest {

    @Test
    fun `getCatalog returns timeout error when addon exceeds catalogFetchTimeoutMs`() = runTest {
        val api = mockk<AddonApi>()
        coEvery { api.getCatalog(any()) } coAnswers {
            delay(5_000L)
            Response.success(CatalogResponseDto(metas = emptyList()))
        }

        val repository = CatalogRepositoryImpl(
            context = mockk<Context>(relaxed = true),
            api = api
        )
        repository.catalogFetchTimeoutMs = 50L

        val result = repository.getCatalog(
            addonBaseUrl = "https://slow-addon.example",
            addonId = "slow.addon",
            addonName = "Slow Addon",
            catalogId = "upnext",
            catalogName = "Up Next",
            type = "series",
            skip = 0,
            skipStep = 100,
            extraArgs = emptyMap(),
            supportsSkip = false
        ).last()

        assertTrue("Expected NetworkResult.Error but got $result", result is NetworkResult.Error)
        val error = result as NetworkResult.Error
        assertTrue(
            "Expected timeout error message but got '${error.message}'",
            error.message.contains("timed out", ignoreCase = true)
        )
    }
}
