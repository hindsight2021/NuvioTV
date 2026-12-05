package com.nuvio.tv.retrotv.seeds

import com.nuvio.tv.retrotv.model.RetroChannel
import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.retrotv.model.RetroClip
import com.nuvio.tv.retrotv.model.RetroSeasonMode
import com.nuvio.tv.retrotv.schedule.BroadcastClockEngine

/**
 * Curated 1980s/1990s Retro TV & Seasonal Holiday channel catalog backed by verified
 * long-form YouTube broadcast archives and zero-latency procedural fake channels.
 *
 * Automatically shifts into Christmas/Holiday front-of-dial mode from Nov 15 through Jan 5,
 * then smoothly returns to the classic year-round 90s broadcast lineup on Jan 6.
 */
object RetroChannelCatalog {

    private val xmasSpecialsClips = listOf(
        RetroClip("CmSMHEYPw5Y", "Over 8 hours of 1980s Christmas Commercials", 31065, "80s/90s"),
        RetroClip("p2L3fTuH8t0", "3 Hours of Retro Christmas Horror Anthology TV With Commercials (1980s199...", 10694, "80s/90s"),
        RetroClip("aMby6mX8Q2g", "80's 90s Christmas Cartoon Compilation with commercials and bumpers |", 13299, "80s/90s"),
        RetroClip("VzIttv2eyy0", "MTV Christmas EVE with commercials and bumps | 1982", 7543, "1982"),
        RetroClip("KXPMH_u6Z8w", "Abc/Fox Family 25 Days of Christmas | 1998 | Full Episodes With Commercials", 14661, "1998"),
        RetroClip("ixCCEp2wr0o", "Christmas Cartoons From The 1980's!!", 11012, "1980"),
        RetroClip("IRbgaWKSvWE", "8 Hours MARATHON of Christmas Specials! with Vintage Holiday Retro X-Mas...", 30088, "80s/90s"),
        RetroClip("aemC50UeX1o", "Remembering the 90s: The Year in Christmas, 1992", 5735, "1992"),
        RetroClip("OpU00y0cM6U", "The Most Aired Christmas Specials on HBO in the 1980s.", 447, "80s/90s"),
        RetroClip("ftyhHQjnScE", "25 Christmas TV Specials From the 1960s | That No Longer Exist", 1774, "80s/90s"),
        RetroClip("Mzw1I06DcXw", "The 10 Greatest Christmas TV Episodes of All Time! (Perfect Holiday TV)", 1248, "80s/90s"),
        RetroClip("MCbCye_z6Xk", "Retro Christmas TV Commercials: 1978-2005", 3200, "1978")
    )

    private val xmasCommercialsClips = listOf(
        RetroClip("hYkiqjhtzgE", "Old Christmas Commercials from the 1990's | Travel Back in Time", 1337, "1990"),
        RetroClip("zX5qoPlgIg8", "Christmas Commercials from the 90s Compilation", 4339, "80s/90s"),
        RetroClip("HfVDpOL3gbk", "The BEST 90s Christmas Commercials (Mega Pack!)", 6612, "80s/90s"),
        RetroClip("2uRke1NcCG8", "10+ Hours of Vintage Christmas Commercials - 1300 Ads - No Repeats. 1960s...", 37204, "80s/90s"),
        RetroClip("EwbfEJMWZIA", "Christmas Commercials from the 90s Compilation", 4435, "80s/90s"),
        RetroClip("VgazcJhCwQU", "90s Christmas Commercials | Holiday Nostalgia Marathon", 4861, "80s/90s"),
        RetroClip("u_KxHUEmg_E", "1980s VINTAGE CHRISTMAS TELEVISION COMMERCIALS", 2550, "80s/90s"),
        RetroClip("AVw2cW3u38g", "6 Hours of 80s Christmas Commercials", 21405, "80s/90s"),
        RetroClip("nxUkP7kb4q8", "1 hour of 80's Christmas Commercials", 3613, "80s/90s"),
        RetroClip("4q30XrLNkKw", "70s & 80s Christmas Commercials Part 1", 2804, "80s/90s"),
        RetroClip("cWDipuRg8W8", "120 Minutes Of 1980s Christmas Commercials", 7395, "80s/90s"),
        RetroClip("7CXT_vISgFc", "RAD 90s Toy Commercials!! (Vol. 1)", 815, "80s/90s")
    )

    private val xmasCartoonsClips = listOf(
        RetroClip("cu-x-WbjmS8", "Classic Oldies Christmas Cartoons: A 1930s1940s Holiday Collection of Car...", 4012, "80s/90s"),
        RetroClip("46JnWfWAiic", "Classic Christmas Cartoons #vintage #cartoon #old #christmas #movie", 7098, "80s/90s"),
        RetroClip("IJ3SFd8vsq4", "Classic Christmas Movies [Compilation] | MEGA CLASSIC CHRISTMAS COMPILATI...", 9131, "80s/90s"),
        RetroClip("oGsWQhRlVVw", "Best Christmas Cartoon Movies For Children 2015 /Mickey, Donald Duck, Chi...", 4047, "80s/90s"),
        RetroClip("W3RcSp0hvrc", "THE NIGHT BEFORE CHRISTMAS (1933) Disney Silly Symphony", 474, "80s/90s"),
        RetroClip("tJb0HXH4ZFw", "LOONEY TUNES CHRISTMAS CARTOONS COMPILATION (4 Hours): Santa Claus, Rudolph", 11967, "80s/90s"),
        RetroClip("rr3CXEZ3Pfw", "Christmas Cartoons from the 1980s 3 Hours of Classic Holiday Nostalgia!", 10745, "80s/90s"),
        RetroClip("-x7Pr5wgz78", "NICKELODEON 90s/2000s CHRISTMAS LINEUP | FULL Episodes with Commercials |...", 12917, "80s/90s"),
        RetroClip("ipMIgN09aeo", "ABC 90s/2000s CHRISTMAS SATURDAY MORNING CARTOONS | FULL Episodes with Co...", 13745, "80s/90s"),
        RetroClip("LRcVZi-x3bw", "Cabbage Patch Kids' First Christmas Special (1984) | Original ABC Broadca...", 1955, "1984"),
        RetroClip("hmNyAZZZMnA", "Vintage Christmas Cartoons from the 80's with original commercials", 10356, "80s/90s"),
        RetroClip("gKd5b10FUzM", "Vintage Christmas Village Animated Screensaver with Snowmen and Children...", 14401, "80s/90s")
    )

