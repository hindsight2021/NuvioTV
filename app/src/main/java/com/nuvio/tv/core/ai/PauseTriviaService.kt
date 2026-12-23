package com.nuvio.tv.core.ai

import android.content.Context
import android.util.Log
import com.nuvio.tv.core.tmdb.TmdbMetadataService
import com.nuvio.tv.domain.model.MetaCastMember
import com.nuvio.tv.domain.model.PersonDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds and caches pause-screen trivia decks and AI-generated cinematic artwork.
 *
 * Emits an instant TMDB/metadata deck immediately so the overlay never blocks, then upgrades
 * seamlessly with AI-written show/actor trivia ("Did You Know?", "Fun Fact", "Hilarious",
 * "Actor Spotlight", "Seriously Good") and bespoke AI-generated 16:9 cinema scenes.
 */
@Singleton
class PauseTriviaService private constructor(
    private val aiManager: AiManager,
    private val personDetailFetcher: (suspend (Int) -> PersonDetail?)?
) {
    @Inject
    constructor(
        aiManager: AiManager,
        tmdbMetadataService: TmdbMetadataService
    ) : this(aiManager, { id -> tmdbMetadataService.fetchPersonDetail(id) })

    internal constructor(aiManager: AiManager) : this(aiManager, null)
    private val deckCache = ConcurrentHashMap<String, PauseTriviaDeck>()

    companion object {
        private const val TAG = "PauseTriviaService"
        private const val ART_CACHE_DIR = "pause_trivia_art"
        private const val MAX_CACHED_ART_FILES = 24
        private const val MAX_AI_SCENES = 2
        private const val MAX_CAST_IN_PROMPT = 8
        private const val MAX_OVERVIEW_CHARS = 360
    }

    internal data class AiImagePrompt(
        val prompt: String,
        val caption: String?
    )

    internal data class ParsedAiTriviaPayload(
        val facts: List<PauseTriviaFact>,
        val imagePrompts: List<AiImagePrompt>
    )

    /**
     * Synchronously builds an immediate fallback deck from available metadata and backdrop URLs.
     */
    fun buildInstantDeck(request: PauseTriviaRequest): PauseTriviaDeck {
        val slides = buildBackdropSlides(request.backdropUrls)
        val facts = buildFallbackFacts(request)
        return PauseTriviaDeck(
            contentKey = request.contentKey,
            facts = facts,
            slides = slides,
            isAiTrivia = false,
            isGeneratingArt = false
        )
    }

    /**
     * Loads trivia and AI scene art for [request], invoking [onDeckUpdated] incrementally as
     * richer facts and AI-generated images become ready.
     */
    suspend fun loadTriviaAndArt(
        context: Context,
        request: PauseTriviaRequest,
        onDeckUpdated: (PauseTriviaDeck) -> Unit
    ) = withContext(Dispatchers.IO) {
        val normalizedKey = request.contentKey.lowercase().trim()
        val freshBackdropSlides = buildBackdropSlides(request.backdropUrls)

        // Return cached deck immediately if already enriched, merging any newly arrived backdrops.
        deckCache[normalizedKey]?.let { cached ->
            val mergedSlides = mergeNewBackdropSlides(cached.slides, freshBackdropSlides)
            val resolved = if (mergedSlides != cached.slides) {
                cached.copy(slides = mergedSlides).also { deckCache[normalizedKey] = it }
            } else {
                cached
            }
            onDeckUpdated(resolved)
            return@withContext
        }

        val prefs = AiPreferences(context)
        val canQueryTextAi = prefs.isConfigured()
        val canGenerateArt = aiManager.hasImageCapableKey(context)

        val instant = buildInstantDeck(request)
        val initialDeck = instant.copy(isGeneratingArt = canGenerateArt)
        onDeckUpdated(initialDeck)

        var workingDeck = initialDeck
        var imagePrompts: List<AiImagePrompt> = emptyList()
        var hasEnrichedActorDetails = false

        // Enrich Actor Spotlight cards with real TMDB biographies & notable credits so
        // pause slides show genuine actor info immediately (and whenever AI is off or unavailable).
        val personDetailsById = fetchActorDetailsForSpotlight(request.cast)
        if (personDetailsById.isNotEmpty()) {
            hasEnrichedActorDetails = true
            workingDeck = workingDeck.copy(
                facts = buildFallbackFacts(request, personDetailsById)
            )
            onDeckUpdated(workingDeck)
        }

        if (canQueryTextAi) {
            val aiResult = runCatching {
                aiManager.queryRaw(
                    context = context,
                    systemPrompt = buildSystemPrompt(),
                    prompt = buildUserPrompt(request),
                    expectJson = true
                )
            }.getOrNull()

            val parsed = parseAiTriviaPayload(aiResult?.getOrNull(), request.cast)
            if (parsed.facts.isNotEmpty()) {
                workingDeck = workingDeck.copy(
                    facts = parsed.facts,
                    isAiTrivia = true,
                    isGeneratingArt = canGenerateArt
                )
                onDeckUpdated(workingDeck)
            }
            imagePrompts = parsed.imagePrompts
        }

        if (canGenerateArt) {
            val effectivePrompts = imagePrompts.ifEmpty { buildDefaultImagePrompts(request) }
                .take(MAX_AI_SCENES)
            val generatedAiSlides = mutableListOf<PauseSlideImage>()

            for ((idx, promptSpec) in effectivePrompts.withIndex()) {
                try {
                    val file = resolveOrGenerateAiSceneFile(
                        context = context,
                        contentKey = normalizedKey,
                        sceneIndex = idx,
                        prompt = promptSpec.prompt
                    )
                    if (file != null) {
                        generatedAiSlides += PauseSlideImage(
                            id = "ai_${sha256Prefix("$normalizedKey#$idx")}",
                            model = file,
                            isAiGenerated = true,
                            caption = promptSpec.caption
                        )
                        workingDeck = workingDeck.copy(
                            slides = interleaveAiSlides(freshBackdropSlides, generatedAiSlides),
                            isGeneratingArt = idx < effectivePrompts.lastIndex
                        )
                        onDeckUpdated(workingDeck)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Log.w(TAG, "AI pause scene #$idx generation failed for '${request.title}': ${t.message}")
                }
            }
        }

        val finalDeck = workingDeck.copy(isGeneratingArt = false)
        if (finalDeck.isAiTrivia || hasEnrichedActorDetails || finalDeck.slides.any { it.isAiGenerated }) {
            deckCache[normalizedKey] = finalDeck
        }
        onDeckUpdated(finalDeck)
    }

    private suspend fun resolveOrGenerateAiSceneFile(
        context: Context,
        contentKey: String,
        sceneIndex: Int,
        prompt: String
    ): File? {
        val dir = File(context.cacheDir, ART_CACHE_DIR).apply { mkdirs() }
        val fileName = "scene_${sha256Prefix("$contentKey#$sceneIndex")}.jpg"
        val target = File(dir, fileName)
        if (target.exists() && target.length() > 1024L) {
            target.setLastModified(System.currentTimeMillis())
            return target
        }

        val bytes = aiManager.generateImage(context, prompt).getOrNull() ?: return null
        if (bytes.size < 512) return null

        target.writeBytes(bytes)
        evictOldArtFiles(dir)
        return target
    }

    private fun evictOldArtFiles(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile } ?: return
        if (files.size <= MAX_CACHED_ART_FILES) return
        files.sortedBy { it.lastModified() }
            .take(files.size - MAX_CACHED_ART_FILES)
            .forEach { runCatching { it.delete() } }
    }

    private fun buildBackdropSlides(urls: List<String>): List<PauseSlideImage> {
        return urls.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .mapIndexed { index, url ->
                PauseSlideImage(
                    id = "backdrop_$index",
                    model = url,
                    isAiGenerated = false
                )
            }
            .toList()
    }

    internal fun interleaveAiSlides(
        backdropSlides: List<PauseSlideImage>,
        aiSlides: List<PauseSlideImage>
    ): List<PauseSlideImage> {
        if (aiSlides.isEmpty()) return backdropSlides
        if (backdropSlides.isEmpty()) return aiSlides

        val result = ArrayList<PauseSlideImage>(backdropSlides.size + aiSlides.size)
        // Put the first AI scene right up front so the viewer sees the AI-generated artwork immediately,
        // then weave any remaining AI scenes gently between TMDB stills.
        result.add(aiSlides.first())
        val remainingAi = aiSlides.drop(1)
        var aiCursor = 0
        for ((idx, backdrop) in backdropSlides.withIndex()) {
            result.add(backdrop)
            if ((idx + 1) % 2 == 0 && aiCursor < remainingAi.size) {
                result.add(remainingAi[aiCursor++])
            }
        }
        while (aiCursor < remainingAi.size) {
            result.add(remainingAi[aiCursor++])
        }
        return result
    }

    private fun mergeNewBackdropSlides(
        existing: List<PauseSlideImage>,
        freshBackdrops: List<PauseSlideImage>
    ): List<PauseSlideImage> {
        val existingModels = existing.map { it.model }.toSet()
        val extras = freshBackdrops.filter { it.model !in existingModels }
        return if (extras.isEmpty()) existing else existing + extras
    }

    // ---------------------------------------------------------------------
    // Prompt construction
    // ---------------------------------------------------------------------

    private fun buildSystemPrompt(): String = """
        You are Nuvio+ Cinema Lounge, a brilliant, witty entertainment storyteller creating pause-screen trivia cards for a living-room TV.
        Generate 8 to 10 bite-sized, genuinely entertaining, accurate, and STRICTLY SPOILER-FREE trivia cards about the movie or TV show, its actors, behind-the-scenes stories, pranks, casting quirks, and craft.
        NEVER spoil plot twists, character deaths, surprise reveals, or endings (especially beyond the current episode).

        Mix all 5 categories generously so the deck feels joyful and alive:
        - DID_YOU_KNOW: Surprising behind-the-scenes or production secret
        - FUN_FACT: Delightful, quirky, lighthearted tidbit
        - HILARIOUS: Funny on-set mishaps, pranks, improvised moments, or absurd casting stories
        - ACTOR_SPOTLIGHT: Fascinating or funny real-life fact about one of the cast members (set subjectName to that actor's exact name)
        - SERIOUSLY_GOOD: Mind-blowing filmmaking craft, hidden detail, cultural milestone, or cinematography gem

        Also create 2 vivid 16:9 widescreen cinematic scene art prompts inspired by the show's atmosphere, iconic setting, and mood (NO text, NO logos, NO watermarks, NO copyrighted title cards — pure painterly/35mm cinematic photography).

        Respond with ONLY valid JSON matching this exact schema:
        {
          "facts": [
            {
              "category": "DID_YOU_KNOW",
              "headline": "Short Punchy Headline (3-7 words)",
              "body": "1-2 crisp, conversational sentences designed to be read comfortably from a couch.",
              "subjectName": "Optional Actor Name or null"
            }
          ],
          "imagePrompts": [
            {
              "prompt": "Detailed 16:9 widescreen cinematic film still prompt capturing the show's world and lighting, 35mm anamorphic lens, no text or watermarks.",
              "caption": "Poetic 3-5 word scene title"
            }
          ]
        }
    """.trimIndent()

    private fun buildUserPrompt(request: PauseTriviaRequest): String = buildString {
        appendLine("Title: ${request.title}")
        request.contentType?.takeIf { it.isNotBlank() }?.let { appendLine("Type: $it") }
        request.year?.takeIf { it.isNotBlank() }?.let { appendLine("Year: $it") }
        if (request.season != null && request.episode != null) {
            appendLine("Currently Watching: Season ${request.season}, Episode ${request.episode}")
        }
        request.episodeTitle?.takeIf { it.isNotBlank() }?.let { appendLine("Episode Title: $it") }
        if (request.genres.isNotEmpty()) {
            appendLine("Genres: ${request.genres.filter { it.isNotBlank() }.joinToString(", ")}")
        }
        request.description?.trim()?.take(MAX_OVERVIEW_CHARS)?.takeIf { it.isNotBlank() }?.let {
            appendLine("Synopsis: $it")
        }
        val castSummary = request.cast
            .take(MAX_CAST_IN_PROMPT)
            .mapNotNull { member ->
                val name = member.name.trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val role = member.character?.trim()?.takeIf { it.isNotEmpty() }
                if (role != null) "$name (as $role)" else name
            }
        if (castSummary.isNotEmpty()) {
            appendLine("Cast: ${castSummary.joinToString(", ")}")
        }
    }.trim()

    private fun buildDefaultImagePrompts(request: PauseTriviaRequest): List<AiImagePrompt> {
        val genreMood = request.genres.take(3).joinToString(", ").ifBlank { "cinematic drama" }
        val episodeHint = request.episodeTitle?.takeIf { it.isNotBlank() }?.let { ", evoking '$it'" }.orEmpty()
        val yearHint = request.year?.takeIf { it.isNotBlank() }?.let { " ($it era aesthetic)" }.orEmpty()
        return listOf(
            AiImagePrompt(
                prompt = "Atmospheric 16:9 widescreen 35mm anamorphic film still inspired by the world and tone of ${request.title}$yearHint$episodeHint, $genreMood mood, golden cinematic lighting, rich depth of field, ultra-detailed photography, no text, no watermarks, no logos.",
                caption = "${request.title} Atmosphere"
            ),
            AiImagePrompt(
                prompt = "Painterly moody widescreen establishing shot capturing the iconic environment and spirit of ${request.title}, $genreMood aesthetic, dramatic volumetric light, film grain, 16:9 cinema frame, zero text or logos.",
                caption = "Behind the Mood"
            )
        )
    }

    // ---------------------------------------------------------------------
    // Robust JSON parsing & actor avatar matching (pure JVM unit-testable)
    // ---------------------------------------------------------------------

    internal fun parseAiTriviaPayload(
        raw: String?,
        cast: List<MetaCastMember>
    ): ParsedAiTriviaPayload {
        if (raw.isNullOrBlank()) return ParsedAiTriviaPayload(emptyList(), emptyList())

        val cleaned = stripCodeFences(raw)
        if (cleaned.isEmpty()) return ParsedAiTriviaPayload(emptyList(), emptyList())

        val root = runCatching { parseJsonLenient(cleaned) }.getOrNull()
            ?: return ParsedAiTriviaPayload(emptyList(), emptyList())

        val factsArray: JSONArray? = when (root) {
            is JSONObject -> root.optJSONArray("facts")
                ?: root.optJSONArray("trivia")
                ?: root.optJSONArray("items")
            is JSONArray -> root
            else -> null
        }

        val promptsArray: JSONArray? = when (root) {
            is JSONObject -> root.optJSONArray("imagePrompts")
                ?: root.optJSONArray("image_prompts")
                ?: root.optJSONArray("images")
                ?: root.optJSONArray("artPrompts")
            else -> null
        }

        val facts = parseFacts(factsArray, cast)
        val prompts = parseImagePrompts(promptsArray)
        return ParsedAiTriviaPayload(facts, prompts)
    }

    private fun parseFacts(array: JSONArray?, cast: List<MetaCastMember>): List<PauseTriviaFact> {
        if (array == null) return emptyList()
        val out = ArrayList<PauseTriviaFact>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val headline = obj.optString("headline").trim()
                .ifEmpty { obj.optString("title").trim() }
            val body = obj.optString("body").trim()
                .ifEmpty { obj.optString("fact").trim() }
                .ifEmpty { obj.optString("text").trim() }
            if (headline.isEmpty() || body.isEmpty()) continue

            val category = parseCategory(obj.optString("category"))
            val rawSubject = obj.optString("subjectName").trim()
                .ifEmpty { obj.optString("subject_name").trim() }
                .ifEmpty { obj.optString("actor").trim() }
            val subjectName = rawSubject.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
            val avatarUrl = subjectName?.let { matchCastAvatar(it, cast) }
                ?: matchCastAvatarFromText("$headline $body", cast)

            out.add(
                PauseTriviaFact(
                    category = category,
                    headline = headline,
                    body = body,
                    subjectName = subjectName,
                    avatarUrl = avatarUrl
                )
            )
        }
        return out
    }

    private fun parseImagePrompts(array: JSONArray?): List<AiImagePrompt> {
        if (array == null) return emptyList()
        val out = ArrayList<AiImagePrompt>(array.length())
        for (i in 0 until array.length()) {
            val item = array.opt(i) ?: continue
            when (item) {
                is JSONObject -> {
                    val prompt = item.optString("prompt").trim()
                    if (prompt.isNotEmpty()) {
                        val caption = item.optString("caption").trim()
                            .takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                        out.add(AiImagePrompt(prompt = prompt, caption = caption))
                    }
                }
                is String -> {
                    val prompt = item.trim()
                    if (prompt.isNotEmpty()) {
                        out.add(AiImagePrompt(prompt = prompt, caption = null))
                    }
                }
            }
        }
        return out
    }

    internal fun parseCategory(raw: String?): TriviaCategory {
        val normalized = raw?.trim()?.uppercase()?.replace('-', '_')?.replace(' ', '_')
        return when (normalized) {
            "DID_YOU_KNOW", "DIDYOUKNOW" -> TriviaCategory.DID_YOU_KNOW
            "FUN_FACT", "FUNFACT" -> TriviaCategory.FUN_FACT
            "HILARIOUS", "FUNNY", "COMEDY", "BLOOPER" -> TriviaCategory.HILARIOUS
            "ACTOR_SPOTLIGHT", "ACTORSPOTLIGHT", "CAST", "ACTOR" -> TriviaCategory.ACTOR_SPOTLIGHT
            "SERIOUSLY_GOOD", "SERIOUSLYGOOD", "CRAFT", "CINEMA", "DEEP_DIVE" -> TriviaCategory.SERIOUSLY_GOOD
            else -> TriviaCategory.DID_YOU_KNOW
        }
    }

    internal fun matchCastAvatar(subjectName: String, cast: List<MetaCastMember>): String? {
        val needle = subjectName.trim().lowercase()
        if (needle.isEmpty() || cast.isEmpty()) return null

        val exact = cast.firstOrNull { it.name.trim().lowercase() == needle }
        val match = exact ?: cast.firstOrNull { member ->
            val name = member.name.trim().lowercase()
            name.isNotEmpty() && (name.contains(needle) || needle.contains(name))
        }
        return match?.photo?.takeIf { it.isNotBlank() }
    }

    private fun matchCastAvatarFromText(text: String, cast: List<MetaCastMember>): String? {
        if (cast.isEmpty() || text.isBlank()) return null
        val lower = text.lowercase()
        return cast.firstOrNull { member ->
            val name = member.name.trim().lowercase()
            name.length >= 4 && !member.photo.isNullOrBlank() && lower.contains(name)
        }?.photo
    }

    private fun stripCodeFences(raw: String): String {
        var s = raw.trim()
        if (s.startsWith("```")) {
            val firstNewline = s.indexOf('\n')
            s = if (firstNewline >= 0) s.substring(firstNewline + 1) else s.removePrefix("```")
            val endFence = s.lastIndexOf("```")
            if (endFence >= 0) {
                s = s.substring(0, endFence)
            }
        }
        return s.trim()
    }

    private fun parseJsonLenient(text: String): Any? {
        val trimmed = text.trim()
        return when {
            trimmed.startsWith("{") -> JSONObject(trimmed)
            trimmed.startsWith("[") -> JSONArray(trimmed)
            else -> {
                val objStart = trimmed.indexOf('{')
                val arrStart = trimmed.indexOf('[')
                when {
                    objStart >= 0 && (arrStart < 0 || objStart < arrStart) -> {
                        val end = trimmed.lastIndexOf('}')
                        if (end > objStart) JSONObject(trimmed.substring(objStart, end + 1)) else null
                    }
                    arrStart >= 0 -> {
                        val end = trimmed.lastIndexOf(']')
                        if (end > arrStart) JSONArray(trimmed.substring(arrStart, end + 1)) else null
                    }
                    else -> null
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Instant local/TMDB fallback facts (zero wait, works offline too)
    // ---------------------------------------------------------------------

    private suspend fun fetchActorDetailsForSpotlight(
        cast: List<MetaCastMember>
    ): Map<Int, PersonDetail> {
        val fetcher = personDetailFetcher ?: return emptyMap()
        val ids = cast.asSequence()
            .mapNotNull { it.tmdbId }
            .distinct()
            .take(4)
            .toList()
        if (ids.isEmpty()) return emptyMap()

        return withTimeoutOrNull(4_500L) {
            coroutineScope {
                ids.map { id ->
                    async {
                        val detail = runCatching { fetcher(id) }.getOrNull()
                        if (detail != null) id to detail else null
                    }
                }.awaitAll().filterNotNull().toMap()
            }
        }.orEmpty()
    }

    private fun buildFallbackFacts(
        request: PauseTriviaRequest,
        personDetailsByTmdbId: Map<Int, PersonDetail> = emptyMap()
    ): List<PauseTriviaFact> {
        val facts = mutableListOf<PauseTriviaFact>()
        val title = request.title.trim().ifEmpty { "Your Show" }
        val year = request.year?.trim()?.takeIf { it.isNotEmpty() }
        val genres = request.genres.map { it.trim() }.filter { it.isNotEmpty() }
        val description = request.description?.trim()?.takeIf { it.isNotEmpty() }

        if (request.season != null && request.episode != null) {
            val epTitle = request.episodeTitle?.trim()?.takeIf { it.isNotEmpty() }
            val epLabel = if (epTitle != null) {
                "Season ${request.season}, Episode ${request.episode} — \"$epTitle\""
            } else {
                "Season ${request.season}, Episode ${request.episode}"
            }
            facts.add(
                PauseTriviaFact(
                    category = TriviaCategory.DID_YOU_KNOW,
                    headline = "Intermission in $title",
                    body = "You're paused on $epLabel. Hit OK or Play anytime to pick up right where you left off."
                )
            )
        } else {
            facts.add(
                PauseTriviaFact(
                    category = TriviaCategory.DID_YOU_KNOW,
                    headline = "Cinema Intermission",
                    body = buildString {
                        append("Taking a breather from $title")
                        if (year != null) append(" ($year)")
                        append(". Press Play or OK whenever you're ready to jump right back in.")
                    }
                )
            )
        }

        request.cast.take(4).forEachIndexed { index, member ->
            if (member.name.trim().isNotEmpty()) {
                val person = member.tmdbId?.let { personDetailsByTmdbId[it] }
                facts.add(
                    buildActorSpotlightFact(
                        member = member,
                        person = person,
                        showTitle = title,
                        index = index
                    )
                )
            }
        }

        if (genres.isNotEmpty()) {
            facts.add(
                PauseTriviaFact(
                    category = TriviaCategory.FUN_FACT,
                    headline = "The Vibe Check",
                    body = "$title blends ${genres.take(3).joinToString(" • ")} — the kind of atmosphere best enjoyed with a fresh snack."
                )
            )
        }

        if (description != null) {
            val snippet = if (description.length > 170) {
                description.take(167).trimEnd() + "…"
            } else {
                description
            }
            facts.add(
                PauseTriviaFact(
                    category = TriviaCategory.SERIOUSLY_GOOD,
                    headline = "Story Snapshot",
                    body = snippet
                )
            )
        }

        return facts
    }

    internal fun buildActorSpotlightFact(
        member: MetaCastMember,
        person: PersonDetail?,
        showTitle: String,
        index: Int
    ): PauseTriviaFact {
        val name = member.name.trim()
        val character = member.character?.trim().orEmpty()
        val headline = if (character.isNotBlank()) "$name as $character" else "Spotlight: $name"
        val avatar = member.photo?.takeIf { it.isNotBlank() }
            ?: person?.profilePhoto?.takeIf { it.isNotBlank() }

        val body: String = if (person != null) {
            val otherCredits = (person.tvCredits + person.movieCredits)
                .map { it.name.trim() }
                .filter { it.isNotBlank() }
                .filter { !it.equals(showTitle, ignoreCase = true) }
                .filter { !it.contains(showTitle, ignoreCase = true) }
                .distinctBy { it.lowercase() }
                .take(3)

            val birthYear = person.birthday
                ?.trim()
                ?.takeIf { it.length >= 4 && it.take(4).all(Char::isDigit) }
                ?.take(4)
            val shortPlace = person.placeOfBirth?.trim()?.takeIf { it.isNotBlank() }
            val bioSentence = extractBioSnippet(person.biography)

            when {
                bioSentence != null -> {
                    if (bioSentence.length < 135 && otherCredits.isNotEmpty()) {
                        "$bioSentence Also known for ${formatTitleList(otherCredits.take(2))}."
                    } else {
                        bioSentence
                    }
                }

                (birthYear != null || shortPlace != null) && otherCredits.isNotEmpty() -> {
                    val origin = when {
                        birthYear != null && shortPlace != null -> "Born in $birthYear in $shortPlace"
                        shortPlace != null -> "Born in $shortPlace"
                        else -> "Born in $birthYear"
                    }
                    "$origin. Beyond $showTitle, also known for ${formatTitleList(otherCredits)}."
                }

                otherCredits.isNotEmpty() -> {
                    val rolePart = if (character.isNotBlank()) "Plays $character in $showTitle. " else ""
                    "${rolePart}Also known for ${formatTitleList(otherCredits)}."
                }

                birthYear != null || shortPlace != null -> {
                    val origin = when {
                        birthYear != null && shortPlace != null -> "Born in $birthYear in $shortPlace"
                        shortPlace != null -> "Born in $shortPlace"
                        else -> "Born in $birthYear"
                    }
                    val rolePart = if (character.isNotBlank()) {
                        " Plays $character in $showTitle."
                    } else {
                        " Part of the cast of $showTitle."
                    }
                    "$origin.$rolePart"
                }

                else -> {
                    if (character.isNotBlank()) {
                        "$name plays $character in $showTitle."
                    } else {
                        "$name is part of the cast of $showTitle."
                    }
                }
            }
        } else {
            when (index) {
                0 -> if (character.isNotBlank()) {
                    "$name leads as $character in $showTitle."
                } else {
                    "$name leads the cast of $showTitle."
                }

                1 -> if (character.isNotBlank()) {
                    "$name co-stars as $character in $showTitle."
                } else {
                    "$name co-stars in $showTitle."
                }

                2 -> if (character.isNotBlank()) {
                    "$name is part of the cast as $character in $showTitle."
                } else {
                    "$name is part of the cast of $showTitle."
                }

                else -> if (character.isNotBlank()) {
                    "$name appears as $character in $showTitle."
                } else {
                    "$name appears in $showTitle."
                }
            }
        }

        return PauseTriviaFact(
            category = TriviaCategory.ACTOR_SPOTLIGHT,
            headline = headline,
            body = body,
            subjectName = name,
            avatarUrl = avatar
        )
    }

    internal fun extractBioSnippet(biography: String?): String? {
        val normalized = biography
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val sentenceBoundary = Regex("[.!?](?:\\s|$)")
        val matchingEnd = sentenceBoundary.findAll(normalized)
            .map { it.range.first + 1 }
            .firstOrNull { it in 35..185 }
        if (matchingEnd != null) {
            return normalized.substring(0, matchingEnd).trim()
        }

        if (normalized.length <= 185) {
            return normalized.takeIf { it.length >= 35 }
        }

        val target = 175
        val cut = normalized.lastIndexOf(' ', target).takeIf { it > 0 } ?: target
        val truncated = normalized.substring(0, cut).trimEnd(' ', ',', ';', ':', '-', '—')
        return if (truncated.isNotEmpty()) "$truncated…" else null
    }

    private fun formatTitleList(titles: List<String>): String {
        return when (titles.size) {
            0 -> ""
            1 -> titles[0]
            2 -> "${titles[0]} and ${titles[1]}"
            else -> "${titles.dropLast(1).joinToString(", ")}, and ${titles.last()}"
        }
    }

    private fun sha256Prefix(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
