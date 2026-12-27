package com.nuvio.tv.retrotv.seeds

import com.nuvio.tv.retrotv.model.RetroClip
import com.nuvio.tv.retrotv.registry.RetroContentType

/**
 * Verified 2027 Fake PPV (18+ indie cinema / uncensored 90s comedy) & additional
 * verified live Pluto TV HLS channel pools.
 */
internal object RetroPpvAndPlutoPools {

    // Verified live Pluto TV HLS Digital Cable Tier (CH 101–108)
    val plutoBritishComedyClips = listOf(RetroClip("pluto_britcom", "British Comedy 24/7 (Pluto TV Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-638e11951177840007fdd6b2.m3u8", contentType = RetroContentType.LIVE, attribution = "Pluto TV"))
    val plutoMoreComedyClips = listOf(RetroClip("pluto_morecom", "More Pluto TV Comedy — 90s/00s Sitcoms (Pluto TV Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-62e91c3add66e00007eeb24c.m3u8", contentType = RetroContentType.LIVE, attribution = "Pluto TV"))
    val plutoILoveLucyClips = listOf(RetroClip("pluto_lucy247", "I Love Lucy 24/7 (Pluto TV Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-5e84f54a82f05300080e6746.m3u8", contentType = RetroContentType.LIVE, attribution = "Pluto TV"))
    val plutoClassicVarietyClips = listOf(RetroClip("pluto_variety", "Classic TV Variety 24/7 (Pluto TV Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-68d25c623175a2780d051d3a.m3u8", contentType = RetroContentType.LIVE, attribution = "Pluto TV"))
    val plutoSciFiClips = listOf(RetroClip("pluto_scifi24", "Pluto TV Sci-Fi 24/7 (Pluto TV Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-66166cb1307fa30008f275e7.m3u8", contentType = RetroContentType.LIVE, attribution = "Pluto TV"))
    val plutoCultFilmsClips = listOf(RetroClip("pluto_cultflm", "Pluto TV Cult Films 24/7 (Pluto TV Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-5efbd29e4aa26700076c0d06.m3u8", contentType = RetroContentType.LIVE, attribution = "Pluto TV"))
    val plutoVevo90sClips = listOf(RetroClip("pluto_vevo90s", "Vevo '90s Music Videos 24/7 (Pluto TV Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-5fd7b8bf927e090007685853.m3u8", contentType = RetroContentType.LIVE, attribution = "Pluto TV / Vevo"))
    val plutoVevoPopClips = listOf(RetroClip("pluto_vevopop", "Vevo Pop & Divas 24/7 (Pluto TV Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-5d93b635b43dd1a399b39eee.m3u8", contentType = RetroContentType.LIVE, attribution = "Pluto TV / Vevo"))