    private val xmasMusicClips = listOf(
        RetroClip("JC-mqVvjf9Q", "Classic Christmas Songs & Fireside Dean Martin, Bing Crosby, Frank Sinatr...", 6480, "Classic"),
        RetroClip("_4eBFv5U6Xw", "Classic Christmas Songs & Carols Bing Crosby, Frank Sinatra, Nat king Col...", 6403, "Classic"),
        RetroClip("3tB9v3GAAig", "Top 20 Most Legendary Christmas Songs of All Time! | Vintage Holiday Vibe...", 43125, "Classic"),
        RetroClip("W4TGp94HBe4", "Top All Time Greatest Christmas Songs Timeless Holiday Classics 4K Ultima...", 29741, "Classic"),
        RetroClip("KLjwysUBSJs", "A good hour of good old classic christmas songs", 4086, "Classic"),
        RetroClip("cEooMIoUu7c", "Christmas Classics 2026 Best Old Christmas Songs | Bing Crosby, Frank Sin...", 5873, "Classic"),
        RetroClip("nJ6cCgBrd9Y", "2 HOURS Classic Christmas Song with Fireplace Bing Crosby, Frank Sinatra,...", 6881, "Classic"),
        RetroClip("WfuZv0uTXaM", "cozy fireplace crackling, christmas ambience and you're listening to vint...", 21267, "Classic"),
        RetroClip("hOHW8uX1QwQ", "1950's vintage christmas with oldies playing in another room (crackling f...", 13173, "1950"),
        RetroClip("pdpdqVxHAck", "a 1950s living room with a fireplace on a snowy christmas | winter oldies...", 9819, "Classic"),
        RetroClip("3WsufJe4YN8", "Classic Christmas Music with a Fireplace and Beautiful Background Classic...", 7201, "Classic"),
        RetroClip("y42moiz5CQ4", "Vintage Christmas Classics Bing Crosby, Frank Sinatra, Nat King Cole, Dea...", 6246, "Classic")
    )

    private val xmasYuleLogClips = listOf(
        RetroClip("00DZPdEI3Z4", "WPIX Yule Log", 14308, "WPIX"),
        RetroClip("8-Qx2kpTImA", "Classic Christmas Music with an Amazing Fireplace and Beautiful Backgroun...", 21622, "WPIX"),
        RetroClip("q5x31Watsos", "Traditional Christmas Music Fireplace Victorian Christmas Carols Instrume...", 43200, "WPIX"),
        RetroClip("VnkIt5AlPvA", "A Cozy Fireplace with Timeless Christmas Music", 18252, "WPIX"),
        RetroClip("aFF35zv6g38", "Classic Christmas Music with a Fireplace and Beautiful Background Classic...", 7201, "WPIX"),
        RetroClip("18Fy0OZ-T1E", "Best Classic Christmas Songs of All Time [Original] Christmas Music Playl...", 11443, "WPIX"),
        RetroClip("5d647cJBGac", "The Coziest Christmas Playlist On YouTube (No AI)", 3626, "WPIX"),
        RetroClip("PKmFw4eYYbY", "Smooth Christmas Jazz (NO MID-ROLL ADS) Fireplace Glow, Snowy Windows & H...", 22680, "WPIX"),
        RetroClip("frFtCNEQiI8", "No AdsCozy Christmas Ambience With Falling Snow & Crackling Fireplace For...", 29235, "WPIX"),
        RetroClip("SO_PdDmUdxI", "Let It Snow on Trolley Lane Vintage Christmas Jazz & Fireplace Ambience w...", 12535, "WPIX"),
        RetroClip("Bj6yPSoQCDk", "Vintage Christmas Fireplace Ambience Smooth Piano Jazz & Crackling Fire f...", 12736, "WPIX"),
        RetroClip("a5MkQi86E0I", "Silent Snowy Christmas Night 1940s with oldies playing in another room Re...", 42899, "WPIX")
    )

