package com.nuvio.tv.ambient.art

import com.nuvio.tv.ambient.ArtFrameCategory
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtFrameRepositoryTest {

    private val repository = ArtFrameRepository(OkHttpClient())

    @Test
    fun curatedCatalogHasArtworksForEveryCategory() {
        for (category in ArtFrameCategory.entries) {
            val items = ArtFrameCatalog.forCategory(category)
            assertTrue("Expected non-empty catalog for $category", items.isNotEmpty())
            items.forEach { art ->
                assertTrue("URL should be https for ${art.id}", art.imageUrl.startsWith("https://"))
            }
        }
    }

    @Test
    fun holidayCatalogIncludesFireplaceHearthArtworks() {
        val holiday = ArtFrameCatalog.forCategory(ArtFrameCategory.HOLIDAY)
        assertTrue(holiday.any { it.isFireplaceHearth })
    }

    @Test
    fun parseArtworksFiltersOutPortraitAndBuildsCmaPrintUrl() {
        val json = """
            {
              "data": [
                {
                  "id": 1001,
                  "title": "Cozy Christmas Fireplace",
                  "creation_date": "1895",
                  "creators": [{ "description": "Test Artist (French, 1850-1920)" }],
                  "images": {
                    "print": { "url": "https://openaccess-cdn.clevelandart.org/1001/1001_print.jpg", "width": 3400, "height": 2400 },
                    "web": { "url": "https://openaccess-cdn.clevelandart.org/1001/1001_web.jpg", "width": 1200, "height": 847 }
                  }
                },
                {
                  "id": 1002,
                  "title": "Tall Portrait",
                  "creation_date": "1900",
                  "creators": [{ "description": "Portrait Artist" }],
                  "images": {
                    "print": { "url": "https://openaccess-cdn.clevelandart.org/1002/1002_print.jpg", "width": 1800, "height": 3400 }
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = repository.parseArtworks(json, ArtFrameCategory.HOLIDAY)
        assertEquals(1, parsed.size)
        assertEquals("cma_1001", parsed[0].id)
        assertEquals("Test Artist", parsed[0].artist)
        assertEquals("https://openaccess-cdn.clevelandart.org/1001/1001_print.jpg", parsed[0].imageUrl)
        assertEquals("https://openaccess-cdn.clevelandart.org/1001/1001_web.jpg", parsed[0].fallbackImageUrl)
        assertTrue(parsed[0].isFireplaceHearth)
    }

    @Test
    fun parseArtworksHandlesNonHolidayHearthFlagFalse() {
        val json = """
            {
              "data": [
                {
                  "id": 2001,
                  "title": "Modern Landscape",
                  "creation_date": "1920",
                  "creators": [{ "description": "Modern Painter" }],
                  "images": {
                    "print": { "url": "https://openaccess-cdn.clevelandart.org/2001/2001_print.jpg", "width": 3400, "height": 2200 }
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = repository.parseArtworks(json, ArtFrameCategory.MODERN)
        assertEquals(1, parsed.size)
        assertFalse(parsed[0].isFireplaceHearth)
    }
}