    /** 30 verified adult indie queer cinema items • 19.58 unique hours */
    val boysOnFilmPpvClips: List<RetroClip> = listOf(
        RetroClip("t7t0MR42NeQ", "You First | Award-Winning Queer Short Film", 779, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Georgia Reed-Stamm", familySafe = false),
        RetroClip("d5Cf-8ISRXk", "ENGAGED (2019) | Gay Romantic Comedy Short Film", 1020, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "David Scala", familySafe = false),
        RetroClip("XSF8J-wWoIs", "Oh God! (2026) | Queer Comedy Short Film", 549, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Bobo", familySafe = false),
        RetroClip("Z2rObPKVqm8", "Dandelion | Award-Winning Queer Short Film", 1202, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Dandelion", familySafe = false),
        RetroClip("kawLg2HtEUo", "Stepping Out - A LGBTQIA+ Short Film By Rebecca Ann Bentley", 531, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Bentley Pictures", familySafe = false),
        RetroClip("y1vFLg0We-c", "Turn it Around | LGBT Drama Short Film by Niels Bourgonje", 565, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "KIS KIS - keep it short", familySafe = false),
        RetroClip("XAVP5QBRlLE", "On the Ride | Award Winning LGBTQ+ Drama Short Film", 804, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Crafty Short Films", familySafe = false),
        RetroClip("BjA995dP_60", "Meatball | Award-Winning Comedy Short Film (4k)", 710, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Alexandra Robinson", familySafe = false),
        RetroClip("FYXmmTWVaJM", "Happy Place - An LGBTQ+ Short Film", 680, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Sara Monge", familySafe = false),
        RetroClip("NBxRB8U0ynw", "Shallow | Masculinity & Intimacy Short Film", 692, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "1716 Digital", familySafe = false),
        RetroClip("OIYusuvXR0k", "Something About Alex | LGBT Indie Short Film", 1112, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "KIS KIS - keep it short", familySafe = false),
        RetroClip("0ldATStg7vA", "BURROW: A Soldier Discovers Himself | Award-Winning LGBT Short Film", 830, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Short Frame", familySafe = false),
        RetroClip("e_ofen9SDeM", "THE RAISIN | Award-Winning Indie Short Film", 557, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Rob Carter", familySafe = false),
        RetroClip("Pfv-Twr8Ny0", "Gloria | LGBT Drama Short Film", 937, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Crafty Short Films", familySafe = false),
        RetroClip("E1F7Cu4F_-I", "Silent Retreat | Queer Indie Short Film (2026)", 738, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Giant Cookie Films", familySafe = false),
        RetroClip("PV2XUWP8V5g", "Eric & Oliver | LGBTQ+ Indie Short Film", 827, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Dylan S. Baker", familySafe = false),
        RetroClip("HCfyFGn59tw", "Bridge to Your Love | Gay Romance Cinema", 375, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Flock of Angels", familySafe = false),
        RetroClip("ttycXWUad6s", "Opposites Attract | Love Beyond Taboos (Full LGBTQ+ Movie)", 5487, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Tutti Frutti - LGBT Cinema", familySafe = false),
        RetroClip("CgKBs1g4-GA", "THE ANNIVERSARY: A Secret He Can't Share | LGBT Short Film", 999, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Short Frame", familySafe = false),
        RetroClip("d8Pjsyy9u6s", "Red Dirt | Gay Indie Feature Film", 6611, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Zona Boys", familySafe = false),
        RetroClip("S0McKFgoNKE", "The Golden Gate (2020) | Gay Short Film", 912, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Gay Films Matter", familySafe = false),
        RetroClip("D9VVnZBEuqw", "Hold Your Peace (2011) | LGBTQ+ Romantic Comedy (Full Movie)", 5791, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "STARDUST FILMS", familySafe = false),
        RetroClip("XRu5iQEMmOo", "Chasing Pavement | Full LGBTQ+ Feature Film", 4888, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "V Pride", familySafe = false),
        RetroClip("3S0-kjqZ51E", "Mr. Brown | Loneliness, Desire & Fantasies (Full Gay Romance Movie)", 4978, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Stream Queer Stories", familySafe = false),
        RetroClip("wf2ihxmVI7c", "Like And Follow | Full LGBT Romance Movie", 5622, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Indie Rights Movies", familySafe = false),
        RetroClip("M-LfTcMGhZc", "5 Dances | New York LGBT Romance (Full Movie)", 4890, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Tutti Frutti - LGBT Cinema", familySafe = false),
        RetroClip("hgj6sU_l2f4", "Hello Stranger: The Movie (Full Movie)", 5856, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "ABS-CBN Star Cinema", familySafe = false),
        RetroClip("9EeKAluBSeQ", "Vagalumes | A Wild Love | LGBT Drama Short Film", 1133, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Tutti Frutti - LGBT Cinema", familySafe = false),
        RetroClip("I4IZE9EKR4M", "José (Full Movie) | LGBTQ+ Romance Drama", 4788, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "One World Cinema", familySafe = false),
        RetroClip("k2fDx9oh7Uw", "Jeffrey (1995 Full Movie) | Steven Weber, Patrick Stewart, Sigourney Weaver", 5627, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Shout! Studios", familySafe = false)
    )

    /** 32 verified items • 24.07 unique hours */
    val comedyUncutPpvClips: List<RetroClip> = listOf(
        RetroClip("pPlfRlcakBE", "Norm Macdonald One Night Stand 1991 HBO Stand Up Special", 1615, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Ben Hobson", familySafe = false),
        RetroClip("mEhugZYCmQw", "Rosie O'Donnell - 1995 HBO Comedy Hour (Full Special)", 3513, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Only90sKids", familySafe = false),
        RetroClip("glMXEpFkH_0", "Dana Carvey Critic's Choice Full Show", 3515, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Best Stand-Up Comedy HD", familySafe = false),
        RetroClip("V8RCFW4PmhM", "1 Hour Of 90s Stand Up Comedy | #1", 4082, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Comedy Gaff", familySafe = false),
        RetroClip("9NrnJGFlJBE", "George Carlin - Jammin' In New York (1992) [Full]", 3533, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Bleu Raven", familySafe = false),
        RetroClip("Cn-hLctqTY4", "David Cross 1996 HBO Special", 1677, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "passiveMenis", familySafe = false),
        RetroClip("6VxmRO7JES8", "Paula Poundstone: Cats, Cops and Stuff | FULL SPECIAL (1990)", 3336, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Clown Jewels", familySafe = false),
        RetroClip("uPxKW7RR7h0", "Billy Connolly HBO", 3265, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "ScottishDex", familySafe = false),
        RetroClip("EWOdNSh3W3U", "Ellen Degeneres - One Night Stand (1992)", 1748, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "EllenLovesPortia", familySafe = false),
        RetroClip("aDJ8HveSW0E", "HBO Comedy Hour presents: Louie Anderson: Comedy on Canvas - 1990", 3320, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Berkie Allen", familySafe = false),
        RetroClip("C67I8okPfB0", "Bill Burr, You People Are All the Same, FULL Set, Stand-Up Comedy, Live, 2012", 4131, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Raw Footage Today", familySafe = false),
        RetroClip("FGEEZ3-Sp8k", "Howie Mandel HBO Special", 3882, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "uberpippi", familySafe = false),
        RetroClip("r0F2-nQYnlY", "BILLY CONNOLLY HBO", 4914, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "mandy&mark", familySafe = false),
        RetroClip("MzvjcIDxV2w", "Eddie Griffin: Voodoo Child (1997) | Full Stand-Up Comedy Special 🎤🔥 #comedy #comedian", 3389, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Culture Clip", familySafe = false),
        RetroClip("RG8WtAwY3go", "Rodney Dangerfield's 9th Annual Young Comedians Special - 1985 HBO (Betamax Remastered)", 3380, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "PhakeNam", familySafe = false),
        RetroClip("0qGd6KXh_ig", "Dave Chappelle Killin Them Softly", 3453, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "TARIK KOUTARI", familySafe = false),
        RetroClip("qag2Z_ke0Hc", "Rita Rudner: Born To Be Mild | FULL SPECIAL (1990)", 3311, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Clown Jewels", familySafe = false),
        RetroClip("izH3zpAuDUs", "Emo Phillips HBO Comedy Special 1987", 3108, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Groovy Flicks", familySafe = false),
        RetroClip("12g7t4i11rI", "George Carlin: \"You Are All Diseased\" [Full Show]", 3804, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Nguyen Andrew", familySafe = false),
        RetroClip("2EkMNnNnYFI", "Margaret Cho - Notorious C.H.O", 5776, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "VenjixPazuzu", familySafe = false),
        RetroClip("7dsQq5MwrME", "Margaret Cho - I'm The One That I Want part 2", 2867, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "VenjixPazuzu", familySafe = false),
        RetroClip("RT_S1o05kv0", "THE FUTURE of STANDUP COMEDY", 1272, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "THE INTERNET", familySafe = false),
        RetroClip("7Nv6WgMZBKY", "ASSASSIN! TOUR! (Full Comedy Special)", 5074, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Pirpiper Parfkakis", familySafe = false),
        RetroClip("4Asj27FQ11o", "Comics Unleashed - FULL EPISODE - S1E23", 1127, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Comics Unleashed", familySafe = false),
        RetroClip("H_KKZQzhXdg", "Craig Ferguson Late Late Show w/ Wanda Sykes", 1144, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "erick draven", familySafe = false),
        RetroClip("r5Wv7ffm-0Y", "MADtv Miss Swan Candy Store", 363, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "My-Junk Shared", familySafe = false),
        RetroClip("T5BsdXkz4Fg", "Craig Ferguson Late Night Comedy Marathon", 1243, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "THE INTERNET", familySafe = false),
        RetroClip("dbaXSpLp_qw", "Bill Burr Stand-Up Comedy Highlights", 2035, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "THE INTERNET", familySafe = false),
        RetroClip("0Ct54XPPnN8", "Martin Lawrence Stand-Up Comedy Special", 1448, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Best Stand-Up Comedy HD", familySafe = false),
        RetroClip("QOLF_D7JVZM", "The McLaughlin Group - SNL Classic", 300, "90s PPV", contentType = RetroContentType.FULL_EPISODE, attribution = "Saturday Night Live", familySafe = false)
    )

    /** 19 verified full adult cinema & neo-noir films • 24.42 unique hours */
    val afterDarkCinemaPpvClips: List<RetroClip> = listOf(
        RetroClip("M--2Bo2uEiM", "GERONTO | Oscar-Longlisted Short Film starring Jason Watkins", 1126, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Attitude Magazine", familySafe = false),
        RetroClip("dU_hlNwiXCw", "Attention of Men (2017) | Gay Drama Short Film", 1073, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Gay Films Matter", familySafe = false),
        RetroClip("8Aed7X3VBr8", "Bathroom Stalls & Parking Lots | Full LGBTQ+ Feature Film", 4739, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "V Pride", familySafe = false),
        RetroClip("7Z6Xj5UB9Js", "The Revival (2017) | LGBTQ+ Drama (Full Movie)", 5104, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "STARDUST FILMS", familySafe = false),
        RetroClip("NmuQEI_xsQ4", "CRUSH IT. | Gay Indie Feature Film", 5730, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Azure Valencia", familySafe = false),
        RetroClip("lceOxB4Ffbc", "Fall Away | Emotional LGBTQ+ Drama (Full Movie)", 5490, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "THE STREAM", familySafe = false),
        RetroClip("Xfql6rN_O6s", "Halves of Three (2024) | Gay Drama Short Film", 791, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Gay Films Matter", familySafe = false),
        RetroClip("J4oI6OCy5-8", "A Boy for Me | Full Indie Drama Movie", 5881, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Boxoffice Drama", familySafe = false),
        RetroClip("xxlbxzbqVYo", "Presence of Mind (1999) | Gothic Thriller w/ Lauren Bacall & Sadie Frost", 6176, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "TheArchiveMovies", familySafe = false),
        RetroClip("6hSKfg82l6s", "Classic Late-Night Mystery Thriller (4K Full Movie)", 5016, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "TapToWatch Movies", familySafe = false),
        RetroClip("iZtSLAAIwSg", "Devil in a Blue Dress (1995) | Neo-Noir Mystery Thriller (Full Movie)", 5373, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Movie Masters", familySafe = false),
        RetroClip("0kYozWp2Ncw", "The Walking Target (1960) | Classic Film Noir (Full Movie)", 4449, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Broken Trout", familySafe = false),
        RetroClip("i13D_62IgSo", "Bullet to Beijing (1995) | Spy Thriller w/ Michael Caine (Full Movie)", 6315, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "101 Films", familySafe = false),
        RetroClip("Qb57HRhzEN0", "The Soft Kill (1994) | Late-Night Neo-Noir Thriller (Full Movie)", 5321, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Cult Cinema Classics", familySafe = false),
        RetroClip("eFMNl0H7h6U", "Have a Nice Night (1990) | Crime Thriller w/ Guy Marchand (Full Movie)", 5472, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Old Is Gold Cinema", familySafe = false),
        RetroClip("vVZhd4ur314", "Paris By Night (1988) | Neo-Noir Thriller w/ Charlotte Rampling (Full Movie)", 6206, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Isabella Mars", familySafe = false),
        RetroClip("LcClVk_rr_Y", "Black Light (1998) | Action Thriller w/ Michael Ironside (Full Movie)", 5231, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "Film-Recaps", familySafe = false),
        RetroClip("Of7aJkododI", "A Man with a Gun (1995) | Crime Thriller (Full Movie)", 5380, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "KondorFilms", familySafe = false),
        RetroClip("Q3efgq6sTfU", "The Element of Crime (1984) | Lars von Trier Neo-Noir (4K Full Movie)", 6214, "PPV 18+", contentType = RetroContentType.FULL_EPISODE, attribution = "MeduFiles", familySafe = false)
    )

}