    private val gameShowsClips = listOf(
        RetroClip("xCHOoSsy-XU", "Wheel of Fortune with commercials (WJLA-TV Aired: October 9, 1990)", 1830, "1990"),
        RetroClip("vm3ewTxsvEI", "Wheel September 10, 1997", 1651, "1997"),
        RetroClip("9MJExoUm0x0", "1985-03-07 | Wheel of Fortune | Full Episode with Commercials | KDRV 12 M...", 1802, "1985"),
        RetroClip("G4_muG0u-b8", "Wheel of Fortune on WBNG-TV Binghamton NY May 28, 1987", 1974, "1987"),
        RetroClip("stNXaiB9pkE", "Wheel Of Fortune [1991] | Juzar VS. Joe VS. Tom", 1391, "1991"),
        RetroClip("8aQOBhBmNnk", "Wheel Of Fortune [1990] - A. VS. Vinny & Peter", 1522, "1990"),
        RetroClip("3WyUpmeg7ro", "The Price is Right (#9643D): September 13, 1995", 3445, "1995"),
        RetroClip("0ZWLKqmwno0", "Price is Right #8382D - April 7, 1992", 2539, "1992"),
        RetroClip("9lUblNFEfJY", "3-Hours of \"The Price Is Right\" - Taped Between 1994 and 1995 With Commer...", 13691, "1994"),
        RetroClip("2o68rP5gSpY", "The Price is Right (#9673D): October 4, 1995 (HQ)", 3447, "1995"),
        RetroClip("EFa-hVu3_TY", "The Price Is Right with Bob Barker FULL EPISODE September 13, 1982 | 9/13...", 2564, "1982"),
        RetroClip("amA74ldQJPY", "The Price Is Right 3/2/94 | CBS Full Episode | Bob Barker TPIR 1994 | Cha...", 3570, "1994")
    )

    private val sitcomsPrimetimeClips = listOf(
        RetroClip("hb5u3UD-A1k", "ABC (TGIF) Commercials from 1994-1996", 4308, "1994"),
        RetroClip("c9Xu28DI_OY", "90s TGIF with commercials", 933, "90s"),
        RetroClip("QrY6C9Y-qjc", "'90s Commercials - ABC7 - TGIF Sabrina The Teenage Witch rerun on Friday,...", 670, "90s"),
        RetroClip("MT-CiZHU1SE", "Remember TGIF on ABC? | The Ultimate 90s Friday Night Throwback", 7111, "90s"),
        RetroClip("U6oBy-LeN4Y", "TGIF Lineup On ABC 1995-1996 Intros", 331, "1995"),
        RetroClip("0MhTH8h9T9I", "ABC - \"TGIF Tribute\" - TV Theme Songs - 1980s, 1990s, 2000s - TV Show Ope...", 690, "90s"),
        RetroClip("oemoqEuJdFE", "Over Four Hours of 1990s Commercials", 14574, "90s"),
        RetroClip("1APXZy5tnQ0", "Nick at Nite 90s Block: Full Broadcast & Retro Commercials", 19618, "90s"),
        RetroClip("t5XYI9VrT0U", "UPN | 1995 - Full Episodes W/ Commercials VOL. 13 #tv #television", 14413, "1995"),
        RetroClip("awGOHxQumrY", "NBC Saturday Morning Cartoon Lineup with commercials (1990)", 10778, "1990"),
        RetroClip("OwzxYLa3APc", "NBC's Must See TV: 9 Shows That Nobody Watched", 1073, "90s"),
        RetroClip("Nb45Z6zjCJ0", "NBC - Must See TV Thursday - Network Promo Compilation - 1993-94 Season", 950, "1993")
    )

    private val saturdayCartoonsClips = listOf(
        RetroClip("hVqHvnh2uAI", "Saturday Morning Cartoons LIVE Birthday Special | Power Rangers, Transfor...", 34616, "90s"),
        RetroClip("DTXRhN14rAk", "90s & 2000s CHRISTMAS SATURDAY MORNING CARTOONS | Full Episodes with Comm...", 13623, "90s"),
        RetroClip("OpMg3UIQBJI", "CHRISTMAS | Saturday Morning Cartoons | #111 #saturdaymorningcartoons #ca...", 33813, "90s"),
        RetroClip("5M_qImsWjy0", "Toonami Rising Sun - Saturday Morning Cartoons | Week 91 | Full Episodes", 11808, "90s"),
        RetroClip("0y_hBbHM8-A", "Captain Simian & The Space Monkeys W/Commercials 90s TV Marathon PART 3/3", 10520, "90s"),
        RetroClip("v9EdW9ADEZQ", "8 Hour Broadcast of Cartoon Network shows VOL1 1992 - 97 | Full Episodes...", 28819, "1992"),
        RetroClip("zdEfYmZ5NCE", "Fox Kids Saturday Morning Cartoons |1998-1999 | Full Episodes with Commer...", 26660, "1998"),
        RetroClip("mMunorcrju0", "Fox Kids Cartoon Cabana | Mid to Late 1990's | Full Episodes with Commerc...", 36413, "1990"),
        RetroClip("uoeIg1H4i1A", "Fox Kids Saturday Morning Cartoons |1996 |Full Episodes with Commercials...", 34768, "1996"),
        RetroClip("LHW3tsKfgfY", "Fox Kids Saturday Morning Cartoons |1998 -1999 | Full Episodes with Comme...", 18717, "1998"),
        RetroClip("v3mEk1iwfQ8", "Fox Kids | Early Morning Cartoons | 1999-2000 | Full Episodes With Commer...", 20306, "1999"),
        RetroClip("_iAWC5nCDLc", "FOX Kids Commercials 1998 Part 1", 2925, "1998")
    )

