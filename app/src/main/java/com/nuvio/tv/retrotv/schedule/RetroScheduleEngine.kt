package com.nuvio.tv.retrotv.schedule

import com.nuvio.tv.retrotv.model.RetroClip
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone

enum class RetroDaypart(val displayLabel: String) {
    EARLY_MORNING("Early Morning"),
    MORNING("Morning"),
    MIDDAY("Midday"),
    AFTERSCHOOL("After School"),
    EVENING("Evening"),
    PRIME("Prime Time"),
    LATE_NIGHT("Late Night"),
    OVERNIGHT("Overnight")
}

data class TimewarpYearPlan(
    val year: Int,
    val daypartLabel: String,
    val culturalBulletins: List<String>,
    val isSimulatedMarker: String = "TIMEWARP • SIMULATED DATE / ARCHIVE"
)

data class MallStoreZone(
    val id: String,
    val name: String,
    val floor: String,
    val hoursLabel: String,
    val tagline: String,
    val accentHex: Long,
    val themeKeywords: List<String>
)

data class SickDayBlock(
    val label: String,
    val daypart: RetroDaypart,
    val description: String,
    val familySafeOnly: Boolean
)

data class SitcomverseTheme(
    val id: String,
    val title: String,
    val subtitle: String,
    val rationale: String,
    val keywords: List<String>,
    val accentHex: Long
)

data class HindsightClubDaypart(
    val id: String,
    val title: String,
    val subtitle: String,
    val bpmRange: String,
    val palettePrimaryHex: Long,
    val paletteAccentHex: Long,
    val preferredGenres: List<String>
)

data class ChannelZeroIdentity(
    val id: String,
    val callSign: String,
    val title: String,
    val tagline: String,
    val colorwayPrimaryHex: Long,
    val colorwayAccentHex: Long,
    val sourcePoolKey: String,
    val daypartNote: String
)

data class OtherChannelAlternative(
    val slotLabel: String,
    val networkTag: String,
    val eraYear: Int,
    val programTitle: String,
    val genre: String,
    val clipIndexHint: Int,
    val isVerifiedPlayable: Boolean,
    val lineupBadge: String = "ERA-INSPIRED ALTERNATIVE LINEUP"
)

data class MidnightSocietyMood(
    val isAfterSunset: Boolean,
    val label: String,
    val hostIntroLine: String
)

data class SevenDayScheduleEntry(
    val dayOffset: Int,
    val atlanticEpochDay: Long,
    val channelId: String,
    val leadClipId: String,
    val leadTitle: String,
    val daypartSummary: String,
    val isSimulatedLabel: Boolean
)

/**
 * Deterministic Atlantic-time (`America/Halifax`) daypart, station identity, and 7-day
 * schedule engine layered cleanly alongside [BroadcastClockEngine].
 */
object RetroScheduleEngine {

    val ATLANTIC_TZ: TimeZone = TimeZone.getTimeZone("America/Halifax")
    private const val DAY_MS = 86_400_000L

    fun atlanticEpochDay(nowMs: Long, tz: TimeZone = ATLANTIC_TZ): Long {
        val offsetMs = tz.getOffset(nowMs).toLong()
        return Math.floorDiv(nowMs + offsetMs, DAY_MS)
    }

