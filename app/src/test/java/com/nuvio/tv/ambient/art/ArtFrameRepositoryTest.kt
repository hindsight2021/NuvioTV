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
    fun parseArtworksFiltersOutPortraitAndBuilds4kIiifUrl() {
        val json = """
            {
              "data": [
                {
                  "id": 1001,
                  "title": "Cozy Christmas Fireplace",
                  "artist_title": "Test Artist",
                  "date_display": "1895",
                  "image_id": "abc-123",
                  "thumbnail": { "width": 3000, "height": 2000 }
                },
                {
                  "id": 1002,
                  "title": "Tall Portrait",
                  "artist_title": "Portrait Artist",
                  "date_display": "1900",
                  "image_id": "def-456",
                  "thumbnail": { "width": 1000, "height": 2000 }
                }
              ]
            }
        """.trimIndent()

        val parsed = repository.parseArtworks(json, ArtFrameCategory.HOLIDAY)
        assertEquals(1, parsed.size)
        assertEquals("aic_1001", parsed[0].id)
        assertEquals("https://www.artic.edu/iiif/2/abc-123/full/3840,/0/default.jpg", parsed[0].imageUrl)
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
                  "artist_title": "Modern Painter",
                  "date_display": "1920",
                  "image_id": "xyz-789",
                  "thumbnail": { "width": 2400, "height": 1600 }
                }
              ]
            }
        """.trimIndent()

        val parsed = repository.parseArtworks(json, ArtFrameCategory.MODERN)
        assertEquals(1, parsed.size)
        assertFalse(parsed[0].isFireplaceHearth)
    }
}
