package com.nuvio.tv.core.ai

import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaCastMember
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PersonDetail
import com.nuvio.tv.domain.model.PosterShape
import com.nuvio.tv.ui.screens.player.formatPauseTime
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseTriviaServiceTest {

    private val service = PauseTriviaService(AiManager(OkHttpClient()))

    @Test
    fun buildInstantDeck_createsDistinctBackdropSlidesAndActorSpotlightFacts() {
        val request = PauseTriviaRequest(
            contentKey = "tt1094229:S20E9",
            title = "Heartland",
            episodeTitle = "Long Play",
            season = 20,
            episode = 9,
            year = "2007",
            contentType = "series",
            description = "A multi-generational family saga set on an Alberta horse ranch.",
            genres = listOf("Drama", "Family"),
            cast = listOf(
                MetaCastMember(
                    name = "Amber Marshall",
                    character = "Amy Fleming",
                    photo = "https://image.tmdb.org/t/p/w500/amber.jpg"
                ),
                MetaCastMember(
                    name = "Shaun Johnston",
                    character = "Jack Bartlett",
                    photo = "https://image.tmdb.org/t/p/w500/shaun.jpg"
                )
            ),
            backdropUrls = listOf(
                "https://image.tmdb.org/t/p/w1280/bg1.jpg",
                "https://image.tmdb.org/t/p/w1280/bg1.jpg",
                "  ",
                "https://image.tmdb.org/t/p/w1280/bg2.jpg"
            )
        )

        val deck = service.buildInstantDeck(request)

        assertEquals(2, deck.slides.size)
        assertEquals(
            listOf("https://image.tmdb.org/t/p/w1280/bg1.jpg", "https://image.tmdb.org/t/p/w1280/bg2.jpg"),
            deck.slides.map { it.model }
        )
        assertFalse(deck.isAiTrivia)
        assertTrue(deck.facts.size >= 4)

        val amberFact = deck.facts.first { it.subjectName == "Amber Marshall" }
        assertEquals(TriviaCategory.ACTOR_SPOTLIGHT, amberFact.category)
        assertEquals("https://image.tmdb.org/t/p/w500/amber.jpg", amberFact.avatarUrl)

        val actorFacts = deck.facts.filter { it.category == TriviaCategory.ACTOR_SPOTLIGHT }
        assertEquals(2, actorFacts.size)
        assertTrue(actorFacts.none { it.body.contains("subtle reactions", ignoreCase = true) })
        assertEquals(actorFacts.map { it.body }.distinct().size, actorFacts.size)
    }

    @Test
    fun buildActorSpotlightFact_usesRealTmdbBioAndCreditsAndExcludesCurrentShow() {
        val member = MetaCastMember(
            name = "Amber Marshall",
            character = "Amy Fleming",
            photo = "https://image.tmdb.org/t/p/w500/amber.jpg",
            tmdbId = 12345
        )
        val person = PersonDetail(
            tmdbId = 12345,
            name = "Amber Marshall",
            biography = "Amber Marshall is a Canadian actress and equestrian best known for her starring role on Heartland. She grew up in London, Ontario.",
            birthday = "1988-06-02",
            deathday = null,
            placeOfBirth = "London, Ontario, Canada",
            profilePhoto = "https://image.tmdb.org/t/p/w500/amber.jpg",
            knownFor = "Acting",
            movieCredits = listOf(
                MetaPreview(
                    id = "tmdb:1",
                    type = ContentType.MOVIE,
                    name = "The Elizabeth Smart Story",
                    poster = null,
                    posterShape = PosterShape.POSTER,
                    background = null,
                    logo = null,
                    description = null,
                    releaseInfo = "2003",
                    imdbRating = null,
                    genres = emptyList()
                )
            ),
            tvCredits = listOf(
                MetaPreview(
                    id = "tmdb:2",
                    type = ContentType.SERIES,
                    name = "Heartland",
                    poster = null,
                    posterShape = PosterShape.POSTER,
                    background = null,
                    logo = null,
                    description = null,
                    releaseInfo = "2007",
                    imdbRating = null,
                    genres = emptyList()
                ),
                MetaPreview(
                    id = "tmdb:3",
                    type = ContentType.SERIES,
                    name = "Dark Oracle",
                    poster = null,
                    posterShape = PosterShape.POSTER,
                    background = null,
                    logo = null,
                    description = null,
                    releaseInfo = "2004",
                    imdbRating = null,
                    genres = emptyList()
                )
            )
        )

        val fact = service.buildActorSpotlightFact(
            member = member,
            person = person,
            showTitle = "Heartland",
            index = 0
        )

        assertEquals(TriviaCategory.ACTOR_SPOTLIGHT, fact.category)
        assertEquals("Amber Marshall as Amy Fleming", fact.headline)
        assertTrue(fact.body.contains("Canadian actress and equestrian"))
        assertTrue(fact.body.contains("Dark Oracle"))
        assertTrue(fact.body.contains("The Elizabeth Smart Story"))
        assertFalse(fact.body.contains("Also known for Heartland"))
    }

    @Test
    fun buildActorSpotlightFact_fallsBackToBirthAndCreditsWhenBioIsBlank() {
        val member = MetaCastMember(
            name = "Shaun Johnston",
            character = "Jack Bartlett",
            photo = null,
            tmdbId = 67890
        )
        val person = PersonDetail(
            tmdbId = 67890,
            name = "Shaun Johnston",
            biography = null,
            birthday = "1958-09-09",
            deathday = null,
            placeOfBirth = "Ponoka, Alberta, Canada",
            profilePhoto = "https://image.tmdb.org/t/p/w500/shaun.jpg",
            knownFor = "Acting",
            movieCredits = listOf(
                MetaPreview(
                    id = "tmdb:10",
                    type = ContentType.MOVIE,
                    name = "Bury My Heart at Wounded Knee",
                    poster = null,
                    posterShape = PosterShape.POSTER,
                    background = null,
                    logo = null,
                    description = null,
                    releaseInfo = "2007",
                    imdbRating = null,
                    genres = emptyList()
                )
            ),
            tvCredits = emptyList()
        )

        val fact = service.buildActorSpotlightFact(
            member = member,
            person = person,
            showTitle = "Heartland",
            index = 1
        )

        assertEquals("Shaun Johnston as Jack Bartlett", fact.headline)
        assertEquals("https://image.tmdb.org/t/p/w500/shaun.jpg", fact.avatarUrl)
        assertTrue(fact.body.contains("1958"))
        assertTrue(fact.body.contains("Ponoka, Alberta, Canada"))
        assertTrue(fact.body.contains("Bury My Heart at Wounded Knee"))
    }

    @Test
    fun parseAiTriviaPayload_parsesMarkdownFencedJsonWithAllCategoriesAndMatchesAvatars() {
        val cast = listOf(
            MetaCastMember(
                name = "Amber Marshall",
                character = "Amy Fleming",
                photo = "https://img/amber.jpg"
            ),
            MetaCastMember(
                name = "Chris Potter",
                character = "Tim Fleming",
                photo = "https://img/chris.jpg"
            )
        )

        val raw = """
            ```json
            {
              "facts": [
                {
                  "category": "DID_YOU_KNOW",
                  "headline": "Real Ranch Life",
                  "body": "Filming takes place on a real working ranch in Alberta."
                },
                {
                  "category": "FUN_FACT",
                  "headline": "Longest-Running Canadian Drama",
                  "body": "The show has aired over 250 episodes across two decades."
                },
                {
                  "category": "HILARIOUS",
                  "headline": "Horse Scene-Stealers",
                  "body": "Several equine co-stars routinely munch props right out of actors' pockets."
                },
                {
                  "category": "ACTOR_SPOTLIGHT",
                  "headline": "Off-Screen Equestrian",
                  "body": "She lives on a real farm with horses, dogs, and cattle.",
                  "subjectName": "amber marshall"
                },
                {
                  "category": "SERIOUSLY_GOOD",
                  "headline": "Chris Potter Directs Too",
                  "body": "Chris Potter has also stepped behind the camera to direct multiple episodes."
                }
              ],
              "imagePrompts": [
                {
                  "prompt": "Golden hour ranch in Alberta foothills, 35mm anamorphic still, no text",
                  "caption": "Foothills at Dusk"
                },
                {
                  "prompt": "Mist rising over timber barn and horses at dawn, cinema frame, no logos",
                  "caption": "Morning in Heartland"
                }
              ]
            }
            ```
        """.trimIndent()

        val parsed = service.parseAiTriviaPayload(raw, cast)

        assertEquals(5, parsed.facts.size)
        assertEquals(TriviaCategory.entries.toSet(), parsed.facts.map { it.category }.toSet())
        assertEquals(2, parsed.imagePrompts.size)
        assertEquals("Foothills at Dusk", parsed.imagePrompts[0].caption)

        val actorSpotlight = parsed.facts.first { it.category == TriviaCategory.ACTOR_SPOTLIGHT }
        assertEquals("https://img/amber.jpg", actorSpotlight.avatarUrl)

        val textMatched = parsed.facts.first { it.category == TriviaCategory.SERIOUSLY_GOOD }
        assertEquals("https://img/chris.jpg", textMatched.avatarUrl)
    }

    @Test
    fun parseAiTriviaPayload_handlesMalformedAndEmptyStringsGracefully() {
        val inputs = listOf(
            null,
            "",
            "   ",
            "not json at all",
            "```json\n{ broken: [ }\n```",
            "{\"facts\": null, \"imagePrompts\": null}"
        )

        inputs.forEach { input ->
            val parsed = service.parseAiTriviaPayload(input, emptyList())
            assertTrue(parsed.facts.isEmpty())
            assertTrue(parsed.imagePrompts.isEmpty())
        }
    }

    @Test
    fun interleaveAiSlides_placesFirstAiSlideFirstAndWeavesSubsequentSlides() {
        val backdrops = (0 until 4).map { i ->
            PauseSlideImage(id = "bg_$i", model = "https://img/bg_$i.jpg", isAiGenerated = false)
        }
        val aiSlides = (0 until 2).map { i ->
            PauseSlideImage(id = "ai_$i", model = "file:///ai_$i.jpg", isAiGenerated = true)
        }

        val merged = service.interleaveAiSlides(backdrops, aiSlides)

        assertEquals(
            listOf("ai_0", "bg_0", "bg_1", "ai_1", "bg_2", "bg_3"),
            merged.map { it.id }
        )
    }

    @Test
    fun formatPauseTime_formatsZeroMinutesAndHours() {
        assertEquals("0:00", formatPauseTime(0L))
        assertEquals("1:05", formatPauseTime(65_000L))
        assertEquals("44:10", formatPauseTime(2_650_000L))
        assertEquals("1:01:01", formatPauseTime(3_661_000L))
    }

    @Test
    fun pauseEasterEggScheduler_startsWithBostonTerrierAndAvoidsRecentRepeats() {
        val first = com.nuvio.tv.ui.screens.player.PauseEasterEggScheduler.nextEvent(
            occurrenceIndex = 0,
            recentHistory = emptyList()
        )
        assertEquals(com.nuvio.tv.ui.screens.player.PauseEasterEggType.BOSTON_TERRIER_BUTTERFLY, first)

        val history = mutableListOf(first)
        val rng = kotlin.random.Random(42)
        for (i in 1..12) {
            val next = com.nuvio.tv.ui.screens.player.PauseEasterEggScheduler.nextEvent(
                occurrenceIndex = i,
                recentHistory = history,
                random = rng
            )
            assertFalse("Should not repeat within last 3 events", next in history.takeLast(3))
            history.add(next)
        }
    }
}