    fun atlanticHour(nowMs: Long, tz: TimeZone = ATLANTIC_TZ): Int {
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMs }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun atlanticDayOfWeek(nowMs: Long, tz: TimeZone = ATLANTIC_TZ): Int {
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMs }
        return cal.get(Calendar.DAY_OF_WEEK)
    }

    fun resolveDaypart(nowMs: Long, tz: TimeZone = ATLANTIC_TZ): RetroDaypart {
        return when (atlanticHour(nowMs, tz)) {
            in 0..4 -> RetroDaypart.OVERNIGHT
            in 5..7 -> RetroDaypart.EARLY_MORNING
            in 8..10 -> RetroDaypart.MORNING
            in 11..13 -> RetroDaypart.MIDDAY
            in 14..16 -> RetroDaypart.AFTERSCHOOL
            in 17..19 -> RetroDaypart.EVENING
            in 20..22 -> RetroDaypart.PRIME
            else -> RetroDaypart.LATE_NIGHT
        }
    }

    // -----------------------------------------------------------------------
    // CH 25 | TIMEWARP (1990..2005, 75% biased to 1992..1999)
    // -----------------------------------------------------------------------

    private val TIMEWARP_FACTS: Map<Int, List<String>> = mapOf(
        1990 to listOf(
            "Twin Peaks debuted on network television in April 1990.",
            "The Hubble Space Telescope launched into orbit aboard Discovery in April 1990.",
            "The Fresh Prince of Bel-Air premiered in September 1990.",
            "Handheld gaming boomed as the Game Boy swept living rooms and schoolyards."
        ),
        1991 to listOf(
            "The Super Nintendo Entertainment System launched in North America in August 1991.",
            "The first public World Wide Web pages went online in August 1991.",
            "Team Canada won the 1991 Canada Cup hockey tournament in September.",
            "Nirvana's Nevermind arrived in record shops in September 1991."
        ),
        1992 to listOf(
            "The Toronto Blue Jays captured their first World Series title in October 1992.",
            "Are You Afraid of the Dark? debuted on YTV and Nickelodeon in 1992.",
            "The 1992 Summer Olympics brought global coverage from Barcelona.",
            "The first SMS text message was transmitted in December 1992."
        ),
        1993 to listOf(
            "Joe Carter's home run sealed back-to-back World Series titles for Toronto in 1993.",
            "Jurassic Park packed movie theatres worldwide in June 1993.",
            "The X-Files premiered in September 1993, filmed in Vancouver, BC.",
            "Frasier debuted on NBC in September 1993."
        ),
        1994 to listOf(
            "Friends premiered on NBC in September 1994.",
            "ReBoot, the first half-hour computer-animated TV series, premiered on YTV in 1994.",
            "The Channel Tunnel opened between England and France in May 1994.",
            "PlayStation launched in Japan in December 1994."
        ),
        1995 to listOf(
            "Windows 95 launched in August 1995 with midnight retail lineups across Canada.",
            "Toy Story opened in November 1995 as the first feature-length CG animated film.",
            "Goosebumps debuted on YTV and Fox Kids in October 1995.",
            "The DVD optical disc specification was finalized in September 1995."
        ),
        1996 to listOf(
            "Canada introduced the two-dollar coin — the Toonie — in February 1996.",
            "The Nintendo 64 launched in North America in September 1996.",
            "Donovan Bailey won Olympic 100m gold for Canada in Atlanta in July 1996.",
            "Sabrina the Teenage Witch premiered in September 1996."
        ),
        1997 to listOf(
            "The Confederation Bridge linking New Brunswick and Prince Edward Island opened in May 1997.",
            "Mars Pathfinder and the Sojourner rover landed on Mars in July 1997.",
            "Titanic opened in theatres in December 1997.",
            "Buffy the Vampire Slayer debuted on television in March 1997."
        ),
        1998 to listOf(
            "Will & Grace premiered on NBC in September 1998.",
            "Apple introduced the translucent Bondi Blue iMac G3 in August 1998.",
            "Google was founded in September 1998.",
            "The Nagano Winter Olympics introduced women's ice hockey to the Olympic program."
        ),
        1999 to listOf(
            "The House Hippo media-literacy PSA debuted on Canadian television in 1999.",
            "Research In Motion introduced the first BlackBerry pager in Waterloo, Ontario.",
            "The Matrix reshaped sci-fi cinema in March 1999.",
            "SpongeBob SquarePants premiered in May 1999."
        ),
        2000 to listOf(
            "The PlayStation 2 launched across North America in October 2000.",
            "The Sydney Summer Olympics aired across Canadian prime time in September 2000.",
            "Broadband cable internet began replacing 56k dial-up modems in Canadian homes.",
            "Malcolm in the Middle debuted in January 2000."
        ),
        2001 to listOf(
            "Wikipedia launched online in January 2001.",
            "Apple unveiled the first iPod with 5 GB of storage in October 2001.",
            "Nintendo GameCube and Xbox both launched in North America in November 2001.",
            "The Lord of the Rings: The Fellowship of the Ring opened in December 2001."
        ),
        2002 to listOf(
            "Team Canada swept Olympic men's and women's hockey gold in Salt Lake City.",
            "Euro banknotes and coins entered circulation in January 2002.",
            "Spider-Man swung into theatres in May 2002.",
            "Portable MP3 players and burned CD-Rs became car-stereo staples."
        ),
        2003 to listOf(
            "The iTunes Music Store launched in April 2003.",
            "Finding Nemo opened in theatres in May 2003.",
            "Buffy the Vampire Slayer aired its series finale in May 2003.",
            "Corner Gas began production in Saskatchewan ahead of its Canadian TV debut."
        ),
        2004 to listOf(
            "Corner Gas premiered on CTV in January 2004.",
            "Friends and Frasier both aired their landmark series finales in May 2004.",
            "The Incredibles opened in November 2004.",
            "Nintendo DS launched in North America in November 2004."
        ),
        2005 to listOf(
            "YouTube launched publicly in 2005, transforming online video forever.",
            "The Xbox 360 kicked off the HD console generation in November 2005.",
            "Doctor Who returned to television screens in March 2005.",
            "Dancefloors in Fredericton spun mid-2000s house, electro, and pop remixes."
        )
    )

    fun resolveTimewarpYear(
        nowMs: Long,
        overrideYear: Int? = null,
        tz: TimeZone = ATLANTIC_TZ
    ): TimewarpYearPlan {
        val year = overrideYear?.coerceIn(1990, 2005) ?: run {
            val day = atlanticEpochDay(nowMs, tz)
            val hash = ((day * 2654435761L) xor ((day * 2654435761L) ushr 32)).toInt()
            val bucket = Math.floorMod(hash, 100)
            if (bucket < 75) {
                1992 + Math.floorMod(hash ushr 8, 8)
            } else {
                when (val idx = Math.floorMod(hash ushr 8, 8)) {
                    0 -> 1990
                    1 -> 1991
                    else -> 2000 + (idx - 2)
                }
            }
        }
        val daypart = resolveDaypart(nowMs, tz)
        val isWeekend = atlanticDayOfWeek(nowMs, tz).let { it == Calendar.SATURDAY || it == Calendar.SUNDAY }
        val rhythmLabel = when (daypart) {
            RetroDaypart.EARLY_MORNING, RetroDaypart.MORNING ->
                if (isWeekend) "WEEKEND MORNING CARTOONS & COFFEE" else "AM NEWS & COFFEE DESK"
            RetroDaypart.MIDDAY -> "DAYTIME CABLE ARCHIVE"
            RetroDaypart.AFTERSCHOOL -> "AFTER-SCHOOL YOUTH BLOCK"
            RetroDaypart.EVENING, RetroDaypart.PRIME -> "EVENING ENTERTAINMENT"
            RetroDaypart.LATE_NIGHT, RetroDaypart.OVERNIGHT -> "LATE NIGHT ANALOG ARCHIVE"
        }
        return TimewarpYearPlan(
            year = year,
            daypartLabel = "$rhythmLabel • $year",
            culturalBulletins = TIMEWARP_FACTS[year].orEmpty()
        )
    }

    // -----------------------------------------------------------------------
    // CH 40 | THE MALL (Original 1996 Canadian Virtual Shopping Mall)
    // -----------------------------------------------------------------------

    val MALL_ZONES: List<MallStoreZone> = listOf(
        MallStoreZone(
            id = "food_court",
            name = "Food Court Atrium",
            floor = "Level 1 • South Skylight",
            hoursLabel = "10 AM – 12 PM",
            tagline = "Neon palm planters, fountain mist & forgotten 90s snack counters",
            accentHex = 0xFF26A69AL,
            themeKeywords = listOf("food", "mall", "court", "snack", "eat", "tucson")
        ),
        MallStoreZone(
            id = "toy_store",
            name = "Wonderland Toy Emporium",
            floor = "Level 1 • East Wing",
            hoursLabel = "12 PM – 2 PM",
            tagline = "Board games, plush walls & demo cartridge kiosks",
            accentHex = 0xFFE91E63L,
            themeKeywords = listOf("toy", "game", "kids", "zellers", "play")
        ),
        MallStoreZone(
            id = "record_shop",
            name = "Disc & Cassette Loft",
            floor = "Level 2 • Mezzanine",
            hoursLabel = "2 PM – 4 PM",
            tagline = "Listening booths, CD longboxes & 90s music culture",
            accentHex = 0xFF8E24AAL,
            themeKeywords = listOf("music", "record", "sam", "cd", "cassette")
        ),
        MallStoreZone(
            id = "electronics",
            name = "Circuit Plaza Electronics",
            floor = "Level 2 • North Concourse",
            hoursLabel = "4 PM – 6 PM",
            tagline = "Walkmans, Hi8 camcorders, 4-head VCRs & beige PCs",
            accentHex = 0xFF00ACC1L,
            themeKeywords = listOf("electronic", "computer", "vcr", "radio", "tech", "gadget")
        ),
        MallStoreZone(
            id = "cinema_lobby",
            name = "Six-Plex Cinema Lobby",
            floor = "Level 2 • West Marquee",
            hoursLabel = "6 PM – 8 PM",
            tagline = "Velvet ropes, neon carpet & coming attractions",
            accentHex = 0xFFAD1457L,
            themeKeywords = listOf("cinema", "movie", "trailer", "arcade", "theatre")
        ),
        MallStoreZone(
            id = "fashion_photo",
            name = "Fashion Aisle & Photo Booth",
            floor = "Level 1 • Center Court",
            hoursLabel = "8 PM – 9 PM",
            tagline = "90s window displays, pastel glass blocks & four-pose strips",
            accentHex = 0xFFBA68C8L,
            themeKeywords = listOf("fashion", "department", "eaton", "sears", "store", "vintage")
        ),
        MallStoreZone(
            id = "quiet_concourse",
            name = "Quiet Concourse After Closing",
            floor = "All Levels • Security Gate",
            hoursLabel = "9 PM – 10 AM",
            tagline = "Rolling steel gates, echoing fountains & incandescent night lights",
            accentHex = 0xFF4DB6ACL,
            themeKeywords = listOf("dead mall", "abandoned", "closing", "vintage", "retro", "mall")
        )
    )

    fun resolveMallStore(
        nowMs: Long,
        overrideIndex: Int? = null,
        tz: TimeZone = ATLANTIC_TZ
    ): MallStoreZone {
        if (overrideIndex != null) {
            return MALL_ZONES[Math.floorMod(overrideIndex, MALL_ZONES.size)]
        }
        val idx = when (atlanticHour(nowMs, tz)) {
            10, 11 -> 0
            12, 13 -> 1
            14, 15 -> 2
            16, 17 -> 3
            18, 19 -> 4
            20 -> 5
            else -> 6
        }
        return MALL_ZONES[idx]
    }

    // -----------------------------------------------------------------------
    // CH 42 | SICK DAY (Dayparted Weekday Daytime Cable)
    // -----------------------------------------------------------------------

    val SICK_DAY_BLOCKS: List<SickDayBlock> = listOf(
        SickDayBlock("9 AM Classic Game Shows", RetroDaypart.MORNING, "Buzzers, showcases & vintage morning trivia", true),
        SickDayBlock("11 AM Barker Era Price Is Right", RetroDaypart.MIDDAY, "Come on down — classic Bob Barker pricing games", true),
        SickDayBlock("1 PM Daytime Talk & Soaps", RetroDaypart.AFTERSCHOOL, "Sally Jessy Raphael, afternoon talk & daytime drama", false),
        SickDayBlock("4 PM Comfort TV Reruns", RetroDaypart.EVENING, "Blanket-on-the-couch afternoon classics", true),
        SickDayBlock("8 PM Nostalgia Wind-Down", RetroDaypart.PRIME, "Gentle retro games & warm evening throwbacks", true)
    )

    fun resolveSickDayBlock(
        nowMs: Long,
        familyMode: Boolean,
        tz: TimeZone = ATLANTIC_TZ
    ): SickDayBlock {
        val hour = atlanticHour(nowMs, tz)
        val block = when (hour) {
            in 7..10 -> SICK_DAY_BLOCKS[0]
            in 11..12 -> SICK_DAY_BLOCKS[1]
            in 13..15 -> SICK_DAY_BLOCKS[2]
            in 16..19 -> SICK_DAY_BLOCKS[3]
            else -> SICK_DAY_BLOCKS[4]
        }
        return if (familyMode && !block.familySafeOnly) {
            block.copy(
                label = "1 PM Family Daytime Classics",
                description = "Family Mode active — classic game shows & wholesome daytime reruns",
                familySafeOnly = true
            )
        } else {
            block
        }
    }

    // -----------------------------------------------------------------------
    // CH 39 | MIDNIGHT SOCIETY (Daytime Light/Eerie vs Campfire Night)
    // -----------------------------------------------------------------------

    fun resolveMidnightSocietyMood(nowMs: Long, tz: TimeZone = ATLANTIC_TZ): MidnightSocietyMood {
        val hour = atlanticHour(nowMs, tz)
        val isNight = hour >= 18 || hour < 5
        return if (isNight) {
            MidnightSocietyMood(
                isAfterSunset = true,
                label = "CAMPFIRE HOUR • AFTER SUNSET",
                hostIntroLine = "Submitted for your late-night viewing: grab a flashlight and pull up a log — classic 90s chills ahead."
            )
        } else {
            MidnightSocietyMood(
                isAfterSunset = false,
                label = "DAYLIGHT MYSTERIES • EERIE MATINEE",
                hostIntroLine = "The good kind of scary — classic 1990s Goosebumps and Are You Afraid of the Dark? adventures."
            )
        }
    }

    // -----------------------------------------------------------------------
    // CH 43 | SITCOMVERSE (16 Rotating Non-Christmas Marathon Themes)
    // -----------------------------------------------------------------------

    val SITCOMVERSE_THEMES: List<SitcomverseTheme> = listOf(
        SitcomverseTheme("vacation_disasters", "Vacation Disasters", "Trips that went hilariously sideways", "Passport mishaps, bad resorts, and memorable getaways across classic sitcom worlds.", listOf("vacation", "beach", "trip", "vegas", "london", "travel"), 0xFFFFB300L),
        SitcomverseTheme("dinner_parties", "Dinner Parties & Kitchen Chaos", "Pass the casserole", "High-stakes hosting, culinary disasters, and unforgettable table banter.", listOf("dinner", "thanksgiving", "cooking", "chef", "food", "party"), 0xFFE53935L),
        SitcomverseTheme("road_trips", "Road Trips & Detours", "Are we there yet?", "Wrong turns, cramped back seats, and roadside comedy.", listOf("road", "car", "trip", "drive", "travel"), 0xFF7E57C2L),
        SitcomverseTheme("wedding_disasters", "Wedding Disasters", "Something old, something sideways", "Runaway vows, cake drama, and iconic sitcom receptions.", listOf("wedding", "bride", "marry", "proposal", "groom"), 0xFFEC407AL),
        SitcomverseTheme("hotel_cabin", "Hotel & Cabin Adventures", "Check-in chaos", "Shared suites, creaky cabins, and weekend escapes.", listOf("hotel", "cabin", "room", "suite", "getaway"), 0xFF29B6F6L),
        SitcomverseTheme("halloween_nights", "Halloween Spooktacular", "Costumes & harmless scares (No Xmas!)", "Classic October sitcom hijinks, haunted apartments, and outrageous costumes.", listOf("halloween", "ghost", "costume", "spooky", "witch"), 0xFFFF7043L),
        SitcomverseTheme("early_guest_stars", "Guest Stars Before They Were Famous", "Wait — is that who I think it is?", "Spot breakout cameos and unforgettable one-episode appearances.", listOf("guest", "cameo", "star", "celebrity"), 0xFF26A69AL),
        SitcomverseTheme("comfort_classics", "Ultimate Comfort Television", "Cozy living-room favorites", "Warm banter, familiar couches, and guaranteed laughs.", listOf("comfort", "cozy", "classic", "funny", "best"), 0xFFFFCA28L),
        SitcomverseTheme("queer_diva_icons", "Queer Pop-Culture & Diva Icons", "Sharp wit & fabulous energy", "Will & Grace, Golden Girls, The Nanny, and iconic camp comedy moments.", listOf("will & grace", "karen", "jack", "golden girls", "diva", "nanny", "queer_diva"), 0xFFE040FBL),
        SitcomverseTheme("workplace_antics", "Outrageous Workplace Antics", "Clocking in for chaos", "Coffee-shop shifts, radio booths, and eccentric bosses.", listOf("work", "boss", "office", "job", "workplace"), 0xFF42A5F5L),
        SitcomverseTheme("family_visiting", "When Family Drops By", "Hide the good china", "Surprise visits from parents, siblings, and eccentric relatives.", listOf("family", "mom", "dad", "mother", "sister", "brother"), 0xFF66BB6AL),
        SitcomverseTheme("snowed_in", "Snowed In (Zero Christmas)", "Blizzards, blackouts & cabin fever", "Stuck indoors during a storm — pure sitcom banter, no holiday specials.", listOf("snow", "storm", "blackout", "stuck", "snowed_in"), 0xFF4DD0E1L),
        SitcomverseTheme("underrated_gems", "Iconic Underrated Gems", "Deep-cut fan favorites", "B-plot masterpieces and episodes worth a fresh rewatch.", listOf("classic", "best", "moments", "funny"), 0xFFAB47BCL),
        SitcomverseTheme("mid_90s_capsule", "Mid-90s Prime Time Capsule", "Peak 1994–1998 comedy", "Cordless phones, big sweaters, and Thursday-night energy.", listOf("1994", "1995", "1996", "1997", "90s"), 0xFFFFA726L),
        SitcomverseTheme("big_city_nights", "Big City Nights", "New York, Seattle & Miami", "Apartment hallways, rainy skylines, and late-night cheesecakes.", listOf("friends", "frasier", "will", "nanny", "golden"), 0xFF5C6BC0L),
        SitcomverseTheme("sunday_cozy", "Rainy Sunday Comfort Block", "Easy-watching marathon", "Low-stress laughter tailored for shared couch viewing.", listOf("cozy", "comfort", "laugh", "wholesome"), 0xFF26C6DAL)
    )

    fun resolveDailySitcomverseTheme(
        nowMs: Long,
        themeOffset: Int = 0,
        tz: TimeZone = ATLANTIC_TZ
    ): SitcomverseTheme {
        val day = atlanticEpochDay(nowMs, tz)
        val idx = Math.floorMod(day + themeOffset.toLong(), SITCOMVERSE_THEMES.size.toLong()).toInt()
        return SITCOMVERSE_THEMES[idx]
    }

    // -----------------------------------------------------------------------
    // CH 45 | HINDSIGHT AFTER HOURS (Atlantic-Time DJ Hindsight Dayparts)
    // -----------------------------------------------------------------------

    val HINDSIGHT_DAYPARTS: List<HindsightClubDaypart> = listOf(
        HindsightClubDaypart(
            id = "pre_drinks",
            title = "PRE-DRINKS",
            subtitle = "6 PM – 8 PM Atlantic • Upbeat Vocal House & Warm-Up Grooves",
            bpmRange = "118–124 BPM",
            palettePrimaryHex = 0xFF2B1055L,
            paletteAccentHex = 0xFFFF3366L,
            preferredGenres = listOf("vocal house", "nu-disco", "dance pop", "upbeat")
        ),
        HindsightClubDaypart(
            id = "divas_remixed",
            title = "DIVAS REMIXED",
            subtitle = "8 PM – 10 PM Atlantic • Singable Club Anthems & Queer Pop Classics",
            bpmRange = "124–128 BPM",
            palettePrimaryHex = 0xFF3A0CA3L,
            paletteAccentHex = 0xFFFF2E97L,
            preferredGenres = listOf("diva", "pop remix", "dance", "club anthem", "kylie", "madonna", "cher", "whitney")
        ),
        HindsightClubDaypart(
            id = "hindsight_club_hour",
            title = "HINDSIGHT CLUB HOUR",
            subtitle = "10 PM – 12 AM Atlantic • Peak-Time 2005–2015 Fredericton Club Energy",
            bpmRange = "126–130 BPM",
            palettePrimaryHex = 0xFF1A0B2EL,
            paletteAccentHex = 0xFF00D4FFL,
            preferredGenres = listOf("hindsight", "club", "electro house", "progressive", "boom", "dance")
        ),
        HindsightClubDaypart(
            id = "deep_progressive",
            title = "DEEP & PROGRESSIVE",
            subtitle = "12 AM – 2 AM Atlantic • Hypnotic Basslines & Late-Night Builders",
            bpmRange = "122–128 BPM",
            palettePrimaryHex = 0xFF0B132BL,
            paletteAccentHex = 0xFF3A86FFL,
            preferredGenres = listOf("deep house", "progressive", "melodic", "trance")
        ),
        HindsightClubDaypart(
            id = "dirty_electro",
            title = "DIRTY ELECTRO / UNDERGROUND",
            subtitle = "2 AM – 6 AM Atlantic • Gritty Synths & After-Hours Warehouse Sets",
            bpmRange = "128–132 BPM",
            palettePrimaryHex = 0xFF14071CL,
            paletteAccentHex = 0xFFFF1744L,
            preferredGenres = listOf("electro", "underground", "tech house", "fidget", "remix")
        ),
        HindsightClubDaypart(
            id = "sunday_morning_after",
            title = "SUNDAY MORNING AFTER",
            subtitle = "Sunday Daytime Atlantic • Smooth Chillout, Balearic & Downtempo",
            bpmRange = "95–116 BPM",
            palettePrimaryHex = 0xFF161B33L,
            paletteAccentHex = 0xFF64DFDFL,
            preferredGenres = listOf("chill", "downtempo", "lounge", "acoustic", "soulful")
        )
    )

    fun resolveHindsightDaypart(nowMs: Long, tz: TimeZone = ATLANTIC_TZ): HindsightClubDaypart {
        val hour = atlanticHour(nowMs, tz)
        val dow = atlanticDayOfWeek(nowMs, tz)
        if (dow == Calendar.SUNDAY && hour in 7..17) {
            return HINDSIGHT_DAYPARTS[5] // Sunday Morning After
        }
        return when (hour) {
            in 18..19 -> HINDSIGHT_DAYPARTS[0] // Pre-Drinks
            in 20..21 -> HINDSIGHT_DAYPARTS[1] // Divas Remixed
            in 22..23 -> HINDSIGHT_DAYPARTS[2] // Hindsight Club Hour
            in 0..1 -> HINDSIGHT_DAYPARTS[3]   // Deep & Progressive
            in 2..6 -> HINDSIGHT_DAYPARTS[4]   // Dirty Electro / Underground
            else -> HINDSIGHT_DAYPARTS[0]      // Daytime warm-up preview -> Pre-Drinks
        }
    }

    // -----------------------------------------------------------------------
    // CH 93 | CHANNEL ZERO (9 Pre-Reviewed Autonomous Daily Mini-Networks)
    // -----------------------------------------------------------------------

    val CHANNEL_ZERO_IDENTITIES: List<ChannelZeroIdentity> = listOf(
        ChannelZeroIdentity("cz_late_comedy", "Z-LAF", "Signal 93: Comedy Underground", "Sketch gems, variety outtakes & classic stand-up nights", 0xFF1E1B4BL, 0xFFFACC15L, "comedy", "Late-Night Comedy Special"),
        ChannelZeroIdentity("cz_music_culture", "Z-BEAT", "Cable Beat: Music Culture Bulletin", "Retro pop interviews, studio histories & era culture", 0xFF3B0764L, 0xFFEC4899L, "music_culture", "Pop & Music Culture Showcase"),
        ChannelZeroIdentity("cz_daytime_rewind", "Z-DAY", "Daytime Classics Rewind", "Vintage studio audiences, game wheels & cozy reruns", 0xFF134E4AL, 0xFFFDE047L, "daytime", "Nostalgic Daytime Mini-Network"),
        ChannelZeroIdentity("cz_preview_theatre", "Z-PREV", "Preview Theatre 93", "Coming attractions, VHS reels & cinema nostalgia", 0xFF1E3A8AL, 0xFFFB923CL, "previews", "Movie Preview & Trailer Desk"),
        ChannelZeroIdentity("cz_atlantic_capsule", "Z-ATL", "Atlantic Time Capsule", "Canadian broadcasts, Heritage stories & Maritime memories", 0xFF7F1D1DL, 0xFFFCA5A5L, "canadian", "Canadian Archive Showcase"),
        ChannelZeroIdentity("cz_studio_history", "Z-DOC", "Studio History Night", "Behind the cameras with creators, writers & cast legends", 0xFF292524L, 0xFFF59E0BL, "backlot", "TV History & Oral Archive"),
        ChannelZeroIdentity("cz_nfb_atelier", "Z-FILM", "Maple Leaf Film Atelier", "Curated short animation & Canadian documentary treasures", 0xFF14532DL, 0xFFBBF7D0L, "nfb", "Canadian Film Showcase"),
        ChannelZeroIdentity("cz_analog_lab", "Z-LAB", "Midnight Analog Lab", "Retro computing, vintage malls & 1990s tech forecasts", 0xFF0F172AL, 0xFF38BDF8L, "analog_tech", "Analog Cable Experiment"),
        ChannelZeroIdentity("cz_afterschool_club", "Z-CLUB", "Clubhouse Rewind 93", "Classic 90s animation blocks & after-school energy", 0xFF4C1D95L, 0xFF4ADE80L, "cartoons", "After-School Throwback")
    )

    fun resolveChannelZero(
        nowMs: Long,
        overrideId: String? = null,
        tz: TimeZone = ATLANTIC_TZ
    ): Pair<ChannelZeroIdentity, ChannelZeroIdentity> {
        val day = atlanticEpochDay(nowMs, tz)
        val defaultIdx = Math.floorMod(day * 3L + 5L, CHANNEL_ZERO_IDENTITIES.size.toLong()).toInt()
        val today = overrideId?.let { id ->
            CHANNEL_ZERO_IDENTITIES.firstOrNull { it.id == id }
        } ?: CHANNEL_ZERO_IDENTITIES[defaultIdx]
        val tomorrowIdx = Math.floorMod((day + 1L) * 3L + 5L, CHANNEL_ZERO_IDENTITIES.size.toLong()).toInt()
        val tomorrow = CHANNEL_ZERO_IDENTITIES[tomorrowIdx]
        return today to tomorrow
    }

    // -----------------------------------------------------------------------
    // CH 94 | THE OTHER CHANNEL (4-Channel Era-Inspired Alternative Grid)
    // -----------------------------------------------------------------------

    fun buildOtherChannelGrid(
        channelClips: List<RetroClip>,
        nowMs: Long,
        tz: TimeZone = ATLANTIC_TZ
    ): List<OtherChannelAlternative> {
        val day = atlanticEpochDay(nowMs, tz)
        val hour = atlanticHour(nowMs, tz)
        val baseYear = 1992 + Math.floorMod(day, 8L).toInt()
        val slotLabels = listOf(
            "NETWORK A • CBC-ERA",
            "NETWORK B • CTV-ERA",
            "NETWORK C • GLOBAL-ERA",
            "NETWORK D • SPECIALTY CABLE"
        )
        val genres = listOf("Canadian Archive", "90s Comedy & Culture", "Tech & Documentary", "Animation & Retro Ads")

        if (channelClips.isEmpty()) {
            return slotLabels.indices.map { i ->
                OtherChannelAlternative(
                    slotLabel = slotLabels[i],
                    networkTag = "ALT-${i + 1}",
                    eraYear = baseYear,
                    programTitle = "Era-Inspired Archive Slot ${i + 1}",
                    genre = genres[i],
                    clipIndexHint = 0,
                    isVerifiedPlayable = false
                )
            }
        }

        val stride = (channelClips.size / 4).coerceAtLeast(1)
        val baseOffset = Math.floorMod(day + hour.toLong(), channelClips.size.toLong()).toInt()
        return slotLabels.indices.map { i ->
            val idx = Math.floorMod(baseOffset + i * stride, channelClips.size)
            val clip = channelClips[idx]
            OtherChannelAlternative(
                slotLabel = slotLabels[i],
                networkTag = "CH-ALT ${i + 1}",
                eraYear = clip.eraYear ?: baseYear,
                programTitle = clip.title,
                genre = genres[i],
                clipIndexHint = idx,
                isVerifiedPlayable = true
            )
        }
    }

    // -----------------------------------------------------------------------
    // Persistent 7-Day Deterministic Schedule Snapshot (Reflection-Free JSON)
    // -----------------------------------------------------------------------

    fun buildSevenDaySchedule(
        channelId: String,
        clips: List<RetroClip>,
        startMs: Long = System.currentTimeMillis(),
        isSimulatedLabel: Boolean = false,
        tz: TimeZone = ATLANTIC_TZ
    ): List<SevenDayScheduleEntry> {
        if (clips.isEmpty()) return emptyList()
        val startDay = atlanticEpochDay(startMs, tz)
        val channelHash = (channelId.hashCode().toLong() and 0x7FFFFFFFL)
        return (0 until 7).map { offset ->
            val targetDay = startDay + offset
            val idx = Math.floorMod(targetDay * 7L + channelHash, clips.size.toLong()).toInt()
            val lead = clips[idx]
            SevenDayScheduleEntry(
                dayOffset = offset,
                atlanticEpochDay = targetDay,
                channelId = channelId,
                leadClipId = lead.youtubeId,
                leadTitle = lead.title,
                daypartSummary = "Day +$offset • ${lead.yearTag} • ${lead.contentType.name}",
                isSimulatedLabel = isSimulatedLabel
            )
        }
    }

    fun serializeSchedule(entries: List<SevenDayScheduleEntry>): String {
        val root = JSONObject()
        root.put("version", 1)
        val arr = JSONArray()
        for (e in entries) {
            val obj = JSONObject()
            obj.put("dayOffset", e.dayOffset)
            obj.put("atlanticEpochDay", e.atlanticEpochDay)
            obj.put("channelId", e.channelId)
            obj.put("leadClipId", e.leadClipId)
            obj.put("leadTitle", e.leadTitle)
            obj.put("daypartSummary", e.daypartSummary)
            obj.put("isSimulatedLabel", e.isSimulatedLabel)
            arr.put(obj)
        }
        root.put("entries", arr)
        return root.toString()
    }

    fun deserializeSchedule(json: String): List<SevenDayScheduleEntry> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("entries") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    SevenDayScheduleEntry(
                        dayOffset = obj.optInt("dayOffset", 0),
                        atlanticEpochDay = obj.optLong("atlanticEpochDay", 0L),
                        channelId = obj.optString("channelId", ""),
                        leadClipId = obj.optString("leadClipId", ""),
                        leadTitle = obj.optString("leadTitle", ""),
                        daypartSummary = obj.optString("daypartSummary", ""),
                        isSimulatedLabel = obj.optBoolean("isSimulatedLabel", false)
                    )
                )
            }
        }
    }
}