    private val kidsNostalgiaClips = listOf(
        RetroClip("qILHE6rugyI", "Disney Channel (1990s - Early 2000s)", 35787, "90s"),
        RetroClip("CpTda77-QSs", "90s Disney Cartoons | Full Episodes with Commercials", 16788, "90s"),
        RetroClip("2khotUHPvpo", "The Disney Afternoon (1990s) | Full Weekday Cartoon Block w/ Original Com...", 7187, "90s"),
        RetroClip("PZ0V-z7rgEU", "The Disney Channel Commercial Breaks (August 1990)", 3274, "1990"),
        RetroClip("3CfiGJ5oAn0", "90s Disney Channel Subscription Commercials", 2044, "90s"),
        RetroClip("8MMU5AjzwqQ", "4/28/1990 Disney Channel \"Spring Preview Weekend\" TV COmmercial", 1337, "1990"),
        RetroClip("JBXtMdQVfLU", "Nickelodeon - SNICK | 1996 | Full Episodes with Commercials", 7007, "1996"),
        RetroClip("kL579Gsr9u4", "SNICK - Saturday Night Nickelodeon | 1997 | Full Episodes with Commercials", 7281, "1997"),
        RetroClip("9V4d2C_MmW4", "1993 SNICK Full Block: Clarissa, Pete & Pete, Welcome Freshman + 90s Comm...", 7156, "1993"),
        RetroClip("EBDov_GKMGU", "Even More SNICK Commercials and Bumpers (Nickelodeon, 1996) #nickelodeon...", 405, "1996"),
        RetroClip("DrHsqpIf2Vw", "Saturday Night Nickelodeon Snick (1997)", 7169, "1997"),
        RetroClip("b3TgR3L4g4Q", "Nickelodeon SNICK Full VHS Program With Commercials And Slime", 4264, "90s")
    )

    private val commercialsVaultClips = listOf(
        RetroClip("PKBwVEJnXKk", "70 Minutes of Decade Defining 1990s TV Commercials Retro Commercials VOL 513", 4456, "90s"),
        RetroClip("OatUMBSDQyo", "75 minutes of late 90s nostalgia - 1990s Commercial Compilation #50", 4526, "90s"),
        RetroClip("YIUcP_paBNY", "An Hour Collection of 1990's Toy and Game TV Commercials", 3598, "1990"),
        RetroClip("pQ2jtyVKWhc", "90 Minutes of Pure Nostalgia Retro TV Commercials VOL 500!", 5064, "90s"),
        RetroClip("2nVloLjvOn8", "Over 45 Minutes of 90s Television Ads Retro Commercials VOL 512", 2819, "90s"),
        RetroClip("odFa4sENWXA", "1995 American Commercials", 24594, "1995"),
        RetroClip("UspnuAphzN8", "Half-Hour of 1996 TV Commercials - 90s Commercial Compilation #11", 2034, "1996"),
        RetroClip("8t5HROVIFkM", "One Hour of 1997 TV Commercials - 90s Commercial Compilation #1", 3672, "1997"),
        RetroClip("ib3csdQVpS8", "Over 50 minutes of 1998 TV Commercials - 90s Commercial Compilation #44", 3115, "1998"),
        RetroClip("-9r1zF9sCb0", "Half-Hour of 1996 TV Commercials - 90s Commercial Compilation #5", 1701, "1996"),
        RetroClip("UqGk6ki17oE", "40 Minutes of 1997 TV Commercials 90s Commercial Compilation #6", 2430, "1997"),
        RetroClip("Rmhvh7YiZ4Y", "~Nearly~ Every McDonald's Toy Commercial Ever! (1979-2025)", 19615, "1979")
    )

    private val mtvMusicClips = listOf(
        RetroClip("NEesmx9xBo8", "MTV Late Night - May 1990 Music Videos with Commercials", 12186, "1990"),
        RetroClip("3TEgDkzdYwY", "MTV After Hours - February 1998 Music Videos with Commercials", 3728, "1998"),
        RetroClip("0Yhm-MX2wFo", "I Want My MTV: 90's Edition", 32937, "90s"),
        RetroClip("MUJmQnyHoqE", "MTV Dreamtime - June 1996 Music Videos with Commercials", 5296, "1996"),
        RetroClip("-LUDYe2oUJ0", "Nirvana - MTV Unplugged (1997 re-air w/commercials)", 3761, "1997"),
        RetroClip("1cAoLB7Z0xU", "Vintage MTV News and Commercials from MTV - February 1996", 2774, "1996"),
        RetroClip("xwCtooTPpEs", "VH1 Music Block - November 1997 Music Videos with Commercials", 4025, "1997"),
        RetroClip("Q7zFErI7kFI", "MTV Stopless Sunday - April 28, 1991 80s & 90s Music Videos", 10475, "1991"),
        RetroClip("IR1WrTmvoXs", "MTV Evening - August 31, 1997 Music Videos with Commercials", 2251, "1997"),
        RetroClip("mRoL9zPr9-4", "1.5 Hours of Vintage MTV Best Music Videos of 1986 with 80s Commercials", 5683, "1986"),
        RetroClip("euJiPVtiKIc", "1985 MTV Music Videos and VJ Commentary with Commercials", 5116, "1985"),
        RetroClip("MBerxcLp-Dc", "MTV Late Night - June 17, 1989 Music Videos with Commercials", 4217, "1989")
    )

