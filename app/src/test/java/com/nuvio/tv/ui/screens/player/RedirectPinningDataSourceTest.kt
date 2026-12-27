package com.nuvio.tv.ui.screens.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException

@OptIn(UnstableApi::class)
class RedirectPinningDataSourceTest {

    @Before
    fun setUp() {
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers {
            val raw = firstArg<String>()
            mockk<Uri>(relaxed = true) {
                every { this@mockk.toString() } returns raw
            }
        }
    }

    @After
    fun tearDown() {
        unmockkStatic(Uri::class)
    }

    @Test
    fun `isHttpUrl accepts http and https only`() {
        assertTrue(RedirectPinningDataSource.isHttpUrl("https://cdn.example.com/video.mkv"))
        assertTrue(RedirectPinningDataSource.isHttpUrl("http://192.168.1.10/movie.mp4"))
        assertFalse(RedirectPinningDataSource.isHttpUrl("file:///sdcard/movie.mkv"))
        assertFalse(RedirectPinningDataSource.isHttpUrl("not a url"))
    }

    @Test
    fun `pins resolved redirect target across subsequent opens`() {
        val openedUrls = mutableListOf<String>()
        val requested = "https://redirector.example.com/play/123"
        val resolved = "https://cdn-edge-1.example.net/files/movie.mkv?token=abc"

        val factory = RedirectPinningDataSource.Factory(
            upstream = DataSource.Factory {
                FakeUpstreamDataSource(
                    onOpen = { uri ->
                        openedUrls += uri.toString()
                        Uri.parse(resolved)
                    }
                )
            },
            requestedUrl = requested
        )

        val ds1 = factory.createDataSource()
        ds1.open(DataSpec.Builder().setUri(Uri.parse(requested)).build())
        val ds2 = factory.createDataSource()
        ds2.open(DataSpec.Builder().setUri(Uri.parse(requested)).build())

        assertEquals(listOf(requested, resolved), openedUrls)
    }

    @Test
    fun `clears pin and falls back to requested URL on non-cancellation IOException`() {
        val openedUrls = mutableListOf<String>()
        val requested = "https://redirector.example.com/play/123"
        val resolved1 = "https://cdn1.example.net/expired.mkv"
        val resolved2 = "https://cdn2.example.net/fresh.mkv"
        var redirectCount = 0

        val factory = RedirectPinningDataSource.Factory(
            upstream = DataSource.Factory {
                FakeUpstreamDataSource(
                    onOpen = { uri ->
                        val url = uri.toString()
                        openedUrls += url
                        when (url) {
                            resolved1 -> throw SocketTimeoutException("expired edge")
                            requested -> {
                                redirectCount += 1
                                Uri.parse(if (redirectCount == 1) resolved1 else resolved2)
                            }
                            else -> uri
                        }
                    }
                )
            },
            requestedUrl = requested
        )

        factory.createDataSource().open(DataSpec.Builder().setUri(Uri.parse(requested)).build())
        factory.createDataSource().open(DataSpec.Builder().setUri(Uri.parse(requested)).build())
        factory.createDataSource().open(DataSpec.Builder().setUri(Uri.parse(requested)).build())

        assertEquals(listOf(requested, resolved1, requested, resolved2), openedUrls)
    }

    @Test
    fun `skips cross-origin pinning when sensitive auth headers are present`() {
        val openedUrls = mutableListOf<String>()
        val requested = "https://redirector.example.com/play/123"
        val crossOriginResolved = "https://other-cdn.example.net/movie.mkv"

        val factory = RedirectPinningDataSource.Factory(
            upstream = DataSource.Factory {
                FakeUpstreamDataSource(
                    onOpen = { uri ->
                        openedUrls += uri.toString()
                        Uri.parse(crossOriginResolved)
                    }
                )
            },
            requestedUrl = requested,
            requestHeaders = mapOf("Authorization" to "Bearer secret")
        )

        factory.createDataSource().open(DataSpec.Builder().setUri(Uri.parse(requested)).build())
        factory.createDataSource().open(DataSpec.Builder().setUri(Uri.parse(requested)).build())

        assertEquals(listOf(requested, requested), openedUrls)
    }

    @Test
    fun `isOpenCancellation distinguishes interrupted IO from socket timeouts`() {
        assertTrue(RedirectPinningDataSource.isOpenCancellation(InterruptedIOException("interrupted")))
        assertTrue(RedirectPinningDataSource.isOpenCancellation(IOException("Canceled")))
        assertFalse(RedirectPinningDataSource.isOpenCancellation(SocketTimeoutException("timeout")))
        assertFalse(RedirectPinningDataSource.isOpenCancellation(IOException("HTTP 403")))
    }

    private class FakeUpstreamDataSource(
        private val onOpen: (Uri) -> Uri
    ) : DataSource {
        private var currentUri: Uri? = null

        override fun addTransferListener(transferListener: TransferListener) = Unit

        override fun open(dataSpec: DataSpec): Long {
            currentUri = onOpen(dataSpec.uri)
            return C.LENGTH_UNSET.toLong()
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int = C.RESULT_END_OF_INPUT

        override fun getUri(): Uri? = currentUri

        override fun close() {
            currentUri = null
        }
    }
}