    private val lateNightClips = listOf(
        RetroClip("_q471WB5Tgw", "The First Episode Of \"Late Night With Conan O'Brien\" | Late Night with Co...", 2280, "90s"),
        RetroClip("GS39vMhag-A", "Conan Plays Old Timey Baseball | Late Night with Conan OBrien", 514, "90s"),
        RetroClip("VcJMSpfumCI", "Joe Rogan Explains Ultimate Fighting | Late Night with Conan OBrien", 405, "90s"),
        RetroClip("hsOzksa7Xes", "Late Night with Conan O'Brien Oct 28th 1993 Full Episode Spalding Gray; L...", 3494, "1993"),
        RetroClip("Dsi7x6yVjPU", "Conan Gives A Tour Of The \"Late Night\" Offices | Late Night with Conan OB...", 452, "90s"),
        RetroClip("bKmadR4Ye54", "Norm Macdonald & Courtney Thorne-Smith | Late Night with Conan OBrien", 466, "90s"),
        RetroClip("cfgi_H10lMM", "1993 Late Show With David Letterman - Full 1st CBS Show With Original Com...", 3816, "1993"),
        RetroClip("Q7uwbYQQZLE", "1997 Classic Late Show with David Letterman Aired Over CBS Tampa with Com...", 3743, "1997"),
        RetroClip("eT6ZHkrGrc4", "Late Night with David Letterman, July 12, 1990", 2861, "1990"),
        RetroClip("C_jpLkGWDtc", "Late Night w/ David Letterman 8th Anniversary Special | 1990 NBC Full Sho...", 5292, "1990"),
        RetroClip("3FC1H4jj-5c", "Late Night with David Letterman - May 16, 1990 (with commercials)", 3475, "1990"),
        RetroClip("k8ZWZw8kykw", "Cher Calls Dave An A**hole! | Letterman", 1045, "90s")
    )

    private val retroGamingClips = listOf(
        RetroClip("V8zIZrY0tiM", "Nintendo Promotional VHS part 1 of 10: Donkey Kong Country Exposed (1994)", 1058, "1994"),
        RetroClip("k5FjiZyznzg", "Nintendo 64 Promotional VHS tape (Change The System Launch Date Sept 29)...", 1024, "90s"),
        RetroClip("QDX4yjRv2RI", "Sega For The 90s - The New Generation", 408, "90s"),
        RetroClip("YmkAQBzUPp0", "NINTENDO Vs. SEGA 90s VHS Tape Showdown", 1351, "90s"),
        RetroClip("ec_w8eX4Dz4", "Promo tape - Sega Genesis Capcom Street Figher", 523, "90s"),
        RetroClip("RZvwLlL0g3s", "A Glimpse into the Future: SEGA's Rare UK SEGA Saturn Promotional VHS.", 607, "90s"),
        RetroClip("I7PkhPulA3s", "Nintendo E3 1995 Gameplay Footage (VHS)", 1449, "1995"),
        RetroClip("uMuJWADkMYY", "The First E3", 3399, "90s"),
        RetroClip("fC9ZJWHFjhc", "E3 1995 - first show ever! Full length documentary. Great history!", 6925, "1995"),
        RetroClip("cCsW3gD4Q3w", "The First E3 (1995) - Scott The Woz", 379, "1995"),
        RetroClip("AxVOwzqr-Qo", "New E3 1999 Footage | Nintendo, Sony, SEGA Show Floor (1 HOUR)", 3615, "1999"),
        RetroClip("vEbKnlCDDo4", "Nintendo of America E3 1996 Promotional Video - Retro N64/SNES Games", 1325, "1996")
    )

    private val scifiMysteryClips = listOf(
        RetroClip("Yqo3ezqGlV4", "Unsolved Mysteries | Robert Stack | S3 E15 | UPDATED EPISODE #truestory", 2602, "90s"),
        RetroClip("IYMoSwmfTHY", "Unsolved Mysteries | Robert Stack | S2 E18 | UPDATED EPISODE #truestory", 2575, "90s"),
        RetroClip("FMSOh0gQrtM", "Unsolved Mysteries | Robert Stack | S3 E10 | UPDATED EPISODE #truestory", 2774, "90s"),
        RetroClip("UKJUeCjzQw8", "Unsolved Mysteries | Robert Stack | S2 E12 | UPDATED EPISODE #truestory", 2875, "90s"),
        RetroClip("m-svGQbrJmE", "Unsolved Mysteries | Robert Stack | S2 E5 | UPDATED EPISODE #truestory", 2866, "90s"),
        RetroClip("GlNEj7k0zkA", "Unsolved Mysteries | Robert Stack | S3 E19 | UPDATED EPISODE #truestory", 3112, "90s"),
        RetroClip("jfLoF4WVNuw", "It's Frank Friday!! | MST3K Episodes with the Greatest Frank of All | Vol...", 22776, "90s"),
        RetroClip("ZebKhabJItE", "MST3K: The Touch of Satan (FULL MOVIE)", 5527, "90s"),
        RetroClip("qhsS4OdeQbU", "Cozy Sunday | A MST3K Marathon Featuring Comfort Classics and Easy Watchi...", 33080, "90s"),
        RetroClip("AE5RDDk0-DQ", "MST3K 611: Last of the Wild Horses (FULL MOVIE)", 5530, "90s"),
        RetroClip("LNq_zBuBBhE", "MST3K 816: Prince of Space (FULL MOVIE)", 5514, "90s"),
        RetroClip("rFgUhwnYjds", "MST3K S10E12 Squirm", 5527, "90s")
    )

    private val animeToonamiClips = listOf(
        RetroClip("SOjLXY38Xuo", "Cartoon Network Toonami Full Cycle Part 2 | 2000 | Full Episodes with Com...", 28869, "2000"),
        RetroClip("kxKO-A3X_xw", "Toonami | Cartoon Network | 2003 | Full Episodes with commercials", 14533, "2003"),
        RetroClip("MDrlFiOXndE", "Toonami | Cartoon Network | 2004-2005 | Classic Broadcast | Full Episodes...", 18330, "2004"),
        RetroClip("3PJ6AL6_dMk", "Toonami VHS 2000/2001 | Full Episodes with Commercials | Rerun Network", 5052, "2000"),
        RetroClip("xLpSdrhdZP8", "Toonami | Cartoon Network | 1999-2000 | Full Episodes with Commercials &...", 4864, "1999"),
        RetroClip("dcPNrJe6hUQ", "Toonami | Cartoon Network | 2005 | Classic Broadcast | Full Episodes | Wi...", 14432, "2005"),
        RetroClip("W0_ymAenMho", "Toonami promos and intros hd", 3511, "90s"),
        RetroClip("QPKAqXxWyus", "Toonami - Various 1999/2000 Bumps/Intros", 839, "1999"),
        RetroClip("TuhjkX-Bl7U", "Toonami 03-07 Ultimate Bumper and Promo Set", 2778, "90s"),
        RetroClip("NyHil0AXEIU", "Toonami - Midnight Run Fan Edition Bumper & Lineup Collection (4K)", 684, "90s"),
        RetroClip("6zE5kElv7sc", "Toonami | Kids WB Promos/Bumpers Collection (2001-2002)", 318, "2001"),
        RetroClip("tEO_U-Gpch8", "Toonami - \"Full Cycle\" - Promos & Commercials (4/8/2000)", 3604, "2000")
    )

    private val retroSportsClips = listOf(
        RetroClip("CwhU-qlm7QM", "2/11/90 | CBS Sports - 1990 NBA All-Star Game", 11233, "1990"),
        RetroClip("tWOFhgKokGU", "The 1996 NBA All Star Game. Original broadcast with commercials and the M...", 9882, "1996"),
        RetroClip("bGne9PonewE", "Suns @ Bulls January 1996 (NBA On NBC)", 6277, "1996"),
        RetroClip("m7sJGvMJawo", "Classic NBA Games Full HD - Detroit Pistons at Minnesota Timberwolves, Ma...", 5540, "90s"),
        RetroClip("fRFD4VNrcIk", "The Greatest Era In NBA History (Entire 1990's Recap)", 2896, "1990"),
        RetroClip("ZAh8ht81aL8", "The Ultimate 1990s NBA Video", 11219, "90s"),
        RetroClip("hUZCW9WVv8k", "Classic: Nordiques @ Canadiens 04/26/93 | Game 5 Quarter Finals 1993", 7849, "1993"),
        RetroClip("bXlGnXL1BtA", "Classic: Avalanche @ Red Wings 05/19/96 | Game 1 Conference Finals 1996", 4980, "1996"),
        RetroClip("iNF3k-C9jjA", "FULL GAME - Edmonton Oilers vs Boston Bruins, Stanley Cup Finals, GAME 5...", 10776, "90s"),
        RetroClip("K1YQfNILBPw", "1990 smythe finals game 2", 23400, "1990"),
        RetroClip("U_2vFXRn_qM", "20 WILDEST Moments In NHL History", 808, "90s"),
        RetroClip("-iL7e-q7T4o", "ASN - AHL Hockey - Halifax Citadels VS Moncton Hawks 1993 (Halifax Metro...", 11961, "1993")
    )

    private val afterHoursClips = listOf(
        RetroClip("vywqnuVXZkU", "Infomercial Compilation: Volume 1", 2104, "90s"),
        RetroClip("L9BUC2QbYYU", "Late 1990s - Early 2000s Nostalgic Commercials", 1214, "90s"),
        RetroClip("E-iBU5zsa4o", "Drift off to sleep with classic infomercials | ASMR | Relax and unwind |...", 16783, "90s"),
        RetroClip("OxUeQJFlO3k", "Poorly Aged 90s Commercials", 414, "90s"),
        RetroClip("F13M8ebkY54", "Vintage Late Night Infomercials for Sleep", 12100, "90s"),
        RetroClip("1s58rW0_LN4", "Bob Ross - Towering Peaks (Season 10 Episode 1)", 1683, "90s"),
        RetroClip("mT0RNrTDHkI", "Bob Ross - One Hour Special - The Grandeur of Summer", 3583, "90s"),
        RetroClip("8ysFkNYwhAE", "Bob Ross - Winter Night (Season 3 Episode 4)", 1609, "90s"),
        RetroClip("j8Jf7QVKLgQ", "Bob Ross - Country Life (Season 6 Episode 10)", 1589, "90s"),
        RetroClip("LiKCzeqn-kg", "Bob Ross - Bubbling Brook (Season 5 Episode 7)", 1587, "90s"),
        RetroClip("gYuH4Ilqdhs", "Bob Ross - Peaceful Reflections (Season 15 Episode 4)", 1645, "90s"),
        RetroClip("YeUE1G07yH8", "3 Hours of 90s Weather Channel Vibes", 10721, "90s")
    )

    fun buildDial(
        seasonMode: RetroSeasonMode = RetroSeasonMode.AUTO,
        nowMs: Long = System.currentTimeMillis()
    ): List<RetroChannel> {
        val holidayActive = BroadcastClockEngine.isHolidayActive(seasonMode, nowMs)
        return if (holidayActive) buildHolidayDial() else buildClassicDial()
    }

    private fun fakeUtilityChannelsTop(): List<RetroChannel> = listOf(
        RetroChannel(
            id = "retro_ch_01_smpte",
            number = 1,
            callSign = "OFF-AIR",
            name = "NBS Test Pattern",
            tagline = "NTSC Color Bars & Broadcast Clock",
            category = "Utility",
            accentHex = 0xFF39FF14,
            kind = RetroChannelKind.SMPTE_BARS
        ),
        RetroChannel(
            id = "retro_ch_02_weather",
            number = 2,
            callSign = "WX94",
            name = "WeatherScan 94",
            tagline = "Local on the 8s • 24-Hour Retro Forecast",
            category = "Utility",
            accentHex = 0xFF2196F3,
            kind = RetroChannelKind.WEATHER_SCAN
        ),
        RetroChannel(
            id = "retro_ch_03_prevue",
            number = 3,
            callSign = "GUIDE",
            name = "Prevue TV Guide",
            tagline = "Interactive 90s Scrolling Channel Listings",
            category = "Guide",
            accentHex = 0xFFFFD54F,
            kind = RetroChannelKind.PREVUE_GUIDE
        )
    )

    private fun fakeChannelsBottom(): List<RetroChannel> = listOf(
        RetroChannel(
            id = "retro_ch_37_scrambled",
            number = 37,
            callSign = "SCRAM",
            name = "Premium Cable (Scrambled)",
            tagline = "Call Your Cable Operator to Subscribe",
            category = "UHF / Cable",
            accentHex = 0xFFE91E63,
            kind = RetroChannelKind.SCRAMBLED
        ),
        RetroChannel(
            id = "retro_ch_68_uhf",
            number = 68,
            callSign = "UHF68",
            name = "UHF Dead Air",
            tagline = "Weak Antenna Signal • Static Snow",
            category = "UHF / Cable",
            accentHex = 0xFF9E9E9E,
            kind = RetroChannelKind.STATIC_SNOW
        ),
        RetroChannel(
            id = "retro_ch_99_vcr",
            number = 99,
            callSign = "VCR 1",
            name = "VIDEO 1 Input",
            tagline = "No Tape Inserted • SP 0:00:00",
            category = "Utility",
            accentHex = 0xFF1565C0,
            kind = RetroChannelKind.VCR_BLUE
        )
    )

    private fun buildHolidayDial(): List<RetroChannel> = buildList {
        addAll(fakeUtilityChannelsTop())
        // Prime Holiday Front-of-Dial (Nov 15 – Jan 5)
        add(RetroChannel("retro_xmas_specials", 4, "XMAS", "Retro Christmas TV", "80s & 90s Holiday Broadcasts & Specials", "Holiday", 0xFFD32F2F, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasSpecialsClips))
        add(RetroChannel("retro_xmas_ads", 5, "XADS", "Vintage Holiday Ads", "1970s–90s Christmas & Toy Commercials", "Holiday", 0xFF2E7D32, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasCommercialsClips))
        add(RetroChannel("retro_xmas_toons", 6, "XTOON", "Christmas Cartoons", "Saturday Morning & Classic Holiday Animation", "Holiday", 0xFFC62828, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasCartoonsClips))
        add(RetroChannel("retro_xmas_music", 7, "XMUS", "Holiday Vinyl & Hits", "Classic Christmas Crooners & Cozy Oldies", "Holiday", 0xFFFFB300, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasMusicClips))
        add(RetroChannel("retro_xmas_yule", 8, "YULE", "WPIX Yule Log", "Crackling Holiday Fireplace & Jazz", "Holiday", 0xFFE65100, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasYuleLogClips))
        // Classic Year-Round 90s Channels right behind
        add(RetroChannel("retro_game_shows", 9, "GAME", "Classic Game Shows", "Wheel of Fortune & Price Is Right (80s/90s)", "Game Shows", 0xFFFFC107, RetroChannelKind.YOUTUBE, clips = gameShowsClips))
        add(RetroChannel("retro_sitcoms", 10, "PRIME", "90s Primetime & TGIF", "TGIF, Nick at Nite & Must See TV Blocks", "Sitcoms", 0xFF7B1FA2, RetroChannelKind.YOUTUBE, clips = sitcomsPrimetimeClips))
        add(RetroChannel("retro_toons", 11, "TOONS", "Saturday Cartoons", "Fox Kids, Cartoon Network & 90s Blocks", "Cartoons", 0xFF00ACC1, RetroChannelKind.YOUTUBE, clips = saturdayCartoonsClips))
        add(RetroChannel("retro_snick", 12, "SNICK", "SNICK & Disney 90s", "Nickelodeon SNICK & The Disney Afternoon", "Kids 90s", 0xFFFF6D00, RetroChannelKind.YOUTUBE, clips = kidsNostalgiaClips))
        add(RetroChannel("retro_ch_13_uhf", 13, "UHF13", "Channel 13 Static", "Adjust Rabbit Ears • Weak Signal", "UHF / Cable", 0xFF757575, RetroChannelKind.STATIC_SNOW))
        add(RetroChannel("retro_commercials", 14, "VAULT", "90s Commercial Vault", "Pure 1990–1999 TV Commercial Marathons", "Nostalgia", 0xFF43A047, RetroChannelKind.YOUTUBE, clips = commercialsVaultClips))
        add(RetroChannel("retro_mtv", 15, "MTV90", "MTV & VH1 80s/90s", "Original Broadcast Music Video Blocks", "Music TV", 0xFFD81B60, RetroChannelKind.YOUTUBE, clips = mtvMusicClips))
        add(RetroChannel("retro_latenight", 16, "LATE", "Late Night 90s", "Classic Conan & Letterman Broadcasts", "Comedy", 0xFF3949AB, RetroChannelKind.YOUTUBE, clips = lateNightClips))
        add(RetroChannel("retro_gaming", 17, "TECH", "Retro Gaming & VHS", "Nintendo/Sega Promo Tapes & 90s E3", "Gaming", 0xFF00E676, RetroChannelKind.YOUTUBE, clips = retroGamingClips))
        add(RetroChannel("retro_scifi", 18, "MYST", "Sci-Fi & Mysteries", "Unsolved Mysteries & MST3K Marathons", "Mystery", 0xFF5E35B1, RetroChannelKind.YOUTUBE, clips = scifiMysteryClips))
        add(RetroChannel("retro_toonami", 19, "TOONM", "Toonami 90s/00s", "Classic Toonami Broadcast Cycles & Bumps", "Anime", 0xFF00B0FF, RetroChannelKind.YOUTUBE, clips = animeToonamiClips))
        add(RetroChannel("retro_sports", 20, "SPORT", "90s Sports Classics", "Classic 90s NBA & NHL Full Broadcasts", "Sports", 0xFFE53935, RetroChannelKind.YOUTUBE, clips = retroSportsClips))
        add(RetroChannel("retro_afterhours", 21, "AFTER", "After Hours & Bob Ross", "Late-Night Infomercials & Joy of Painting", "After Hours", 0xFF26A69A, RetroChannelKind.YOUTUBE, clips = afterHoursClips))
        addAll(fakeChannelsBottom())
    }.sortedBy { it.number }

    private fun buildClassicDial(): List<RetroChannel> = buildList {
        addAll(fakeUtilityChannelsTop())
        // Classic Year-Round 90s Front-of-Dial (Jan 6 – Nov 14)
        add(RetroChannel("retro_sitcoms", 4, "PRIME", "90s Primetime & TGIF", "TGIF, Nick at Nite & Must See TV Blocks", "Sitcoms", 0xFF7B1FA2, RetroChannelKind.YOUTUBE, clips = sitcomsPrimetimeClips))
        add(RetroChannel("retro_game_shows", 5, "GAME", "Classic Game Shows", "Wheel of Fortune & Price Is Right (80s/90s)", "Game Shows", 0xFFFFC107, RetroChannelKind.YOUTUBE, clips = gameShowsClips))
        add(RetroChannel("retro_toons", 6, "TOONS", "Saturday Cartoons", "Fox Kids, Cartoon Network & 90s Blocks", "Cartoons", 0xFF00ACC1, RetroChannelKind.YOUTUBE, clips = saturdayCartoonsClips))
        add(RetroChannel("retro_snick", 7, "SNICK", "SNICK & Disney 90s", "Nickelodeon SNICK & The Disney Afternoon", "Kids 90s", 0xFFFF6D00, RetroChannelKind.YOUTUBE, clips = kidsNostalgiaClips))
        add(RetroChannel("retro_commercials", 8, "VAULT", "90s Commercial Vault", "Pure 1990–1999 TV Commercial Marathons", "Nostalgia", 0xFF43A047, RetroChannelKind.YOUTUBE, clips = commercialsVaultClips))
        add(RetroChannel("retro_mtv", 9, "MTV90", "MTV & VH1 80s/90s", "Original Broadcast Music Video Blocks", "Music TV", 0xFFD81B60, RetroChannelKind.YOUTUBE, clips = mtvMusicClips))
        add(RetroChannel("retro_latenight", 10, "LATE", "Late Night 90s", "Classic Conan & Letterman Broadcasts", "Comedy", 0xFF3949AB, RetroChannelKind.YOUTUBE, clips = lateNightClips))
        add(RetroChannel("retro_gaming", 11, "TECH", "Retro Gaming & VHS", "Nintendo/Sega Promo Tapes & 90s E3", "Gaming", 0xFF00E676, RetroChannelKind.YOUTUBE, clips = retroGamingClips))
        add(RetroChannel("retro_scifi", 12, "MYST", "Sci-Fi & Mysteries", "Unsolved Mysteries & MST3K Marathons", "Mystery", 0xFF5E35B1, RetroChannelKind.YOUTUBE, clips = scifiMysteryClips))
        add(RetroChannel("retro_ch_13_uhf", 13, "UHF13", "Channel 13 Static", "Adjust Rabbit Ears • Weak Signal", "UHF / Cable", 0xFF757575, RetroChannelKind.STATIC_SNOW))
        add(RetroChannel("retro_toonami", 14, "TOONM", "Toonami 90s/00s", "Classic Toonami Broadcast Cycles & Bumps", "Anime", 0xFF00B0FF, RetroChannelKind.YOUTUBE, clips = animeToonamiClips))
        add(RetroChannel("retro_sports", 15, "SPORT", "90s Sports Classics", "Classic 90s NBA & NHL Full Broadcasts", "Sports", 0xFFE53935, RetroChannelKind.YOUTUBE, clips = retroSportsClips))
        add(RetroChannel("retro_afterhours", 16, "AFTER", "After Hours & Bob Ross", "Late-Night Infomercials & Joy of Painting", "After Hours", 0xFF26A69A, RetroChannelKind.YOUTUBE, clips = afterHoursClips))
        // Off-season bonus Christmas channel on CH 25
        add(RetroChannel("retro_xmas_specials", 25, "XMAS", "Retro Christmas Vault", "Off-Season Holiday Specials & Commercials", "Holiday", 0xFFD32F2F, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasSpecialsClips + xmasCommercialsClips.take(4)))
        addAll(fakeChannelsBottom())
    }.sortedBy { it.number }

    fun findChannelByQuery(
        query: String,
        seasonMode: RetroSeasonMode = RetroSeasonMode.AUTO,
        nowMs: Long = System.currentTimeMillis()
    ): RetroChannel? {
        val dial = buildDial(seasonMode, nowMs)
        val q = query.trim().lowercase()
        val num = q.removePrefix("ch").removePrefix("channel").trim().toIntOrNull()
        if (num != null) {
            dial.firstOrNull { it.number == num }?.let { return it }
        }
        return dial.firstOrNull { ch ->
            ch.id.equals(q, ignoreCase = true) ||
                ch.callSign.equals(q, ignoreCase = true) ||
                ch.name.lowercase().contains(q) ||
                ch.category.lowercase().contains(q)
        }
    }
}
