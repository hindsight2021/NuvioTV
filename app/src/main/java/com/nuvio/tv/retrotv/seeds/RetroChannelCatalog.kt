package com.nuvio.tv.retrotv.seeds

import com.nuvio.tv.retrotv.model.RetroChannel
import com.nuvio.tv.retrotv.model.RetroChannelKind
import com.nuvio.tv.retrotv.model.RetroClip
import com.nuvio.tv.retrotv.model.RetroPpvConfig
import com.nuvio.tv.retrotv.model.RetroSeasonMode
import com.nuvio.tv.retrotv.model.RetroStationOverlayMode
import com.nuvio.tv.retrotv.schedule.BroadcastClockEngine

/**
 * 45-channel 1980s/1990s Retro Cable TV & Seasonal Holiday catalog backed by 430+ verified
 * YouTube broadcast archives and 7 zero-latency procedural fake channels.
 *
 * In Holiday season (Nov 15 – Jan 5) or Holiday override, 13 dedicated Christmas channels
 * (Movies, Sitcoms, Stop-Motion, Toy Ads, Nick/Disney Christmas, MTV Pop Christmas, Jazz
 * Vinyl, Holiday Game Shows, Golden Age Variety, Winter Village, Specials, Ads & Toons,
 * WPIX Yule Log) are richly interleaved with 25 classic 80s/90s channels. On Jan 6 it
 * automatically transitions to the Classic 90s lineup with the Christmas Vault on CH 25.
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
    private val xmasMoviesClips = listOf(
        RetroClip("XM7CHL9XQa8", "Miracle on 34th Street (1947 Full Movie)", 5800, "1947"),
        RetroClip("vKbK-R5jsSI", "A Christmas Carol: Scrooge (1951 Alastair Sim Full Movie)", 5192, "1951"),
        RetroClip("h4aowWANoXg", "Scrooge (1970 Albert Finney Musical Full Movie)", 6840, "1970"),
        RetroClip("Tvs6H7JvDPA", "A Christmas Carol (1984 George C. Scott Full Movie)", 6069, "1984"),
        RetroClip("WIn1SFsu3K4", "A Christmas Carol (1999 Patrick Stewart Full Movie)", 5622, "1999"),
        RetroClip("y4CKmmikN0s", "Laurel & Hardy: March of the Wooden Soldiers (1934 Full Movie)", 4627, "1934"),
        RetroClip("bW1P4w2W4XQ", "Beyond Tomorrow (1940 Classic Christmas Full Movie)", 5002, "1940"),
        RetroClip("FCtbEKOI1kI", "The Little Princess (1939 Shirley Temple Full Movie)", 5567, "1939"),
        RetroClip("3ZOV4YhquXI", "Meet John Doe (1941 Frank Capra Full Movie)", 7373, "1941"),
        RetroClip("ecaUTGRlP9o", "The Great Rupert (1950 Jimmy Durante Christmas Full Movie)", 5129, "1950"),
        RetroClip("raUJEeQqYPw", "Miracle on 34th Street (1955 TV Movie)", 2760, "1955"),
        RetroClip("THnRZDi4-jU", "Santa Claus (1959 Classic Holiday Fantasy Full Movie)", 5617, "1959"),
        RetroClip("L4SZyeUGSM4", "Santa Claus Conquers the Martians (1964 Full Movie)", 4800, "1964"),
        RetroClip("sd_NklaAc4w", "MST3K 321: Santa Claus Conquers the Martians", 5820, "1991"),
        RetroClip("zUojzFfje68", "One Snowy Christmas (Family Holiday Full Movie)", 5007, "Classic"),
        RetroClip("GCr6jAdUe1U", "Holiday Hope in Hard Times (Christmas Full Movie)", 3801, "Classic")
    )
    private val xmasSitcomsClips = listOf(
        RetroClip("zsN0W3NPPAE", "Nick@Nite 6 Hour Christmas Nite 90's Broadcast Reimagined", 18082, "80s/90s"),
        RetroClip("oxgsQdxF4qE", "Daves Archives Annual Christmas Special | 45 Minutes of 80s & 90s Holiday...", 2655, "80s/90s"),
        RetroClip("gRRYDAVyDto", "TGIF Christmas 1993", 321, "1993"),
        RetroClip("5gciAOftNv8", "TGIF Christmas 1993 - Remember When", 1026, "1993"),
        RetroClip("0XX0dgyHHgE", "1992 ABC Christmas - TGIF - Making of Muppets Christmas Carol - Disney Se...", 2048, "1992"),
        RetroClip("D6qWwemsn-I", "1997 TGIF Magic Special (ABC) | Full Broadcast w/ Original Commercials", 4150, "1997"),
        RetroClip("2lx2w-FDP6Q", "Nick@Nite 90's Broadcast Reimagined Volume 14", 14338, "80s/90s"),
        RetroClip("SX8AJDmwDQI", "Nick@Nite 6 Hour Christmas Nite 90's Broadcast Reimagined", 16024, "80s/90s"),
        RetroClip("tbOIi69dUPI", "Nick@Nite Christmas at Grandma's 1991 Broadcast Reimagined", 14093, "1991"),
        RetroClip("FrrKUoLFKcY", "Nick@Nite 90's Broadcast Reimagined Christmas Marython Season 1", 21598, "80s/90s")
    )
    private val xmasStopMotionClips = listOf(
        RetroClip("ok5M1-qVEDQ", "Santa Claus Is Comin' to Town - 4k - Full Movie - 1970 - ABC", 3043, "1970"),
        RetroClip("kW-2EJKKuN0", "All 17 Rankin/Bass Christmas Specials Ranked (#1 Will Make You Cry)", 2135, "Classic"),
        RetroClip("h9hdOorXKCc", "The History of Rankin and Bass Christmas Specials", 991, "Classic"),
        RetroClip("olac7d3fw8E", "Ranking All 18 Rankin Bass Christmas Specials", 3798, "Classic"),
        RetroClip("K_vxZQlA3Yc", "Top Christmas Specials Too Weird to Make Today", 1461, "Classic"),
        RetroClip("mndX-k2Rt4k", "Claymation Christmas Celebration", 1468, "Classic"),
        RetroClip("5s9ex1QY1xw", "A Christmas Gift (1981) Claymation, Animated Film", 525, "1981"),
        RetroClip("9_ClQblh988", "Davey and Goliath | Christmas Lost and Found | Full Episode", 1777, "Classic"),
        RetroClip("NBa6M-euWbI", "A Claymation Christmas Night Vintage Holiday Ambience with Gentle Winter...", 28801, "Classic"),
        RetroClip("8w-0iDZlJNY", "Rankin & Bass: The Art of Animagic | Stop-Motion Christmas Classics", 516, "Classic")
    )
    private val xmasToysClips = listOf(
        RetroClip("taww-dMWKUM", "Relive 500 Iconic 80s Christmas Commercials! Toys, Tech & Festive Ads Gal...", 13684, "80s/90s"),
        RetroClip("7OqEDrMCOQI", "Epic Huge 80s/Early 90s Commercial Mix", 15217, "80s/90s"),
        RetroClip("b7IgyMfBqDM", "Vintage 1980s Christmas Commercials - 500+ Retro Throwback Toy, Candy, Me...", 13684, "80s/90s"),
        RetroClip("gspcv_r5DGE", "toys r us UK advert compilation", 386, "80s/90s"),
        RetroClip("8kdDrtCAW3c", "Walking Through a 1985 Toys R Us at Christmas", 680, "1985"),
        RetroClip("vkzwJ6oXRsQ", "Every Toys R Us Commercial Ever Made (1972-2026)", 3608, "1972"),
        RetroClip("ZT8LVHV8gmM", "Toys R US 1980s Commercials Tv Ads", 1336, "80s/90s"),
        RetroClip("hpoFrA4nDD8", "9 Minutes of Holiday Gaming Commercials from the 80s / 90s", 572, "80s/90s"),
        RetroClip("eHtw1nADT_Y", "The Console Wars -- Christmas 1990", 304, "1990"),
        RetroClip("cqa5YuV_Buo", "Sega Ultimate Commercials Tv Ads (Over 4 Hours)", 16433, "80s/90s")
    )
    private val xmasNickDisneyClips = listOf(
        RetroClip("DIPWAtBJYJM", "A Holiday Retrospective into the Best Disney Channel Christmas Specials", 639, "90s"),
        RetroClip("cPUnw_fJriw", "3+ hours of Christmas TV commercials from the 90s | 1990s holiday nostalg...", 11571, "90s"),
        RetroClip("JdAozscTp-Y", "Retro Commercials Christmas Extravaganza!! 80s & 90s", 5122, "90s"),
        RetroClip("rUDTCFWbejw", "90s Christmas TV Commercials | Ultimate Nostalgia Compilation", 6123, "90s"),
        RetroClip("PZ5LWW6M0cU", "90s Christmas TV Commercials | Ultimate Nostalgia Compilation", 6123, "90s"),
        RetroClip("Ghb1M8ly7g0", "FOX KIDS 1994-1995 SATURDAY MORNING CARTOONS | CHRISTMAS Episodes with Co...", 12265, "1994"),
        RetroClip("6NZZIwbM7y8", "FOX KIDS 1996-1997 SATURDAY MORNING CARTOONS | CHRISTMAS Episodes with Co...", 12430, "1996"),
        RetroClip("nn0FeZWeNms", "(December 25, 1993) Commercials during Fox Kids Christmas Party [FOX WKBD...", 4309, "1993"),
        RetroClip("o_ujLEUBHLA", "Fox Kids Christmas Special | Commercial-Free", 8750, "90s"),
        RetroClip("ZI5Zzn9lVKI", "Throwback 90s and 2000s Cartoon Network Christmas Promos & Bumpers", 530, "90s")
    )
    private val xmasMtvPopClips = listOf(
        RetroClip("m8nX-wUZF2o", "Now That's What I Call Christmas (FULL ALBUM): Trying Out Your Presents", 6865, "80s/90s"),
        RetroClip("IDeWr19aNL8", "Old Christmas Songs 50s 60s with Fireside Bing Crosby, Frank Sinatra, Nat...", 6356, "80s/90s"),
        RetroClip("08YhLKB1b9E", "MTV Christmas Day with commercials and bumps | 1985", 10323, "1985"),
        RetroClip("nlgvjalZ3FQ", "MTV Annual Christmas Videos 1981-86.", 1392, "1981"),
        RetroClip("LecubLv36xU", "Christmas Day 1985 on BBC1 | Hour by Hour Nostalgia", 599, "1985"),
        RetroClip("FgD0efmuT0Q", "Best old Christmas songs | A Christmas Advent playlist", 3654, "80s/90s"),
        RetroClip("52p4L7f3DZQ", "Old Classic Christmas Songs All Time Vintage Old Christmas Playlist Class...", 4568, "80s/90s")
    )
    private val xmasJazzLoungeClips = listOf(
        RetroClip("CmZu4Kr2AZ0", "Vintage Christmas Manor Cozy Christmas Jazz & Crackling Fireplace Ambienc...", 14295, "Classic"),
        RetroClip("yUL_krTp0WE", "Christmas Jazz Music and Crackling Fireplace Ambience for a Peaceful Holiday", 43200, "Classic"),
        RetroClip("JdjNJ4SmlyM", "Vintage Christmas Jazz | A Cozy Caf in the 1950s & Snowy Winter Nights", 11365, "Classic"),
        RetroClip("kQ0LWl1o3oo", "Christmas in the Village | Vintage Christmas Jazz & Cozy Snowy Town Ambience", 9119, "Classic"),
        RetroClip("7j3GtMN8lBc", "Charlie Brown Christmas Jazz Stroll Soft Jazz Music for Relaxation, Readi...", 6507, "Classic"),
        RetroClip("xDhc-cJ-rkc", "Snoopy & Charlie Brown Christmas Jazz Holiday Jazz Music for Relaxing & W...", 6167, "Classic"),
        RetroClip("fHWPWAIR5x0", "Charlie Brown Christmas with snow ambiance! Full album! over 3 hours of r...", 10796, "Classic"),
        RetroClip("KOEU0h6nOG4", "Snoopys Peaceful Christmas Snow Ride Relaxing Christmas Jazz for Stress R...", 10826, "Classic"),
        RetroClip("QF_HxpwthKY", "The Snoopy Show Cozy Winter Ambiance | Apple TV", 7208, "Classic"),
        RetroClip("cjtYpc7toYs", "Waiting for Christmas with Snoopy Cozy Christmas Jazz by the Fireplace fo...", 12466, "Classic")
    )
    private val xmasGameShowsClips = listOf(
        RetroClip("ACHWR-bQGSc", "Phillip Foreman's Top 25 Game Shows of All Time: Wheel of Fortune (Christ...", 1305, "80s/90s"),
        RetroClip("A6C7BMd-RSE", "Wheel Of Fortune - December 25, 1986", 1255, "1986"),
        RetroClip("AOkKNuapC-o", "Wheel of Fortune UK (22.12.1988) Christmas Special", 1465, "1988"),
        RetroClip("-mhusKHDXv8", "The Last Analog Puzzle on Wheel of Fortune (Full Episode)", 1379, "80s/90s"),
        RetroClip("enVyeoncp5E", "Wheel of Fortune with Chuck Woolery; aired on Christmas Day 1979", 1881, "1979"),
        RetroClip("ebM1nc4Fpro", "Wheel of Fortune 2026 \$54,580 BIG WIN! | Amazing Full Episode | 3 Decembe...", 5959, "80s/90s"),
        RetroClip("XNIYaq5F5tA", "The Price is Right | (Christmas 1990)", 2435, "1990"),
        RetroClip("nWRob9SSxBU", "The Price is Right: Christmas Day 1979", 3600, "1979"),
        RetroClip("og1Pp0GriQI", "The Price is Right | (Christmas 1992)", 2445, "1992"),
        RetroClip("XT4H8uOP_g8", "The Price is Right | (Christmas 1991)", 2489, "1991")
    )
    private val xmasGoldenAgeClips = listOf(
        RetroClip("idRzDE25t1w", "Bing Crosbys White Christmas - December 1, 1976", 1969, "1976"),
        RetroClip("6PrsE1AJb0o", "Bing Crosby's Sun Valley Christmas Show TV Special 1973", 3517, "1973"),
        RetroClip("QLcTEg4ybWQ", "Frank Sinatra & Bing Crosby: The Complete 1957 Holiday Special (Official...", 1564, "1957"),
        RetroClip("FatS9od0cks", "Bing Crosby Hollywood Palace 1968 Christmas Special w/ Original Commercials", 3553, "1968"),
        RetroClip("ftzoVer9IcE", "Bing Crosby's Merrie Olde Christmas (1977) - Enhanced - David Bowie / Sta...", 2941, "1977"),
        RetroClip("hbe80kApBlc", "Bing Crosby & Fred Astaire 1975", 3495, "1975"),
        RetroClip("Fg5NWK0mWjE", "Dean Martin & Frank Sinatra Family Christmas Show (1967) | Full Vintage H...", 2914, "1967"),
        RetroClip("tiOGW5rE81M", "The Dean Martin Christmas Show 1967", 2967, "1967"),
        RetroClip("y7UMlreMp-0", "Christmas with The Martins and The Sinatras - FULL EPISODE", 4169, "50s-70s"),
        RetroClip("-LHl0zf09pE", "The Dean Martin Christmas Show 1968 - FULL EPISODE", 2895, "1968")
    )
    private val xmasWinterVillageClips = listOf(
        RetroClip("fMbnQNtjfUc", "(NO ADS) A Peaceful Christmas Village & Vintage Train Calm Jazz, Cozy Caf...", 5587, "Cozy"),
        RetroClip("QlXnOJXDHKc", "Take a Magical Christmas Train Through the Snowy Village (8 Hours)", 30452, "Cozy"),
        RetroClip("h45oQSX7jTw", "Christmas Train Ambience Snowy Vintage Village & Relaxing Christmas Music", 7604, "Cozy"),
        RetroClip("QjSDW1Ik0KE", "Christmas in a Snowy Village Vintage Classics from the 1940s1960s & Railw...", 12589, "Cozy"),
        RetroClip("3oghnrprrbI", "Cozy 1950s Christmas: Main Street & Vintage Train Ride Oldies Jazz Holida...", 14403, "Cozy"),
        RetroClip("9-YdS9pzl90", "Fall Asleep Quickly and Relax Crackling Fire and Gentle Snowstorm Sounds...", 28800, "Cozy"),
        RetroClip("3PXUO_7Pj5o", "Winter Cozy Cabin in Snowfall with Crackling Fireplace Sound, Relaxing Wi...", 28801, "Cozy"),
        RetroClip("1J0ZTEbewI4", "I Fell Asleep in 3 Minutes Inside a Blizzard Cabin", 43200, "Cozy"),
        RetroClip("AUKrVrZNCVI", "Hidden Away From the Winter Storm Fireplace & Snowstorm Sounds | Blizzard...", 10832, "Cozy"),
        RetroClip("peBWWaN0OfM", "[NO ADS] Cozy Christmas Fireplace & Howling Snowstorm Sounds Fall Asleep...", 36001, "Cozy")
    )
    private val xmasClassicTvClips = listOf(
        RetroClip("L3_Et9hDcxo", "Beverly Hillbillies: Home for Christmas | Full Episode | Buddy Ebsen | Ir...", 1529, "50s-70s"),
        RetroClip("1nMAkgOPCKw", "Classic TV Christmas Special The Beverly Hillbillies Holiday Celebration...", 2875, "50s-70s"),
        RetroClip("y4Gh3C2AcYM", "Beverly Hillbillies Christmas | Christmas Episodes | Full Movie | A Hillb...", 4284, "50s-70s"),
        RetroClip("X93syA8EEEg", "The Beverly Hillbillies 2026 The Week Before Christmas The Best Sitcom TV...", 11067, "50s-70s"),
        RetroClip("jAQ8KHxb-e0", "The Dick Van Dyke Show - Season 3, Episode 13 - The Alan Brady Show Prese...", 1543, "50s-70s"),
        RetroClip("TCYHVXhsz3U", "The Lucy Show Season 1 Episode 13.Together for Christmas", 1549, "50s-70s"),
        RetroClip("gAzha8255I0", "The Lucy Show | S1 E13 | Together For Christmas (Full Episode)", 1367, "50s-70s"),
        RetroClip("4MOmFy6XsaU", "I Love Lucy: \"The I Love Lucy Christmas Show\" (17 of 25) : Sitcom All Ye...", 2469, "50s-70s"),
        RetroClip("q9WNjqD83UA", "The Lucy Show | Full Episodes | Classic TV Sitcom | Lucy the Choirmaster #38", 4321, "50s-70s"),
        RetroClip("ag0q4iWzbuE", "The Lucy Show S04E13 Lucy, the Choirmaster", 1686, "50s-70s"),
        RetroClip("LspdNyBOnMg", "The Lucy Show, Season 1 Episode 13 - 15 | Together for Christmas | Full E...", 3874, "50s-70s"),
        RetroClip("8zClDxZLl4U", "Ozzie And Harriet Christmas Episodes Compilation Remastered HD", 7300, "50s-70s"),
        RetroClip("czdQZxlI3Nc", "Festive Fun and Family Chaos! | Ricky Nelsons Holiday Cheer! | Ozzie & Ha...", 7343, "50s-70s"),
        RetroClip("A_CMKsg5Jn0", "A Very Special Christmas Episode of BEWITCHED", 1596, "50s-70s"),
        RetroClip("jXeuUvsATZc", "Merry Christmas! | Bewitched", 626, "50s-70s"),
        RetroClip("PWakHbDvP3I", "Jeannie Fiddles The Christmas Fund | I Dream Of Jeannie", 311, "50s-70s"),
        RetroClip("S5FwGkFQ_Uw", "The \"Hidden\" Gilligan's Island Christmas Episode You Probably Never Saw!", 475, "50s-70s"),
        RetroClip("D51ypjawV4c", "GULLIGAN'S ISLAND CHRISTMAS PLAY PART 1", 1503, "50s-70s"),
        RetroClip("FcNheswJSlk", "Amos 'N Andy - The Christmas Story (1952)", 1629, "1952"),
        RetroClip("-uuhV7DepYg", "The Andy Griffith Show: The Christmas Story (8 of 25) : Sitcom All Ye Fai...", 1191, "50s-70s")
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
    private val xmasSaturdayCartoonsClips = listOf(
        RetroClip("DTXRhN14rAk", "90s & 2000s CHRISTMAS SATURDAY MORNING CARTOONS | Full Episodes with Comm...", 13623, "90s"),
        RetroClip("OpMg3UIQBJI", "CHRISTMAS | Saturday Morning Cartoons | #111 #saturdaymorningcartoons #ca...", 33813, "90s")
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
    internal val commercialsVaultClips = listOf(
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
    private val jflGagsClips = listOf(
        RetroClip("a5GXjFrnX4U", "Just For Laughs Gags — Best Of Summer Pranks", 3885, "Gags"),
        RetroClip("QsK8n1Ndv-Y", "Just For Laughs Gags — Greatest Pranks Vol. 1", 4648, "Gags"),
        RetroClip("IBuaBOktNio", "Best of Just For Laughs Gags (One Hour Special)", 3609, "Gags"),
        RetroClip("uehhpib9iaw", "Just For Laughs Gags — Epic 1-Hour Collection", 3830, "Gags"),
        RetroClip("vT1R9f6lxd8", "Just For Laughs Classic Gags Vol. 145", 1406, "Gags"),
        RetroClip("hddJx31IzJE", "Just For Laughs — Best of Instant Accomplice Pranks Vol. 3", 714, "Gags"),
        RetroClip("MXjajnQnnWE", "Just For Laughs — Best of Elaborate Pranks Vol. 3", 716, "Gags"),
        RetroClip("IWI82Qp6sis", "Just For Laughs — Best of Elaborate Pranks Vol. 7", 696, "Gags"),
        RetroClip("kxnncAP5jjA", "Just For Laughs — Best of Elaborate Pranks Vol. 2", 713, "Gags"),
        RetroClip("TVRDExDLf8w", "Just For Laughs — Best of Stealing Pranks Vol. 4", 734, "Gags")
    )
    private val xmasJflGagsClips = listOf(
        RetroClip("wwyQCicSwFY", "Just For Laughs Gags — Best Of Christmas Pranks", 977, "Holiday"),
        RetroClip("ucNLKP9RiKk", "Best Christmas Pranks Of All Time — Just For Laughs Gags", 978, "Holiday")
    )
    private val starTrekTngPlutoClips = listOf(
        RetroClip("pluto_st_tng", "Star Trek 24/7 — Full Episodes (Pluto TV Live)", 3600, "TNG", streamUrl = "https://jmp2.uk/plu-5efbd39f8c4ce900075d7698.m3u8")
    )
    private val starTrekDs9PlutoClips = listOf(
        RetroClip("pluto_ds9_1", "Star Trek: Deep Space Nine 24/7 — Full Episodes (Pluto TV Live)", 3600, "DS9", streamUrl = "https://jmp2.uk/plu-65c69bbfd77d450008c7ffee.m3u8")
    )
    private val starTrekVoyPlutoClips = listOf(
        RetroClip("pluto_voy_1", "Star Trek: Voyager 24/7 — Full Episodes (Pluto TV Live)", 3600, "VOY", streamUrl = "https://jmp2.uk/plu-634dacf51d90320007fcd5fa.m3u8")
    )
    private val sabrinaPlutoClips = listOf(
        RetroClip("pluto_sabrina", "Sabrina the Teenage Witch 24/7 — Peak 90s After-School TV (Pluto Live)", 3600, "90s", streamUrl = "https://jmp2.uk/plu-6ad7c302365deb3f0242d25b.m3u8")
    )
    private val xFilesPlutoClips = listOf(
        RetroClip("pluto_xfiles", "The X-Files 24/7 — Paranormal & Sci-Fi Full Episodes (Pluto Live)", 3600, "90s", streamUrl = "https://jmp2.uk/plu-691b023a7613e09a8b209539.m3u8")
    )
    private val murderSheWrotePlutoClips = listOf(
        RetroClip("pluto_msw", "Murder, She Wrote 24/7 — Jessica Fletcher Mysteries (Pluto Live)", 3600, "80s", streamUrl = "https://jmp2.uk/plu-6aeb2344525f7ccedc0594c5.m3u8")
    )
    private val retroStrangeHlsClips = listOf(
        RetroClip("hls_retrostr", "RetroStrange TV — 24/7 Curated Cult, Weird & Vintage TV", 3600, "RETRO", streamUrl = "https://live.retrostrange.com/hls/stream.m3u8")
    )
    private val degrassiPlutoClips = listOf(
        RetroClip("pluto_degras", "Degrassi Classic Canada 24/7 — Full Episodes (Pluto Live)", 3600, "90s", streamUrl = "https://jmp2.uk/plu-62bdaf3470f09a000714a2f6.m3u8")
    )
    private val cheersPlutoClips = listOf(
        RetroClip("pluto_cheers", "Cheers 24/7 — Where Everybody Knows Your Name (Pluto Live)", 3600, "80s", streamUrl = "https://jmp2.uk/plu-62bdb7f0db2eb30007376d4d.m3u8")
    )
    private val goldenGirlsClips = listOf(
        RetroClip("up5k-WgJpYU", "23 Fan Favorite Golden Girls Scenes (Part 1)", 2385, "80s"),
        RetroClip("Ms1uYc28pD4", "Dorothy's Most Savage Moments — The Golden Girls", 879, "80s"),
        RetroClip("NSjBvI0ivnc", "The Golden Girls — Golden Moments Season 2", 2191, "80s"),
        RetroClip("5NGqVj9YPmU", "Sophia Petrillo: The OG Comeback Queen — Golden Girls", 622, "80s"),
        RetroClip("0OyuyLV0C7c", "The Best of Sophia Petrillo — The Golden Girls", 310, "80s"),
        RetroClip("tSsCBDD7syM", "Every Shady Pines Story — Best Moments of Sophia", 744, "80s")
    )
    private val steveIrwinClips = listOf(
        RetroClip("zMmw8_PJiT8", "Steve Irwin's Adventures in the Outback — The Crocodile Hunter", 3971, "90s"),
        RetroClip("0LcMHCY8vy4", "Steve Vs. The Craziest Crocs He's Ever Encountered — Crocodile Hunter", 3314, "90s"),
        RetroClip("lPOKwO_WWKg", "Steve's Wildest Croc Encounters — The Crocodile Hunter", 1325, "90s"),
        RetroClip("GA0L9Wio-IY", "Steve Irwin Meets The World's Most Venomous Snakes", 2956, "90s"),
        RetroClip("vSYYT-8ZeLg", "The Crocodile Hunter Wildest Moments Part 1", 991, "90s"),
        RetroClip("mlDXZywedvc", "Australia Zoo Tour with Steve Irwin", 201, "90s")
    )
    private val cherTvClips = listOf(
        RetroClip("nZXRV4MezEw", "Cher — Believe (Official Music Video 4K Remaster)", 237, "1998"),
        RetroClip("9n3A_-HRFfc", "Cher — If I Could Turn Back Time (Official Video)", 246, "1989"),
        RetroClip("k8ZWZw8kykw", "Cher Calls Dave An A**hole! — Classic David Letterman", 1045, "80s"),
        RetroClip("tXOgmvZyzxk", "Cher — Strong Enough (Official HD Remaster)", 247, "1999"),
        RetroClip("14yJ4fJJJjo", "The Sonny & Cher Comedy Hour — Hilarious Classic Bloopers", 462, "70s"),
        RetroClip("TOSZwEwl_1Q", "Cher — Gypsys, Tramps & Thieves (Classic Performance)", 173, "70s"),
        RetroClip("6pqr48mpnTM", "Best of Letterman & Cher Roasting & Flirting", 717, "90s"),
        RetroClip("ZM5qIJdBtX0", "Cher — The Shoop Shoop Song (It's In His Kiss)", 169, "1990"),
        RetroClip("8lpd6y-PUWI", "Cher Is A Hard Woman To Please — David Letterman", 492, "90s"),
        RetroClip("t0d3kCEsrkU", "Cher Explains What 'Nice' Really Means — Oprah Interview", 164, "90s")
    )
    private val divaTvClips = listOf(
        RetroClip("eH3giaIzONA", "Whitney Houston — I Wanna Dance With Somebody (4K Official Video)", 315, "1987"),
        RetroClip("qq09UkPRdFY", "Mariah Carey — Fantasy (4K Official Video)", 249, "1995"),
        RetroClip("j8fHNdrZTSI", "Céline Dion — It's All Coming Back to Me Now (Extended Official)", 460, "1996"),
        RetroClip("GuJQSAiODqI", "Madonna — Vogue (Official Music Video)", 294, "1990"),
        RetroClip("oGpFcHTxjZs", "Tina Turner — What's Love Got To Do With It (Official HD)", 227, "1984"),
        RetroClip("ZJL4UGSbeFg", "Shania Twain — Man! I Feel Like A Woman! (Official Video)", 235, "1997"),
        RetroClip("PIb6AZdTr-A", "Cyndi Lauper — Girls Just Want To Have Fun (Official Video)", 267, "1983"),
        RetroClip("OAwaNWGLM0c", "Janet Jackson — Rhythm Nation (Official Music Video)", 267, "1989"),
        RetroClip("p2Rch6WvPJE", "Toni Braxton — Un-Break My Heart (Official HD Video)", 274, "1996"),
        RetroClip("3JWTaaS7LdU", "Whitney Houston — I Will Always Love You (4K Official Video)", 274, "1992")
    )
    private val beauTvClips = listOf(
        RetroClip("S5a1efQvFNo", "Beau TV: Squirrels & Backyard Wildlife for Beauregard", 633, "DOG"),
        RetroClip("kBkU24z_iTk", "Beau TV: 10 Hours of Squirrels & Songbirds in 4K Nature", 36001, "DOG"),
        RetroClip("aBX9-cCrVAw", "Beau TV: Boisterous Boston Terriers Playing!", 482, "DOG"),
        RetroClip("NyC7pxHJYC4", "Beau TV: Chipmunks, Squirrels & Mountain Birds 4K", 29370, "DOG"),
        RetroClip("iWR9gwxW-4k", "Beau TV: Funniest Boston Terrier Playtime Compilation", 327, "DOG"),
        RetroClip("fP40ZgOiT2Q", "Beau TV: Entertaining Doggy Daycare & Happy Pups", 21448, "DOG"),
        RetroClip("KLHwDJHAVMY", "Beau TV: Silly Boston Terriers & Dog Friends", 686, "DOG"),
        RetroClip("pLQ6H91VPrI", "Beau TV: Calming Forest Birds & Woodland Squirrels", 36002, "DOG")
    )
    private val mash4077Clips = listOf(
        RetroClip("De2AYTlUU0I", "The Best of Hawkeye (Compilation) — M*A*S*H 4077th", 268, "70s"),
        RetroClip("NYu0844VZ2s", "Classic M*A*S*H 4077th Moments (Season 4)", 748, "70s"),
        RetroClip("1A-7ubCZrZE", "M*A*S*H 4077th Bloopers & Outtakes Gag Reel", 1348, "70s"),
        RetroClip("c2YOWVPlnl4", "M*A*S*H: Radar & First Appearance of Klinger", 193, "70s"),
        RetroClip("HUYp7lFidMM", "M*A*S*H: Classic Klinger Moments at the 4077th", 343, "70s"),
        RetroClip("Ywgv3WFRFB4", "Hilarious M*A*S*H 4077th Bloopers & Classic Scenes", 507, "70s"),
        RetroClip("kqySIwP4sog", "Hawkeye Pierce Best Classic Moments — M*A*S*H", 451, "70s"),
        RetroClip("DY2PTUCfTqU", "M*A*S*H Classic Cast Bloopers", 216, "70s")
    )
    private val gilligansIslandClips = listOf(
        RetroClip("jcBlSH_oB1Y", "Gilligan's Island — Gilligan's Best Moments (Warner Classics)", 640, "60s"),
        RetroClip("WDMMqdLpR5U", "Gilligan's Island — Classic Castaway Marathon", 1460, "60s"),
        RetroClip("OHEST_WXKt0", "Gilligan's Island — The Best of The Skipper", 667, "60s"),
        RetroClip("CTdw_lyU9HE", "Gilligan's Island — Best of Gilligan Compilation", 479, "60s"),
        RetroClip("7BeDPfhhBoQ", "Gilligan's Island — Classic Funny Clips", 399, "60s"),
        RetroClip("PSGKdYnVXsQ", "Gilligan & The Skipper — Classic Island Shenanigans", 319, "60s")
    )
    private val iDreamOfJeannieClips = listOf(
        RetroClip("m69vs3x6mnw", "I Dream of Jeannie — Full Episode (Season 1 Classic)", 1543, "60s"),
        RetroClip("w_-Sy0RGlTw", "I Dream of Jeannie — Full Episode (Dr. Bellows Classic)", 1521, "60s"),
        RetroClip("qjXObEPoD1A", "I Dream of Jeannie — Full Episode (Major Nelson Classic)", 1459, "60s"),
        RetroClip("AhylzRp2iuI", "Best Moments in I Dream of Jeannie (Fan Favorites)", 948, "60s"),
        RetroClip("bJk3iqsqSxc", "I Dream of Jeannie — Best of Dr. Bellows", 1252, "60s"),
        RetroClip("cdIXT0l5FRI", "I Dream of Jeannie — Classic Comedy Compilation", 796, "60s"),
        RetroClip("7Qm4zXHZIaw", "I Dream of Jeannie — Classic Barbara Eden Moments", 680, "60s")
    )
    private val santaNorthPoleClips = listOf(
        RetroClip("sDNbud62H24", "Santa Claus Village, Rovaniemi, Lapland in the Arctic Circle", 1541, "LIVE"),
        RetroClip("Lmhmldq-PBQ", "Santa Claus Village, Lapland Tour — Rovaniemi, Finland (4K)", 3856, "4K"),
        RetroClip("ga1_ZlxTUDg", "Inside Santa's Secret Toy Factory: How Elves Make Christmas Magic", 561, "XMAS"),
        RetroClip("OXq62H7BJXI", "Lapland Winter Wonderland 4K — Snow Villages & Reindeer Sleighs", 12213, "4K"),
        RetroClip("2hB3zjf7IoY", "Santa's Workshop North Pole — Classic Christmas Village", 252, "XMAS"),
        RetroClip("ZXxfvd7lWNg", "A Day at Porohaka Reindeer Farm, Rovaniemi Lapland", 163, "XMAS")
    )
    private val swtpntChannelClips = listOf(
        RetroClip("ZSYmQnYXurM", "SWTPNT: The Best Grey Sweatpants Lookbook", 994, "MEN"),
        RetroClip("Qw6cjjFifFA", "SWTPNT: 5 Ways Men Style Grey Sweatpants", 349, "MEN"),
        RetroClip("CY8mHGXPyL4", "SWTPNT: Men's Athletic & Loungewear Fitness Wardrobe", 304, "MEN"),
        RetroClip("5Sn9_7HajlM", "SWTPNT: Classic Grey Sweatpants Spotlight", 898, "MEN"),
        RetroClip("whVxnVKAhE4", "SWTPNT: Top Grey Joggers & Sweatpants Showcase", 409, "MEN"),
        RetroClip("NZ3MdNA7Ra4", "SWTPNT: Male Model Fitness & Studio Posing Guide", 450, "MEN")
    )
    private val twinkChannelClips = listOf(
        RetroClip("ShuwcI3A21I", "40 Most Handsome Male Supermodels of the 1980s & 1990s", 979, "90s"),
        RetroClip("TStHixxXr6U", "Valentino Menswear Paris 1997–1998 Runway Showcase", 697, "1997"),
        RetroClip("JpqsO_51Ayw", "River Phoenix Classic 90s Heartthrob Moments", 441, "90s"),
        RetroClip("8_nbOBAVqOg", "90s Teen Heartthrobs: River Phoenix, Jonathan Brandis & Classics", 2674, "90s")
    )
    private val boysChannelClips = listOf(
        RetroClip("VMBUTRr3B7I", "Ca-Rio-Ca Men's Swimwear — Miami Swim Week 4K Runway", 831, "MEN"),
        RetroClip("jglPjxqu5jU", "Ca-Rio-Ca Sunga Men's Swimwear Resort Full Show", 432, "MEN"),
        RetroClip("tlj-DhMWlIo", "Male Fitness Models Physique Showcase", 566, "MEN"),
        RetroClip("cqgikraQ6F8", "Classic Male Model Physique & Fitness Training", 441, "MEN"),
        RetroClip("YGiJbl1gaEY", "Australian Firefighters Calendar — Behind the Scenes", 189, "MEN"),
        RetroClip("5mJo02NoNAA", "Australian Firefighters Classic Calendar Photoshoot", 185, "MEN")
    )
    private val mtv80sClips = listOf(
        RetroClip("mRoL9zPr9-4", "1.5 Hours of Vintage MTV — Best Music Videos of 1986 w/ 80s Commercials", 5683, "1986"),
        RetroClip("euJiPVtiKIc", "1985 MTV Music Videos & VJ Commentary with Original Commercials", 5116, "1985"),
        RetroClip("LdUeEOvUehM", "80s Pop Selection — Classic Hits & Nonstop Music Video Mix", 3391, "80s"),
        RetroClip("djV11Xbc914", "a-ha — Take On Me (Official 4K Music Video)", 244, "1985"),
        RetroClip("Zi_XLOBDo_Y", "Michael Jackson — Billie Jean (Official Music Video)", 296, "1983"),
        RetroClip("Mqjxs6Jc_xc", "Top 100 Songs of the 1980s Countdown", 917, "80s")
    )
    private val afvPlutoClips = listOf(
        RetroClip("pluto_afv90", "America's Funniest Home Videos 24/7 (Pluto TV Live)", 3600, "90s", streamUrl = "https://jmp2.uk/plu-69172f1699758a0f03459c5b.m3u8")
    )
    private val blockbuster90sPlutoClips = listOf(
        RetroClip("pluto_blk90", "90s Blockbuster & Retro Action Movies 24/7 (Pluto TV Live)", 3600, "90s", streamUrl = "https://jmp2.uk/plu-69a9ae4d3bd16a4ed04240d7.m3u8")
    )
    private val newBrunswickClips = listOf(
        RetroClip("vvZ19y1_L5o", "Retro Flashback: Uptown Fredericton Early 1990s", 351, "90s"),
        RetroClip("Ho9FPPCzRc4", "Vintage Fredericton North — Classic New Brunswick", 160, "NB"),
        RetroClip("Tq31iNdM02U", "Canada Over the Edge — Bay of Fundy, New Brunswick (Full Ep)", 2998, "NB"),
        RetroClip("xxcP1rudWmQ", "Game of New Brunswick Thrones — This Hour Has 22 Minutes", 153, "NB"),
        RetroClip("wC6m2KNpcto", "The Bay of Fundy: 100 Billion Tons of Water Every Day", 503, "NB"),
        RetroClip("1xEYpuOW6ag", "50 Insane Facts About New Brunswick History & Culture", 1511, "NB")
    )
    private val history90sClips = listOf(
        RetroClip("7P_wWEVk42I", "The History Channel 1996 — Full Vintage Broadcast Block", 10219, "1996"),
        RetroClip("zUIlyzl4qgU", "Modern Marvels: Great Inventions (Full Episode)", 3798, "90s"),
        RetroClip("SfNtjp2k_Us", "Ancient Mysteries: The Lost Ark (1994) w/ Leonard Nimoy", 2785, "1994"),
        RetroClip("yVi-d23RdVc", "Ancient Mysteries: Atlantis — The Lost Civilization", 2787, "90s"),
        RetroClip("-7srmwMITKI", "Modern Marvels: Cotton & Industrial History (Full Episode)", 2685, "90s"),
        RetroClip("fliQFClQ6nU", "History Channel Special: Prehistoric Survival", 5433, "90s")
    )
    private val discoveryCanada90sClips = listOf(
        RetroClip("WgRe-2jlm_U", "How It's Made — Travel Essentials Full Compilation", 3810, "90s"),
        RetroClip("CAVxchcJWDw", "How It's Made: Chocolate, M&Ms, Yogurt & Lollipops", 2053, "90s"),
        RetroClip("caQn7aG97x0", "Mayday Air Crash Investigation — American 965 Full Documentary", 3121, "90s"),
        RetroClip("44UywhH4B1M", "Mayday Air Disaster — Mystery Crash Full Episode", 2676, "90s"),
        RetroClip("Ri-TIreAj3I", "Daily Planet — Discovery Channel Canada Classic", 424, "CAN"),
        RetroClip("TmbnJ2bKK9I", "Daily Planet Canada: 100th Anniversary of Flight", 1413, "CAN")
    )
    private val vhs85FreshClips = listOf(
        RetroClip("aObe-ng1DOg", "Wendy's 'Grill Skill' 1989 Rap Training Video (Full)", 928, "1989"),
        RetroClip("7HpCJov3Uj0", "Pizza Hut 1988 Employee Training Video (Full VHS)", 1007, "1988"),
        RetroClip("a7HUqrNtfM4", "Blockbuster Video University — 1990 Training Tape", 1020, "1990"),
        RetroClip("CLm36MpPSeM", "McDonald's 1982 Training Video: Countdown to Profitability!", 1854, "1982"),
        RetroClip("vVRtsopCBWM", "McDonald's 1988 Training VHS: Hostessing at McDonald's", 1430, "1988"),
        RetroClip("pV2gV_Q6KGw", "Pizza Hut Classic Salad Bar & Beverage Training VHS", 835, "1988")
    )
    private val wonderfulWorldOfDisneyClips = listOf(
        // Verified playable ABC Wonderful World of Disney & 90s/00s Disney TV Movies
        RetroClip("_nCpUpF5Xzk", "Principal Takes A Holiday (1999) — ABC Wonderful World of Disney", 5400, "1999"),
        RetroClip("ert3iDATOuw", "Geppetto (2000) — ABC Wonderful World of Disney Full Movie", 5400, "2000"),
        RetroClip("6tD7TPD62Ig", "Toothless (1997) — Wonderful World of Disney Full Movie", 5085, "1997"),
        RetroClip("5s23e9VNy7M", "The Young Loner — Walt Disney's Wonderful World of Color (1968)", 3200, "1968"),
        RetroClip("il6j30qs7Vg", "The Other Me (2000) — Disney Channel Original Movie", 5100, "2000"),
        RetroClip("NHgqMVVOXuM", "Halloweentown High — Full Disney TV Movie", 4920, "2004"),
        // Verified playable Classic Disney Animated Features & Vintage Marathons
        RetroClip("P5AHo-OtinE", "Dumbo (1941) — Classic Disney Full Feature", 3840, "1941"),
        RetroClip("XMxgyeCpy5Q", "Snow White and the Seven Dwarfs — Classic Full Feature", 4980, "1937"),
        RetroClip("KkHSZvlEYPM", "Bambi (1942) — Classic Disney Full Feature", 4004, "1942"),
        RetroClip("PlKn26Dca64", "The Jungle Book (1967) — Classic Disney Full Feature", 4683, "1967"),
        RetroClip("iS_uc4mXrD0", "The Fox and the Hound (1981) — Classic Animated Feature", 4975, "1981"),
        RetroClip("ErX9Rn_rW4w", "Classic Mickey Mouse Cartoons — 1 Hour Non-Stop Marathon", 3600, "Classic"),
        RetroClip("UM7oevfBdJc", "Classic Goofy Cartoons — Over 1 Hour Non-Stop", 3720, "Classic"),
        RetroClip("0kmdLOsAvTI", "Disney Sing-Along Songs: Disneyland Fun (HD VHS)", 1800, "1990"),
        RetroClip("mOQLt5bG63Y", "Disney's Sing-Along Songs Vol. 2 (HD VHS)", 1800, "1991")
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
    private val retroMoviesClips = listOf(
        RetroClip("i3gSfaQEQEg", "VHS Logos from the 80s and 90s", 918, "80s/90s"),
        RetroClip("61Va6kpY6rc", "Without Warning (1980) | Full Sci-Fi Horror Movie | Jack Palance & Martin...", 5792, "1980"),
        RetroClip("f2brfaHBZmw", "Devil Man: The Birth Full Movie (VHS tape, Anime, 1994)", 3234, "1994"),
        RetroClip("DSmIolKETsQ", "3 Hours of Retro Halloween Horror Anthology TV With Commercials (1980s199...", 11391, "80s/90s"),
        RetroClip("lVhteQhrT1A", "UNSPEAKABLE ACTS - TV MOVIE 1990 - FULL VHS RIP LOST AND FOUND BEST ONLIN...", 6977, "1990"),
        RetroClip("lyGy985663g", "The Ultimate VHS Movie Marathon - 80s & 90s TV & DAD Movies", 831, "80s/90s"),
        RetroClip("MnSRbispKSg", "90s Disney VHS previews", 5887, "80s/90s"),
        RetroClip("OBLby-KwVZU", "15 Minutes of Trailers, Commercials & Ads from the 1990s! | VHS Preview N...", 848, "80s/90s"),
        RetroClip("WR45uKBPkbc", "1990 Movie TV Spots (Trailers) Compilation", 1272, "1990"),
        RetroClip("yM7QKhysm4Q", "90s Horror Movie Trailers (Compilation) VOL.1 | Ian Lives", 2758, "80s/90s")
    )
    private val comedyStandupClips = listOf(
        RetroClip("V8RCFW4PmhM", "1 Hour Of 90s Stand Up Comedy | #1", 4082, "90s"),
        RetroClip("1U_lFasbIto", "Are You Afraid of the '90s? Roasting '90s TV and movies | Rob Anderson FU...", 4730, "90s"),
        RetroClip("pPlfRlcakBE", "Norm Macdonald One Night Stand 1991 HBO Stand Up Special", 1615, "1991"),
        RetroClip("coC4t7nCGPs", "Chris Rock - Bring The Pain (1996) FULL SHOW [Stand Up Comedy]", 3499, "1996"),
        RetroClip("rz1FkcfGgbk", "1 Hour Of 90s Stand Up Comedy | #2", 3644, "90s"),
        RetroClip("MzvjcIDxV2w", "Eddie Griffin: Voodoo Child (1997) | Full Stand-Up Comedy Special #comedy...", 3389, "1997"),
        RetroClip("t8H-02tjdTo", "1990s Commercials Vol. 204: Comedy Central", 302, "90s"),
        RetroClip("SUd78EsNbRE", "These Ads Are So 90s They Probably Called You Collect | Comedy Central -...", 1595, "90s"),
        RetroClip("x6VxVRzvYOE", "Vintage TV Commercials from the 90s! 7 Hours!!", 25109, "90s"),
        RetroClip("deX60ClSHZE", "Comedy central 2001 Full episodes W/ bumps/ Commercials", 7416, "2001")
    )
    private val oldTimeTvClips = listOf(
        RetroClip("GSRXPwIR3AE", "Little House on the Prairie (1974 Pilot Movie)", 4676, "1974"),
        RetroClip("2R6m1LMenRI", "Anne of Green Gables (1985) — Anne & Gilbert Classic Scenes", 2154, "1985"),
        RetroClip("m69vs3x6mnw", "I Dream of Jeannie — Season 1 Full Episode", 1543, "1965"),
        RetroClip("GVAcwdCf3Jw", "Lassie — The Watch Dog (Full Classic Episode)", 1518, "Classic"),
        RetroClip("N81Gr1n0V6Q", "Bewitched — Classic Samantha & Darrin Moments", 2656, "1960s"),
        RetroClip("hqJGxxj10UY", "The Castaways on Gilligan's Island (1979 Full TV Movie)", 4017, "1979"),
        RetroClip("YOviRIccnys", "Anne of Avonlea — Classic Feature Broadcast", 3104, "1987"),
        RetroClip("OwKx8XJhTYg", "Little House on the Prairie — 50 Minutes of Classic Prairie Drama", 2970, "1970s"),
        RetroClip("towzrxGRrLo", "Road to Avonlea — Gus & Felicity Classic Scenes", 1364, "1990s"),
        RetroClip("w_-Sy0RGlTw", "I Dream of Jeannie — Dr. Bellows Full Episode", 1520, "1960s"),
        RetroClip("j7-8xR3CkPE", "The Andy Griffith Show — Barney Fife's Funniest Moments", 1208, "1960s"),
        RetroClip("Um8bF-GoAoI", "Lassie: The Miracle (1970 Full TV Movie)", 5721, "1970"),
        RetroClip("jcBlSH_oB1Y", "Gilligan's Island — Gilligan's Best Classic Moments", 639, "1960s"),
        RetroClip("V3GKmehi6Ts", "Bewitched — Top Classic Spellbound Moments", 1209, "1960s"),
        RetroClip("z1PcxSSH4VM", "I Love Lucy — 45 Minutes of Classic Comedy", 2670, "1950s"),
        RetroClip("BNkIDbc16Rw", "Little House on the Prairie — Season 3 Heartfelt Moments", 2455, "1970s"),
        RetroClip("fWVk9epeOTw", "I Dream of Jeannie — Crazy Storm (Full Episode)", 1458, "1960s"),
        RetroClip("jYWh1g_9K1o", "The Beverly Hillbillies — S01E01 The Clampetts Strike Oil (1962)", 1492, "1962"),
        RetroClip("GqxIZ0GPzcc", "The Dick Van Dyke Show — S05E29 Full Episode", 1526, "1960s"),
        RetroClip("ZhDQ4pGwWNI", "Road to Avonlea — 1989 CBC Behind-the-Scenes Special", 386, "1989"),
        RetroClip("IWU6gfcskTA", "The Carol Burnett Show — S09E16 w/ Betty White (Full Episode)", 3091, "1970s"),
        RetroClip("Eo-xAgU5KK4", "I Dream of Jeannie — A Tiger Attacks Major Nelson (Full Episode)", 1518, "1960s"),
        RetroClip("78a1wo0zUgc", "Bonanza — The Savage (Full HD Classic Episode)", 2574, "1960s"),
        RetroClip("fkFDKu54ZfU", "Danny Meets Andy Griffith — Classic 1960 Full Episode", 1562, "1960"),
        RetroClip("82K8tVkqUJo", "The Beverly Hillbillies — S01E02 Getting Settled (1962)", 1518, "1962"),
        RetroClip("DMJUxeFrYsc", "The Dick Van Dyke Show — S03E15 Full Episode", 1498, "1960s"),
        RetroClip("x0V2GLAQ61Y", "Lassie: The Painted Hills (1951 Full Classic Movie)", 4103, "1951"),
        RetroClip("FFE6Ihp3kz0", "Highway to Heaven — S01E01 Pilot w/ Michael Landon (Full Episode)", 2716, "1984")
    )
    private val actionAdventureClips = listOf(
        RetroClip("kxHQmRgcWis", "Matt Houston - 80's Private Detective tv series 1982 to 1985", 5628, "1982"),
        RetroClip("vGi4JXIu54w", "Hunter: Episode 1 - Hunter | Full Episode", 5798, "80s/90s"),
        RetroClip("Y6BXaGEuqxo", "Space: 1999: Season 1 Episode 1 - Breakaway (Full Episode)", 3052, "1999"),
        RetroClip("CM9OlU8A1RU", "Unsolved Mysteries with Robert Stack - Season 1 Episode 1 - Full Episode", 2898, "80s/90s"),
        RetroClip("j957HRELsSk", "Lost 80's Show! Automan S01 E01", 4552, "80s/90s"),
        RetroClip("wfrxNtFw4YY", "The Octagon (1980) | Full Martial Arts Movie | Chuck Norris Ninja Action", 6214, "1980"),
        RetroClip("22ZMKtFy6HI", "60 Minutes of 90s Commercials from Saturday Morning Cartoons Commercial N...", 3600, "80s/90s"),
        RetroClip("TLV0qj067rc", "The Greatest Collection of Kids TV Commercials Ever From the Year 1995 V527", 2810, "1995"),
        RetroClip("KyBcToJTHLU", "1996 SATURDAY MORNING CARTOONS | FULL Episodes with Commercials | JBuck's...", 15373, "1996"),
        RetroClip("EwBX_9SXAJw", "Best 90's Cartoon Intros - Classic TV", 741, "80s/90s")
    )
    private val news90sClips = listOf(
        RetroClip("ASuG1MPMwBw", "Late 90s KTVU News Clips and Retro Commercials", 5090, "90s"),
        RetroClip("yLeZwmElpN8", "90's Commercials Vol. 300", 2614, "90s"),
        RetroClip("AeRTwWCCRaA", "One hour of late 90s basic cable TV commercials - 1990s Commercial compil...", 3639, "90s"),
        RetroClip("I2htks2D0aI", "90's Commercials - NBC December 1994 Part 2", 704, "1994"),
        RetroClip("2OVny9f3TIk", "CBS Evening News with Walter Cronkite - WBBM Channel 2 (Complete Broadcas...", 1887, "90s"),
        RetroClip("bV3pd-F1caQ", "CBS Evening News, April 29, 1986 (Part 1)", 835, "1986"),
        RetroClip("L5v0Ug8Cxq0", "CBS Evening News, December 9, 1980 (Tape 1)", 386, "1980"),
        RetroClip("dRfRINf-JXk", "CBS Evening News - 1981-12-30", 1772, "1981"),
        RetroClip("q2sz0sDt-UI", "[OUTDATED] CBS Evening News Closing themes 1987-2026", 625, "1987"),
        RetroClip("ERoKLr6nlN8", "CBS Evening News - 1981-12-19", 1679, "1981")
    )
    private val discoverySpaceClips = listOf(
        RetroClip("sS7Pm-JQKoM", "\"Discovery Channel\" (Complete Broadcast, 1997) on cabletv from NYC, USA", 20594, "1997"),
        RetroClip("jG6n79bNjbU", "1997 Discovery Channel Sunday Evening- Full Program Block - 3hours with #...", 10374, "1997"),
        RetroClip("dRIRISqdebo", "Watergate Episode 1: \"Break-In,\" Discovery Channel, August 7, 1994", 3390, "1994"),
        RetroClip("-K3g7rJ7YiE", "Discovery Channel - Paranormal Documentary from the series \"On the Inside...", 2646, "90s"),
        RetroClip("VAi6U4ikt3Q", "Justice Files: Kids Who Kill (Early 90's true crime full documentary)", 3525, "90s"),
        RetroClip("9d-f5og6ONk", "Discovery Channel Wonders of Nature - Polar Bears: Shadows on the Ice (1997)", 1890, "1997"),
        RetroClip("uMlmL5GUThY", "1994 Space Shuttle Documentary HD", 5473, "1994"),
        RetroClip("_6OTlK8LVu8", "The Columbia Disaster: CNN Live Coverage Part 1", 26287, "90s"),
        RetroClip("wiBRt5bvDKc", "From the NBC4 archives: Jan. 28, 1986 Space Shuttle Challenger tragedy", 309, "1986"),
        RetroClip("2etW3w9JwK4", "Shuttle Challenger full 4 hour live NASA feed 1986/1/28", 14422, "1986")
    )
    private val cookingHomeClips = listOf(
        RetroClip("5fjKof-KjhE", "Julia Child's Kitchen Wisdom | Free Full Documentary", 4907, "80s/90s"),
        RetroClip("N40qglGNRlA", "French Omelette | The French Chef Season 1 | Julia Child", 1743, "80s/90s"),
        RetroClip("PeYsNMn_35E", "The Potato Show | The French Chef Season 1 | Julia Child", 1747, "80s/90s"),
        RetroClip("aU8BhMYpJaQ", "French Onion Soup | The French Chef Season 1 | Julia Child", 1743, "80s/90s"),
        RetroClip("vijibDontnU", "Lasagne a la Francaise | The French Chef Season 7 | Julia Child", 1720, "80s/90s"),
        RetroClip("E5lviDEliVU", "Soup - Four Classics | Julia & Jacques Cooking at Home (S1E9) - Full Episode", 1479, "80s/90s"),
        RetroClip("Jok7VlJxjos", "Recreate Chinese Restaurant Favorites at Home | Yan Can Cook | KQED", 1457, "80s/90s"),
        RetroClip("irq6z5LX9oE", "Teriyaki Beef with Rainbow Vegetables | Yan Can Cook | KQED", 1493, "80s/90s"),
        RetroClip("w1XuKyQ9lRI", "Hunan Beef with Broccoli | Yan Can Cook | KQED", 1492, "80s/90s"),
        RetroClip("GvjsZc2xdhs", "Five spice pork chop | Yan Can Cook | KQED", 1582, "80s/90s")
    )
    private val horrorCreatureClips = listOf(
        RetroClip("XNvdRdn25iQ", "AYAOTD - Are You Afraid Of The Dark? Original Pilot Airing - Nickelodeon...", 1535, "90s"),
        RetroClip("6agq7b6U_Q0", "Are You Afraid of the Dark? 204 - TheTale of the Thirteenth Floor | HD -...", 1462, "90s"),
        RetroClip("G3gebvDfwB8", "Are You Afraid of The Dark? | FULL Season 1 Compilation | All 13 Episodes", 18298, "90s"),
        RetroClip("FSqWW9VyrY0", "90's Kids Shows: Are You Afraid of the Dark? - The Tale Of The Fire Ghost...", 1432, "90s"),
        RetroClip("I5F1U3wxJmg", "Are You Afraid of the Dark? The Tale of The Dark Music | Season 1: Episode 9", 1476, "90s"),
        RetroClip("OXtR2rdK8zg", "Are You Afraid of The Dark? | The Tale of The Twisted Claw | Season 1: Ep...", 1439, "90s"),
        RetroClip("gjo9GJ5o6BY", "7 Hours of Retro Sci-Fi & Horror Anthology TV With Commercials (1980s1990...", 24510, "90s"),
        RetroClip("4msU9-1DrH4", "10 hr - Creepy & Funny Late Night Horror TV & Retro Commercials - Cursed...", 37762, "90s"),
        RetroClip("OW6sxFCgoS4", "9+ Hours of Creepy Late Night Horror TV & Retro Commercials | Cursed VHS...", 33838, "90s"),
        RetroClip("l-G9m_15j0Q", "11 hr - Creepy & Funny Late Night Horror TV & Retro Commercials - Cursed...", 40373, "90s")
    )
    private val best90sSitcomsClips = listOf(
        RetroClip("RelVRjm0sPM", "Seinfeld — Funniest Scenes Marathon", 6639, "90s"),
        RetroClip("ZMO16A7M0Lg", "The Fresh Prince of Bel-Air — S06E09 There's The Rub", 1246, "1995"),
        RetroClip("Q6TvU_rXo50", "Frasier — Classic Seattle Best Moments", 1721, "90s"),
        RetroClip("UV-3zm0tEfM", "3rd Rock from the Sun — Full Episodes Marathon", 6164, "90s"),
        RetroClip("9PeBwM3fStc", "Home Improvement — Best of Tim Taylor (Season 1)", 2506, "1991"),
        RetroClip("zpnWCKLA4_U", "The Golden Girls — Full Episode HD: That Was No Lady", 1479, "90s"),
        RetroClip("MJtPmeC1MfY", "Saved by the Bell — 30th Anniversary Classic Episodes", 1642, "90s"),
        RetroClip("hzhXEXzquf0", "Seinfeld — Classic Power Hour", 3696, "90s"),
        RetroClip("HU0pUEZ3V1I", "The Fresh Prince of Bel-Air — Season 1 Funny Moments", 2473, "1990"),
        RetroClip("HSrsvRMacbo", "Frasier & Niles — Best Sibling Duo on 90s TV", 1500, "90s"),
        RetroClip("aLkOdvWt0Kk", "Married... With Children — Try Not To Laugh Marathon", 8210, "90s"),
        RetroClip("CbkBl57XHrs", "3rd Rock from the Sun — S01E09 Ab-Dick-ted", 1293, "1996"),
        RetroClip("xj_4-9aAxLc", "Home Improvement — Season 2 Classic Gags (1992)", 1505, "1992"),
        RetroClip("d6PdKxwY_RE", "The Golden Girls — Season 1 Full Episodes Marathon", 4669, "Classic"),
        RetroClip("WenRur5jJI8", "Saved by the Bell — Full Marathon Broadcast", 16625, "90s")
    )
    private val xmasRelocatedArchiveClips = listOf(
        RetroClip("wy2dkDgO7sY", "Married... With Children — Christmas Episode: You Better Watch Out", 1392, "90s"),
        RetroClip("WFTnGCzlV4c", "The Ricki Lake Show — 1996 Christmas Special VHS Rip", 3398, "1996"),
        RetroClip("50mhYBMHBfk", "2 1/2 Hours of 1990s QVC Shopping Network Footage: The Holiday Edition", 8892, "90s"),
        RetroClip("PmlotNx0Vfo", "The Red Green Show — A Lot Like Christmas (Full Episode)", 1346, "CBC"),
        RetroClip("p8r4zeCfb1Y", "The Wonderful World of Disney: Holiday Spectacular Full Special", 5100, "Special")
    )
    private val nostalgia90sMixClips = listOf(
        RetroClip("vLlWrt-zmTo", "Microsoft Windows 95 Video Guide w/ Jennifer Aniston & Matthew Perry", 3392, "1995"),
        RetroClip("TKQR52mnk0k", "Legends of the Hidden Temple — The Ivory Hunting Horn of Roland", 1467, "90s"),
        RetroClip("Pc_yHON1oiQ", "Blockbuster Video 1990 Employee Training Tape — Buster Sales", 488, "1990"),
        RetroClip("nG_4BnQg9SM", "MTV The Grind Spring Break 1996 (Host: Halle Berry) Full Episode", 1872, "1996"),
        RetroClip("opct3hjxtCo", "90s Internet, AOL, Yahoo, Sprint & IBM TV Commercials", 584, "90s"),
        RetroClip("6ht3zgz1k_k", "Saturday Night Live — 50 Funniest Classic Moments", 1810, "90s"),
        RetroClip("fxB8f3XnSGM", "MuchMusic Canada (Mid-1990) Host Segments & Commercials", 1864, "1990"),
        RetroClip("a7HUqrNtfM4", "Blockbuster Video University — 1990 Orientation VHS", 1020, "1990"),
        RetroClip("V3DE3K_-_Ec", "Legends of the Hidden Temple — Full Classic Episode", 1445, "90s"),
        RetroClip("22ZMKtFy6HI", "60 Minutes of 90s Saturday Morning Commercials", 3600, "90s"),
        RetroClip("mCQGUeAZTj4", "MTV Spring Break Live Concert — Lit & Late 90s Rock", 561, "90s"),
        RetroClip("jvuwKc0ep8k", "Saturday Night Live — Legendary Comedy Duos", 2058, "90s"),
        RetroClip("ywNh40vWfjE", "Retro 90s & Y2K Computer and Dial-Up Internet Ads", 513, "90s"),
        RetroClip("crK5uk9xYEI", "The Ricki Lake Show — Classic 90s Daytime Talk Full Episode", 2416, "90s"),
        RetroClip("7CXT_vISgFc", "Rad 90s Toy Commercials Throwback Vault", 815, "90s"),
        RetroClip("NEesmx9xBo8", "MTV Late Night (May 1990) Music Videos w/ Commercials", 12186, "1990")
    )
    private val kids80sClips = listOf(
        RetroClip("jpx_Vl4Rksk", "What Happens If You Give a Mouse a Cookie? | Full Episodes | Reading Rainbow", 4776, "80s"),
        RetroClip("sakjI-tdfiI", "Little Ninos Pizzeria | Reading Rainbow | Full Episode | @Kidzuko", 1705, "80s"),
        RetroClip("TT8BJ04GkV4", "Exploring New York at Night with Reading Rainbow | Educational Videos for...", 4707, "80s"),
        RetroClip("Iz-NiQK0qDM", "Germs Make Me Sick! | Reading Rainbow | Full Episode | @Kidzuko", 1694, "80s"),
        RetroClip("WedK7QTz2iw", "A Story About Being a Good Friend! | Full Episode | Reading Rainbow", 4699, "80s"),
        RetroClip("CZeeT1RaqZI", "Martha Speaks | Reading Rainbow | Full Episode | @Kidzuko", 1686, "80s"),
        RetroClip("NQWCAKOtpNo", "(REUPLOAD) ABC Saturday Morning Cartoons 1988 Full Episodes With Commercials", 18007, "1988"),
        RetroClip("BPULScVTDNQ", "Saturday Morning Cartoons From The 80s With Commercials", 13541, "80s"),
        RetroClip("6xl8zZUN_VA", "1980s Saturday Morning Cartoon Mix w/ Retro Commercials & Bumpers", 14672, "80s"),
        RetroClip("ckFT9iO8cx4", "NBC Saturday Morning Cartoon Line Up with Commercials (1985)", 10980, "1985")
    )
    private val infomercialsQvcClips = listOf(
        RetroClip("ZgANT4UCkpE", "30pcknives", 871, "90s"),
        RetroClip("B13TnJgMvtY", "Pasta Maker Informercial", 1773, "90s"),
        RetroClip("i-LGw9rlgZg", "Ron Popeils 5in1 Fryer Full Informercial HD", 1690, "90s"),
        RetroClip("5XP7Wk-JHko", "Ronco \"Pro\" model (Part 1 of 3)", 632, "90s"),
        RetroClip("XIhkP1dGzHA", "GLH Instructional Video (1995)", 1764, "1995"),
        RetroClip("LJkcGHGWkP0", "Home Shopping Network - QVC - Infomercials", 10269, "90s"),
        RetroClip("9brDibp3vpM", "90s QVC - The Computer Shop Anniversary 1997", 4484, "1997"),
        RetroClip("YlHCSmzsylU", "QVC Network 1992", 15103, "1992"),
        RetroClip("31_PuNT7oe0", "4 Hours of QVC Network February 7th 1990", 15214, "1990")
    )
    private val bobRossClips = listOf(
        RetroClip("vrAMRxBB5KI", "Bob Ross - Secluded Bridge (Season 10 Episode 4)", 1648, "Classic"),
        RetroClip("pfWV8NkotvU", "Bob Ross - Indian Summer (Season 21 Episode 9)", 1681, "Classic"),
        RetroClip("9BHWlbjd95c", "Bob Ross - An Arctic Winter Day (Season 26 Episode 6)", 1491, "Classic"),
        RetroClip("46vI20697HI", "Bob Ross - Winter Mountain (Season 12 Episode 13)", 1654, "Classic"),
        RetroClip("kNZssD9zWlw", "Bob Ross - Frozen Solitude (Season 13 Episode 2)", 1629, "Classic"),
        RetroClip("8satX-hLkuI", "Bob Ross - Winter Frost (Season 10 Episode 12)", 1665, "Classic"),
        RetroClip("JdXCoxkOdwQ", "Bob Ross - Splendor of a Snowy Winter (Season 27 Episode 11)", 1490, "Classic"),
        RetroClip("mUJoNLWQ1yI", "Bob Ross - Warm Winter Day (Season 8 Episode 3)", 1657, "Classic"),
        RetroClip("81QKellPA70", "Bob Ross - Cabin in the Woods (Season 4 Episode 7)", 1582, "Classic"),
        RetroClip("gYuH4Ilqdhs", "Bob Ross - Peaceful Reflections (Season 15 Episode 4)", 1645, "Classic"),
        RetroClip("4XxClvPZ1RE", "Bob Ross - Gray Mountain (Season 24 Episode 1)", 1647, "Classic"),
        RetroClip("DFQlu6eqrBo", "Bob Ross - Anatomy of a Wave (Season 5 Episode 9)", 1679, "Classic"),
        RetroClip("DqhzxdkdQS0", "Bob Ross - Mountain Waterfall (Season 5 Episode 1)", 1621, "Classic"),
        RetroClip("uBRKVa7sy1Q", "Bob Ross - Waterfall in the Woods (Season 19 Episode 6)", 1639, "Classic")
    )
    // Archived Christmas Muppet specials — preserved intact for Holiday Dial (RetroSeasonMode.HOLIDAY)
    private val xmasMuppetsClips = listOf(
        RetroClip("zWYndh3GmVM", "A Muppet Family Christmas (1987 Full Broadcast w/ Ads)", 3305, "1987"),
        RetroClip("wmDH9x_YT-s", "Emmet Otter's Jug-Band Christmas (Full Movie)", 3120, "1977"),
        RetroClip("gtQJYbTemfo", "The Christmas Toy (1986 Jim Henson Full Broadcast w/ Ads)", 3665, "1986"),
        RetroClip("Ctee63aUcrs", "John Denver and the Muppets: A Christmas Together", 3480, "1979"),
        RetroClip("MYHjbDtXI70", "A Muppet Family Christmas (Full YTV Broadcast)", 3540, "2000"),
        RetroClip("xji_h2WDL6E", "The Making of The Muppet Christmas Carol (Dec 1992)", 1014, "1992"),
        RetroClip("GduZhqftUn8", "Emmet Otter's Jug-Band Christmas Outtakes", 300, "1977")
    )
    // Restored & expanded year-round non-Christmas Muppets pool (13.63+ verified hours)
    private val muppetsClips: List<RetroClip> get() = RetroCatalog2027Pools.muppetsRestoredNonXmasClips
    private val ytvCanadaClips = listOf(
        RetroClip("GjpuzXi4XMM", "Keep It Weird on YTV - Full One Hour Broadcast Block w/ Ads", 3728, "YTV"),
        RetroClip("iigetYzD1Ls", "YTV The Zone (1996) feat. PJ Fresh Phil & Snit", 271, "1996"),
        RetroClip("3ffqj0e381Q", "YTV Uh Oh! Full Episode with 90s Canadian Commercials", 1320, "90s"),
        RetroClip("ZjhGDBAClqY", "YTV Video & Arcade Top 10 - Alien vs Predator & Super Metroid", 1560, "90s"),
        RetroClip("inKdUICLmXY", "ReBoot - S01E01 - The Tearing (Classic YTV)", 1388, "1994"),
        RetroClip("db7yy3qhxL0", "YTV The Zone with PJ Phil (1995)", 297, "1995"),
        RetroClip("ljo7ZI5OeNs", "YTV Uh Oh! Classic Full Episode", 1680, "90s"),
        RetroClip("wDoLFeXW4WU", "YTV Video & Arcade Top 10 #760", 1440, "90s"),
        RetroClip("vF1t9hKO3wE", "60+ Minutes of Vintage YTV Commercials & Promos", 4038, "YTV"),
        RetroClip("9jDkclJk4UE", "YTV Uh-Oh! Game Show Ep 523", 1320, "90s"),
        RetroClip("OWFm2qU0k5o", "YTV Video & Arcade Top 10 #308", 1500, "90s"),
        RetroClip("-BIExEbeldw", "YTV Commercial Breaks - December 8, 1995", 770, "1995"),
        RetroClip("BttB8fMTwzo", "YTV Uh-Oh! Game Show Ep 437", 1380, "90s"),
        RetroClip("be7GF-5CDG0", "YTV Video & Arcade Top 10 #763", 1380, "90s"),
        RetroClip("gmp4Se5h7Xo", "YTV Commercials - April 20, 1996", 516, "1996"),
        RetroClip("qn8qy_i7MKo", "PJ Fresh Phil & Snit Live YTV Reunion", 7380, "YTV")
    )
    private val classic90sToonsClips = listOf(
        RetroClip("2khotUHPvpo", "The Disney Afternoon (1990s) Full Weekday Cartoon Block w/ Ads", 7187, "90s"),
        RetroClip("DuRooUjinHw", "DuckTales S01E03 - Treasure of the Golden Suns", 1371, "1987"),
        RetroClip("0AFK4Q8LkgI", "ABC Presents The Adventures of Teddy Ruxpin (1985 TV Movie Pilot)", 2880, "1985"),
        RetroClip("17GJLmSyp1w", "The Disney Afternoon: TaleSpin, Rescue Rangers & Darkwing Duck", 845, "90s"),
        RetroClip("AMbi-e1FxAc", "The Adventures of Teddy Ruxpin E05 - Escape from Treacherous Mountain", 1260, "1987"),
        RetroClip("SHVSl0GBSuk", "Disney Afternoon (Nov 16, 1990) Full Broadcast Block", 1961, "1990"),
        RetroClip("5mbAntjsG48", "The Adventures of Teddy Ruxpin E07 - Grubby's Romance", 1260, "1987"),
        RetroClip("-mIAdlReipA", "Inspector Gadget Classic S02E20 - Gadget and Old Lace", 1260, "1985"),
        RetroClip("AOmqrzbOcfI", "Disney Afternoon Mickey's Starland (1992 Rescue Rangers & TaleSpin)", 1020, "1992"),
        RetroClip("uZ9nFSybEuo", "The Adventures of Teddy Ruxpin E45 - The Big Escape", 1260, "1987"),
        RetroClip("mPBmRfcXCjc", "Disney's Adventures of the Gummi Bears Classic", 673, "1985"),
        RetroClip("AfxJ-T7dVnQ", "The World of Teddy Ruxpin Vol. 3 (1987 VHS)", 1620, "1987"),
        RetroClip("USV3mXEWFeM", "The Care Bears Adventure in Wonderland (1987 Full Movie)", 4500, "1987"),
        RetroClip("DrjV4LNT_KA", "Classic Care Bears - Grams Bear's Stories", 2220, "80s")
    )
    private val heritageMinutesClips = listOf(
        RetroClip("Pii2-9E-xD4", "Top 10 Canadian Heritage Minutes Compilation", 720, "Canada"),
        RetroClip("pUOG2g4hj8s", "Heritage Minutes: Wilder Penfield (Burnt Toast)", 62, "1991"),
        RetroClip("G9hJK4fCq4U", "Concerned Children's Advertisers: The North American House Hippo", 62, "1999"),
        RetroClip("xiJJIacdF-E", "Heritage Minutes: Basketball (Dr. James Naismith)", 61, "1991"),
        RetroClip("ERAkFtlwCWM", "Most Watched Canadian Heritage Minutes Marathon", 660, "Canada"),
        RetroClip("rw-FbwmzPKo", "Heritage Minutes: Halifax Explosion", 61, "1991"),
        RetroClip("DZStWWVqkh0", "Heritage Minutes: Underground Railroad", 62, "1993"),
        RetroClip("MlA6oEs3C18", "Heritage Minutes: Winnie", 61, "1996"),
        RetroClip("Tao7ma4jxUQ", "Heritage Minutes: Valour Road", 61, "1991"),
        RetroClip("r00yaFwZ5bc", "Heritage Minutes: Sam Steele", 61, "1998"),
        RetroClip("EdOIn_IqwsE", "Heritage Minutes: Avro Arrow", 61, "1995"),
        RetroClip("_L-vL5NFkYA", "Heritage Minutes: Laura Secord", 62, "1994"),
        RetroClip("rH0Gx3OFFyk", "Heritage Minutes: Vimy Ridge", 63, "1993"),
        RetroClip("EE3ISzalVuo", "Heritage Minutes: Nitro", 61, "1991"),
        RetroClip("nfKr-D5VDBU", "Heritage Minutes: Jacques Cartier", 61, "1991"),
        RetroClip("UQyPXOHvwEc", "Heritage Minutes: Richard Pierpoint", 62, "Canada"),
        RetroClip("yr2UY4f75kk", "A Heritage Minute Salute to Canada", 240, "Canada"),
        RetroClip("a7OxiEu57EQ", "22 Minutes Parody: Heritage Minute - Basketball", 105, "90s"),
        RetroClip("Gp3FBQ1B23A", "22 Minutes Parody: Heritage Minute - Winnie", 73, "90s")
    )
    private val skinemaxClips = listOf(
        RetroClip("k4O2TqvwEGo", "MARCO MARCO Men's Underwear Runway Show", 1260, "Men"),
        RetroClip("5chPWD6D_d0", "AussieBum Men's Swimwear Miami Swim Week 4K", 960, "Men"),
        RetroClip("FOe2doM-rek", "AussieBum at Miami Swim Week Runway Show", 1020, "Men"),
        RetroClip("64YfiyV6g3Q", "Papi Swim Men's Swimwear Fashion Show Miami", 540, "Men"),
        RetroClip("SVEctzjpteA", "The Naked King: Dolce & Gabbana Men's Runway", 600, "Men"),
        RetroClip("ElvLJcGKnvU", "Versace Men: Shirtless Male Models Milan Fashion Week", 300, "Men"),
        RetroClip("MqNZdXqnZSE", "ES Collection Men's Swimwear Runway Show", 276, "Men"),
        RetroClip("FuWXkOCuFXU", "Capelle Miami Swim Week Men's Runway", 646, "Men"),
        RetroClip("VMBUTRr3B7I", "Ca Rio Ca Miami Swim Week Men's Runway 4K", 780, "Men"),
        RetroClip("LWRkllHUUVU", "Dolce & Gabbana Milan Menswear Runway", 600, "Men"),
        RetroClip("D5MnsiGM0Os", "Dolce & Gabbana Menswear Milan Fashion Week", 780, "Men"),
        RetroClip("E_IG2ubeTME", "Nautica Men's Black Sail Swimwear Runway", 780, "Men"),
        RetroClip("n7FDU3IVaG0", "Backlot: The Lair Season 1 (After Dark Behind the Scenes)", 1440, "Gay TV"),
        RetroClip("BDtmmYYYJFc", "Vampires: Brighter in Darkness (Full Gay Horror Movie)", 7620, "Gay Film")
    )
    private val gayNewsCultureClips = listOf(
        RetroClip("cv3G-FZmFTQ", "Queer News Tonight — Daily LGBTQ+ News Broadcast", 3540, "News"),
        RetroClip("63n7UUlaShA", "Queer News Tonight — Live LGBTQ+ News & Culture", 2340, "News"),
        RetroClip("DMs31495Cww", "Advocate Today — Queer Film & Culture Spotlight", 600, "News"),
        RetroClip("qFh3lkxjYwM", "Queerty Turns 20: Two Decades of LGBTQ+ News & Pop Culture", 300, "Culture"),
        RetroClip("3G1wZPeZZTQ", "Beyond Stonewall: Exploring LGBTQ+ History at the Smithsonian", 3060, "History"),
        RetroClip("w447WOQZNNQ", "The Queer Code: Secret Languages of LGBTQ+ Art", 600, "Culture"),
        RetroClip("yIVAaMoG8N8", "Matt Baume: The Gayest Week in TV History", 960, "TV"),
        RetroClip("KTieRMQ2_H0", "Matt Baume: Classic Queer Sitcom History", 960, "TV"),
        RetroClip("s8ZRPh6M07c", "The Gayby Guide — Series Premiere Full Episode", 720, "Gay TV"),
        RetroClip("vB8M7svrsP4", "OutTV: Translation Season 2 Full Episode", 1440, "Gay TV"),
        RetroClip("NVVXLs7BStI", "Pride March Live Celebration & Parade", 5880, "Pride"),
        RetroClip("qAS3x6ypgB4", "The Advocate Anniversary Gala Spotlight", 240, "Culture")
    )
    private val hotMenMuscleClips = listOf(
        RetroClip("0wGhJgjDAXU", "Olympia Men's Physique Official Finals Footage", 1467, "Physique"),
        RetroClip("_JNZ9IE-lHQ", "Mr. Olympia Classic Physique Finals Showcase", 2040, "Physique"),
        RetroClip("tA7jvvwEYK4", "IFBB Olympia Classic Physique Finals & Posing", 1380, "Physique"),
        RetroClip("ZZJQPwlNsws", "Australian Firefighters Calendar Behind the Scenes", 371, "Hunks"),
        RetroClip("bwmpnOoYhro", "Golden Era Classic Bodybuilding Training & Physique", 1020, "Retro"),
        RetroClip("9ZBnv6PC6U4", "Men's Olympic Diving — Top Shirtless Finals Moments", 720, "Sports"),
        RetroClip("-XUe_Oo-h1A", "Paris Men's Diving Best Moments", 600, "Sports"),
        RetroClip("BXWGryCzXu4", "Golden Era Bodybuilders at Muscle Beach", 540, "Retro"),
        RetroClip("ceK6dIEXLEE", "Classic Physique Posing Routine Showcase", 300, "Physique"),
        RetroClip("FQwrkrG0z2U", "Mr. Olympia Classic Physique Posing Tips & Flex", 300, "Physique")
    )
    private val dragCampBallroomClips = listOf(
        RetroClip("pgDzjCI6l1o", "Drag Queens of Comedy — RuPaul's Drag Race Compilation", 3120, "Drag"),
        RetroClip("yO5oYAWd9Yc", "The Drag Roast of Heklina (Full Comedy Show)", 4440, "Drag"),
        RetroClip("S0zwtHIFZjE", "Trixie & Katya UNHhhh Iconic Moments Compilation", 2580, "Camp"),
        RetroClip("Ck0Y6M2NDrE", "Trixie & Katya UNHhhh Best Moments", 1440, "Camp"),
        RetroClip("Kjgo9EJwP_8", "Vogue Fem Ballroom Battle at The Art Ball", 2460, "Ballroom"),
        RetroClip("KsU5Bo16xCg", "Classic Ballroom Vogue Battles", 240, "Ballroom"),
        RetroClip("BZX-sUGWt6o", "The Kids in the Hall: Buddy Cole Gay Bar Monologue", 300, "90s"),
        RetroClip("LqQCyAQBgXY", "The Kids in the Hall: Buddy Cole — I'm Canadian", 240, "90s"),
        RetroClip("EPL7cj0DTw8", "The Golden Girls: Coming Out & Pride Moments", 660, "Camp"),
        RetroClip("XoD_sysyXjM", "The Golden Girls: Classic Camp Moments", 540, "Camp")
    )
    private val hunksBoysSummerClips = listOf(
        RetroClip("vywcLBxt-Sk", "Geraldo: Chippendales 1988 Vintage TV Special", 960, "1988"),
        RetroClip("jX-sMf1pax4", "From the Archives: Chippendale Dancers 1988", 240, "1988"),
        RetroClip("ShuwcI3A21I", "40 Most Handsome Male Supermodels of the 80s & 90s", 960, "90s"),
        RetroClip("cgMx9sslfIw", "Steven Meisel: 1995 Calvin Klein Men's TV Commercials", 420, "1995"),
        RetroClip("4mcEWE4Vrj4", "Calvin Klein Men's Underwear Try-On Showcase", 300, "Men"),
        RetroClip("SfCZiUUaCrU", "Charlie by Matthew Zink Men's Swimwear Showcase", 586, "Men"),
        RetroClip("LjqprNPEXqI", "Daddyhunt: Gay Dating Serial (All Episodes)", 420, "Gay TV"),
        RetroClip("DkjA5gyP7Qs", "Brother Swap — Full LGBTQ+ Comedy Movie", 5220, "Gay Film"),
        RetroClip("vojEWV13BQc", "Flamingo Pride — Award-Winning Gay Animated Short", 360, "Pride"),
        RetroClip("_aYyaAXYdJY", "Summer Surf & Sun — Beach Hunks & Reggae", 5040, "Summer")
    )
    private val aiChannelClips = listOf(
        RetroClip("0buDSVtx1dA", "Neural Viz: Unanswered Oddities — The NFL", 270, "AI Comedy"),
        RetroClip("OZNN85TWzeo", "REVIVER — 15-Minute Cinematic AI Sci-Fi Film", 954, "AI Film"),
        RetroClip("quHPGH_0feQ", "It's The '90s! — AI Generated 90s Sitcom Pilot (S1E1)", 557, "AI Sitcom"),
        RetroClip("gnD2s5Yac9E", "Last Recall — Official 29-Min Wonder Studios AI Film", 1782, "AI Film"),
        RetroClip("g_W-Bbe8iCk", "Neural Viz: Unanswered Oddities — Episode 7: Exercise", 320, "AI Comedy"),
        RetroClip("481xXOl1_eQ", "MERCY — The AI That Runs the World (25-Min Sci-Fi Film)", 1521, "AI Film"),
        RetroClip("GVT3WUa-48Y", "Corridor: Anime Rock, Paper, Scissors (AI Animation)", 442, "AI Anime"),
        RetroClip("afiB15grQ7c", "Google Veo 3: We Let an AI Write Our Weird Local News", 241, "AI Comedy"),
        RetroClip("RjvldlyPhLg", "The Tower — 4K Cinematic AI Short Film", 656, "AI Film"),
        RetroClip("FppgZWsvxNg", "AI Created a 90s Sitcom and It's Completely Unhinged", 280, "AI Comedy"),
        RetroClip("QHXzwR-_WBw", "THE EXPLORER — Cinematic AI Sci-Fi Short Film", 341, "AI Film"),
        RetroClip("tWZOEFvczzA", "Corridor: Anime Rock, Paper, Scissors 2 (AI Animation)", 966, "AI Anime"),
        RetroClip("1yLAbK5F3E8", "Seedance 2.5 — Next-Gen Cinematic AI Short Film", 315, "AI Film"),
        RetroClip("V_gUtZeHAb0", "In 'twixt Vows — Dark Fantasy Mystery AI Film", 961, "AI Film"),
        RetroClip("wNKaYvhTauM", "Making a \$300M Sci-Fi Blockbuster in 7 Days With AI", 886, "AI Cinema"),
        RetroClip("M3B1PpZZz24", "1950s Super Panavision 70 — AI Retro Movie Trailers", 1171, "AI Retro")
    )
    private val ee69HotlinesClips = listOf(
        RetroClip("XWAsOMC8x5k", "Psychic Friends Network — 1995 Full Late-Night Infomercial", 1711, "1995"),
        RetroClip("41dZMPn6GxM", "Miss Cleo Mind & Spirit Psychic Commercials", 1614, "90s"),
        RetroClip("5dzuGYBgGkc", "1991 Late-Night 1-900 Hotline TV Commercials", 371, "1991"),
        RetroClip("9Jggsr2QVa0", "Dionne Warwick's Psychic Friends Network (1992 Infomercial)", 1693, "1992"),
        RetroClip("ndn3MR7CPXM", "1980s Video Dating VHS Profiles Montage", 264, "1980s"),
        RetroClip("gJIZzCkudM0", "Classic 1-900 Late-Night Retro Cable Ads", 499, "90s"),
        RetroClip("MWxSb1tjYP0", "Miss Cleo 'Call Me Now!' Infomercials Compilation", 211, "90s"),
        RetroClip("TG1CQF18uxE", "USA Network Late-Night Phone Line Commercials", 410, "90s"),
        RetroClip("xNs2soGXS54", "Psychic Friends Network 1992 Broadcast Special", 1732, "1992")
    )
    private val ee71AlienUfoClips = listOf(
        RetroClip("e22djJThptk", "Beyond Belief: Fact or Fiction w/ Jonathan Frakes — S03E02 (Full Episode)", 2734, "90s"),
        RetroClip("LWy-IoMSC-Q", "In Search Of... UFOs w/ Leonard Nimoy (1976 Full Episode)", 1366, "1976"),
        RetroClip("GjQuU7StBZU", "Sightings (1992) — S01E01 UFO Gulf Breeze Incident (Full Episode)", 2810, "1992"),
        RetroClip("BTKHt-8JBOs", "Beyond Belief: Fact or Fiction w/ Jonathan Frakes — S02E13 (Full Episode)", 2739, "90s"),
        RetroClip("0fJ_Tto16sQ", "In Search Of... UFO Cover-Ups w/ Leonard Nimoy (1980 Full Episode)", 1357, "1980"),
        RetroClip("IwOWq65KyiU", "Sightings (1992) — S01E02 The Entity Paranormal Investigation", 2775, "1992"),
        RetroClip("WLROgZ4Y0Js", "Beyond Belief: Fact or Fiction w/ Jonathan Frakes — S03E01 (Full Episode)", 2734, "90s"),
        RetroClip("vx8BQNT4Xyg", "In Search Of... UFO Captives w/ Leonard Nimoy", 1355, "1970s"),
        RetroClip("Gw1EINqqpDw", "Art Bell Coast to Coast AM — Area 51 Employee Live Call (1997)", 3979, "1997"),
        RetroClip("oU9idVU8wsA", "In Search Of... Bigfoot w/ Leonard Nimoy (1977 Full Episode)", 1354, "1977"),
        RetroClip("FtYzmci_tw8", "Ancient Mysteries: UFO First Encounters w/ Leonard Nimoy", 2680, "90s"),
        RetroClip("8YWuIKZCEnI", "Art Bell Open Lines (Aug 1997) — Area 51 Caller Broadcast", 608, "1997")
    )
    private val ee74CatTvClips = listOf(
        RetroClip("ntJGvQYAqdo", "Cat TV 4K — Live Birds & Squirrels Garden Feed", 7405, "Cat TV"),
        RetroClip("eHxbMa2RVTQ", "4K Coral Reef Tropical Aquarium — Real Reef Audio", 7200, "Aquarium"),
        RetroClip("IDi2m1Jgbtw", "Cat TV 60fps — Real Red Laser Pointer Chaser", 10800, "Cat TV"),
        RetroClip("rUajKCb967w", "Cat TV 4K 60fps — Ultimate Interactive Laser Game", 10800, "Cat TV")
    )
    private val ee77PublicAccessClips = listOf(
        RetroClip("eTDsJd1l7Aw", "SCTV — Half-Wits w/ John Candy, Martin Short & Eugene Levy", 476, "SCTV"),
        RetroClip("XlW3wvRaaaM", "The Kids in the Hall — Iconic Unusual Sketches Marathon", 7759, "90s"),
        RetroClip("x5jV9n6zM6I", "SCTV Official — Best of Eugene Levy Sketches", 3731, "SCTV"),
        RetroClip("nx3EzCi_dOc", "The Kids in the Hall — Girl Drink Drunk (Classic Sketch)", 399, "90s"),
        RetroClip("XKIFCEB8l8U", "SCTV Official — Best of Catherine O'Hara Season 1", 3702, "SCTV"),
        RetroClip("XJ5rJRJpgTw", "This Hour Has 22 Minutes — Season 1 Episode 1 (Classic CBC)", 1398, "1993"),
        RetroClip("7HnsXIMXBfw", "SCTV — Classic Fake Cable Sketches Vol. 1", 1341, "SCTV"),
        RetroClip("f6ddbP7nBMU", "The Kids in the Hall — Best of Gavin Supercut", 1719, "90s"),
        RetroClip("oYPq_275mWM", "SCTV — Classic Fake Cable Sketches Vol. 2", 770, "SCTV"),
        RetroClip("iszMFv3B1Jk", "The Kids in the Hall — Slipped My Mind", 282, "90s")
    )
    private val ee81BloopersClips = listOf(
        RetroClip("rKBjpwyTb9s", "TV's Bloopers & Practical Jokes — Dick Clark & Ed McMahon (1984 NBC)", 2863, "1984"),
        RetroClip("LpqCzUlaCxg", "Local News Anchors Losing It On Live TV Compilation", 253, "News Fails"),
        RetroClip("OMx0PMLtLwM", "Classic TV Bloopers & Practical Jokes Full Broadcast", 3796, "80s/90s"),
        RetroClip("2b5C6Xp3pwA", "The Carol Burnett Show — Best Cast Breaking Character Bloopers", 826, "Classic"),
        RetroClip("ECAk_T8fyK0", "Dick Clark's Classic TV Bloopers Special", 2626, "80s/90s"),
        RetroClip("3CVclve1rEw", "Funniest Classic TV Show Bloopers & Outtakes", 631, "Bloopers"),
        RetroClip("P_tKTCupZaA", "Dick Clark's All-New Bloopers Broadcast", 2625, "90s"),
        RetroClip("o_NitcHFAio", "1994 Super Bloopers & New Practical Jokes Marathon", 8668, "1994"),
        RetroClip("2uVbYUAxVU0", "Classic Hollywood & Television Outtakes Vault", 1066, "Classic"),
        RetroClip("fKi6eZNaQx8", "TV's Bloopers & Practical Jokes (March 1984 Broadcast)", 660, "1984")
    )
    private val ee85TrainingVhsClips = listOf(
        RetroClip("aObe-ng1DOg", "Wendy's Grill Skills (1989) — Legendary Rap Employee Training Tape", 928, "1989"),
        RetroClip("7HpCJov3Uj0", "Pizza Hut 1988 Employee Orientation Training VHS", 1006, "1988"),
        RetroClip("cQ4iAvnzaaw", "Blockbuster Video 1990 Store Training VHS Tape", 1921, "1990"),
        RetroClip("95qhRUZlOwg", "Vintage 80s & 90s Cheesy PSAs and Nonprofit TV Ads", 1205, "80s/90s"),
        RetroClip("l0NOhQj1m3s", "McDonald's 1972 Crew Training Film (Full Vintage Reel)", 838, "1972"),
        RetroClip("hqNOWk5TSeM", "Hilariously Weird Corporate Training Videos Showcase", 978, "VHS"),
        RetroClip("t7NdU6baKVc", "Wildly Unhinged 1980s & 1990s Canadian TV Commercials", 345, "80s/90s"),
        RetroClip("RGWqpPmAjGE", "Ident-a-Thon: Classic 80s & 90s VHS Distributor Logos", 3051, "80s/90s")
    )
    private val ee88RetroFutureClips = listOf(
        RetroClip("_wwcVY0ugw0", "Beyond 2000 (1992) — Full Vintage Tech & Future Episode", 3600, "1992"),
        RetroClip("rocT3byoPko", "Back to the Future (1985) — Vintage Behind-the-Scenes Special", 1217, "1985"),
        RetroClip("PKdZnWJbqbc", "1990s TV News Predicting Smartphones & The Future", 1405, "90s"),
        RetroClip("076ablMJA6o", "Beyond 2000 (1992) — Future Gadgets & Robotics Full Episode", 3671, "1992"),
        RetroClip("Fbc5b8FbPWI", "Back to the Future Part II (1989) — Vintage TV Special Presentation", 1630, "1989"),
        RetroClip("9YUT1yiUt-w", "1990s TV Explaining What The Internet Will Be", 575, "90s"),
        RetroClip("N596fCQRXDc", "Beyond 2000 (1991) — Classic Full Broadcast", 2531, "1991"),
        RetroClip("oidfqLQXzUk", "Beyond 2000 — The Future of Computers Special", 3512, "90s"),
        RetroClip("83R1-vpGiJk", "Back to the Future — Making The Trilogy Featurette", 930, "1985"),
        RetroClip("Hlux4Q2L0Bk", "Beyond 2000 (1991) — Sci-Fi Tech Forecast", 2697, "1991")
    )
    private val ee90BlockbusterClips = listOf(
        RetroClip("HFNfVDQdMxs", "Renting Movies Inside a Real Blockbuster Video Store (1993)", 384, "1993"),
        RetroClip("EmH3lHKBboo", "Official Blockbuster Video 1990s Commercials Compilation", 1208, "90s"),
        RetroClip("OBLby-KwVZU", "90s VHS Opening Trailers & Preview Reel Vol. 1", 847, "90s"),
        RetroClip("LzlWgyUFzEA", "The Ultimate Blockbuster Video 90s Ad Vault", 2251, "90s"),
        RetroClip("MnSRbispKSg", "1990s Disney VHS Opening Previews & Coming Soon Bumpers", 5887, "90s"),
        RetroClip("ke9lPfBdrsQ", "1999 VHS Tape Opening Trailers & Feature Previews", 677, "1999"),
        RetroClip("Pc_yHON1oiQ", "Blockbuster Video (1990) — Buster Sales Orientation Tape", 488, "1990"),
        RetroClip("qFxowsHZVSs", "Classic 1993–1995 Nickelodeon VHS Preview Trailers", 638, "90s"),
        RetroClip("XPBgLD-6V1Y", "Nostalgic 90s VHS Opening Previews Marathon", 8244, "90s")
    )

    // CH 09: DUCKT — DuckTales, Chip 'n Dale Rescue Rangers, Inspector Gadget & Darkwing Duck
    private val ducktChannelClips = listOf(
        RetroClip("wE0lz9vNdzQ", "DuckTales (1987) S01E01 — Don't Give Up The Ship", 1372, "1987"),
        RetroClip("Y5feVNIkX-I", "Chip 'n Dale: Rescue Rangers S01E01 — Under the Seas", 1361, "1989"),
        RetroClip("euWrpl2y3Mo", "Inspector Gadget S01E01 — Monster Lake", 1328, "1983"),
        RetroClip("Gpmxnp697IM", "Darkwing Duck — Malice's Restaurant", 1107, "1991"),
        RetroClip("z8aNaDqtgHA", "DuckTales S01E04 — Treasure of the Golden Suns: Cold Duck", 1371, "1987"),
        RetroClip("anbNuK_sGJI", "Chip 'n Dale: Rescue Rangers S03E04 — A Chorus Crime", 1368, "1990"),
        RetroClip("rJKht7IY-Xg", "Inspector Gadget — The Infiltration (Full Episode)", 1349, "1983"),
        RetroClip("NrkD7mv3-ds", "Darkwing Duck — Hot Spells", 1061, "1991"),
        RetroClip("5eGzk4LndKY", "DuckTales S01E02 — Wronguay in Ronguay", 1271, "1987"),
        RetroClip("UqTzJpTwFFc", "Inspector Gadget — Funny Money (Full Episode)", 1349, "1983"),
        RetroClip("8DaSeEWMJAY", "DuckTales — Sending in the Clones", 1373, "1987"),
        RetroClip("3Dw44RV4-tY", "DuckTales — Let's Get Dangerous! (Darkwing Crossover)", 2662, "90s"),
        RetroClip("0cdn1XI7TKA", "Chip 'n Dale: Rescue Rangers — Multi-Episode Marathon", 8939, "1989"),
        RetroClip("OWlZFXAvBEg", "Inspector Gadget — Season 1 (1983) Marathon", 29283, "1983")
    )

    // CH 17: DINOS — 24/7 Dinosaurs (1991–1994 Jim Henson / ABC Sitcom — Verified Playable)
    private val dinosaurs90sClips = listOf(
        RetroClip("4Q1qG-HadCY", "Dinosaurs (1991) — Season 1 Funniest Moments Marathon", 711, "1991"),
        RetroClip("-N2KZeIfS8g", "Dinosaurs — Baby Sinclair: Not the Mama! Best Bits", 604, "1991"),
        RetroClip("LzN6ls_pzvo", "Dinosaurs: The Sitcom Before Time (Full Retrospective)", 3893, "90s"),
        RetroClip("vmR8JAJGb6s", "Dinosaurs (1991) — Classic 90s ABC Sitcom Deep Dive", 709, "1991")
    )

    // CH 22: FAV90 — Saved by the Bell, Blossom, Boy Meets World, Breaker High & Ocean Girl
    private val favs90sClips = listOf(
        RetroClip("MJtPmeC1MfY", "Saved by the Bell — Classic Anniversary Episodes", 1642, "90s"),
        RetroClip("FzSQHy4qU5U", "Ocean Girl S01E01 — The Girl in the Sea", 1373, "1994"),
        RetroClip("DSX5kRKjOg4", "Blossom S01E01 — Pilot (Full Episode)", 1375, "1991"),
        RetroClip("iq5rJxoyH3g", "Boy Meets World S07E03 — Angela's Men", 1108, "1999"),
        RetroClip("QUPx-EqvAMY", "Breaker High S01E01 — Sun Ahso Rises", 1239, "1997"),
        RetroClip("MGa3gJog_rA", "Ocean Girl S01E02 — Set Adrift", 1443, "1994"),
        RetroClip("z-9AuSUVpAk", "Blossom S04E09 — 38 Special (Full Episode)", 2630, "1993"),
        RetroClip("2ZM150GPFuk", "Breaker High S01E17 — When In Rome", 1239, "1997"),
        RetroClip("-4ynqgPFirc", "Ocean Girl S01E03 — Wall of Death", 1372, "1994"),
        RetroClip("OpiCoAQmpCM", "Best of Boy Meets World — All Seasons Marathon", 8177, "90s"),
        RetroClip("7b4aDwSSvYI", "Breaker High S01E43 — Heartbreaker High", 1239, "1998"),
        RetroClip("xh_SXY_coYM", "Ocean Girl S01E06 — Property Developers", 1400, "1994"),
        RetroClip("WenRur5jJI8", "Saved by the Bell: The New Class Marathon", 16625, "90s"),
        RetroClip("AUx83oFWFp4", "Blossom — Classic Pilot Broadcast", 1617, "1991")
    )

    // CH 41: HEART — Mr. Dressup (primarily), Mister Rogers, Lamb Chop & Sharon, Lois & Bram
    private val heartChannelClips = listOf(
        RetroClip("TrVMHA-VWps", "Mr. Dressup — Mark the Repairman Goes On TV With Chester (Full Episode)", 1715, "CBC"),
        RetroClip("l7XgnFnxlBs", "Mr. Dressup — Full CBC Episode (1996)", 1756, "1996"),
        RetroClip("52nFMHtxhc8", "Mister Rogers' Neighborhood — Feeling Good About Who We Are", 1708, "PBS"),
        RetroClip("fnf5dWFjNHI", "Mr. Dressup — With Guest Alyson Court (1989)", 1713, "1989"),
        RetroClip("7aMRe88tL9o", "Lamb Chop's Play-Along S01E05 — Help! I've Got Hiccups!", 1760, "1992"),
        RetroClip("Ce2KvQh59dc", "Mr. Dressup — S17E10 (1983 Full Episode)", 1759, "1983"),
        RetroClip("_uFAuC840vg", "Sharon, Lois & Bram: The Elephant Show — Overnight", 1709, "CBC"),
        RetroClip("5MqTmtT9muo", "Mr. Dressup — Full CBC Episode (1995)", 1689, "1995"),
        RetroClip("Rxx1zlYUTZc", "Mister Rogers' Neighborhood — Then and Now (Full Episode)", 1699, "PBS"),
        RetroClip("MIwxnWGacD4", "Lamb Chop's Play-Along S01E03 — Too Sick to Go to the Circus", 1706, "1992"),
        RetroClip("ZVU6M0JwlxQ", "Mr. Dressup — Tickle Trunk Treasures (Full Special)", 4230, "CBC"),
        RetroClip("QrPErqSxFzo", "Sharon, Lois & Bram: The Elephant Show — Topsy Turvy", 1709, "CBC"),
        RetroClip("PcoAZGb4h5g", "Mister Rogers' Neighborhood — How People Make Crayons", 1703, "PBS"),
        RetroClip("6lcJz2ysBmE", "Sharon, Lois & Bram: The Elephant Show — 50 Minute Song Marathon", 3123, "CBC")
    )

    // CH 44: GAMES — 24/7 80s/90s Game Shows (Pluto TV Canada Live Rotating Streams)
    private val gameShowsPlutoClips = listOf(
        RetroClip("pluto_tpir_barker", "The Price Is Right: The Barker Era (24/7 Pluto Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-64c220e15dc1660008a79c96.m3u8"),
        RetroClip("pluto_feud_classic", "Family Feud Classic (24/7 Pluto Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-64c2222fb0cf5c0008288c4f.m3u8"),
        RetroClip("pluto_gsc", "Game Show Central (24/7 Pluto Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-62e90e8cb05d2b0007f10a61.m3u8"),
        RetroClip("pluto_lmad", "Let's Make a Deal (24/7 Pluto Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-64c2201a2a7f2200089a0af2.m3u8")
    )

    // CH 49: OPRAH — 90s The Oprah Winfrey Show (Full Episodes)
    private val oprah90sClips = listOf(
        RetroClip("xm6kyUKQoRQ", "The Oprah Winfrey Show — The Cast of F.R.I.E.N.D.S (Full Episode)", 2469, "90s"),
        RetroClip("u1_3Zt0Ij6Q", "The Oprah Winfrey Show — 1991 Chicago Bulls & Michael Jordan (06-17-1991)", 2572, "1991"),
        RetroClip("EyY-dczHq1w", "The Oprah Winfrey Show — Oprah Takes Chicago Audience to Philadelphia (1994)", 1813, "1994"),
        RetroClip("fzkJn10pRoA", "The Oprah Winfrey Show — Classic 1995 Full Broadcast (10-13-1995)", 3559, "1995"),
        RetroClip("83vAXMgcgYY", "The Oprah Winfrey Show — New Kids on the Block Special (Full Episode)", 2400, "90s"),
        RetroClip("1ObDKKW-sn8", "Oprah Winfrey — Life & Career Prime-Time Special (1991)", 3853, "1991"),
        RetroClip("ZBQLqkDNQ9Y", "Oprah Winfrey — Classic 1999 Television Special (March 1999)", 2582, "1999"),
        RetroClip("HqNmfyuKa68", "The Oprah Winfrey Show — The Brown Family (Full Episode)", 2535, "90s"),
        RetroClip("MXgl_MHg8hA", "The Oprah Winfrey Show — Diane Downs & Ann Rule (Full Episode)", 2490, "1988"),
        RetroClip("F4HpJ4GtQz8", "The Oprah Winfrey Show — Classic Interview Retrospective", 2573, "90s")
    )

    // CH 69: JUDGE — 24/7 90s TV Judges (Pluto TV Live)
    private val judgePlutoClips = listOf(
        RetroClip("pluto_judge_judy", "The Judge Judy Channel (24/7 Pluto Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-62e92e536f28870007fa9b3a.m3u8"),
        RetroClip("pluto_nosey_court", "Nosey Courtroom & 90s Talk/Judges (24/7 Pluto Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-62e93d0a80d8d10008a0181e.m3u8")
    )

    // CH 81: FRESH — The Fresh Prince of Bel-Air
    private val freshPrinceClips = listOf(
        RetroClip("ZMO16A7M0Lg", "The Fresh Prince of Bel-Air S06E09 — There's the Rub, Part 1 (Full Episode)", 1246, "1995"),
        RetroClip("YZNJn-JBhpU", "The Fresh Prince of Bel-Air — 90-Minute Classic Marathon", 5329, "90s"),
        RetroClip("HU0pUEZ3V1I", "The Fresh Prince of Bel-Air — Season 1 Classic Marathon", 2473, "1990"),
        RetroClip("d736OnjbD-c", "The Fresh Prince of Bel-Air — Bel-Air Comedy Hour", 1921, "90s"),
        RetroClip("7r8epLYUoVk", "The Fresh Prince of Bel-Air — Best of Will & Carlton", 1501, "90s"),
        RetroClip("nr1Iatv5pXo", "The Fresh Prince of Bel-Air — Classic Moments Part 2", 1294, "90s")
    )

    // CH 88: BUFFY — Buffy the Vampire Slayer
    private val buffyChannelClips = listOf(
        RetroClip("WR3J-v7QXXw", "Buffy the Vampire Slayer — Unaired Pilot (1996 Full Episode)", 1529, "1996"),
        RetroClip("PIlI17AL1L0", "Buffy the Vampire Slayer S01E01 — Welcome to the Hellmouth", 3307, "1997"),
        RetroClip("XJkjnG_jJzg", "Buffy & Angel — The Complete Sunnydale Story (Part 1)", 4545, "90s"),
        RetroClip("ndiEpZudS38", "Buffy the Vampire Slayer — Season 2 Sunnydale Marathon", 2544, "1998"),
        RetroClip("FPtGsX9M8wU", "Buffy the Vampire Slayer — Complete 7-Season Marathon (3.5 Hours)", 13149, "90s"),
        RetroClip("UBE8w337YrM", "Buffy the Vampire Slayer — Season 1 Deep Dive & Episodes", 2840, "1997")
    )

    // CH 73: TNG — Dedicated 24/7 Star Trek: The Next Generation (Pluto TV Live)
    private val starTrekTngDedicatedPlutoClips = listOf(
        RetroClip("pluto_st_tng_247", "Star Trek: The Next Generation (24/7 Pluto Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-695c32e61ca20bb8ca802eb9.m3u8")
    )

    // CH 75: FRNDS — Friends 24/7 (Classic 90s Power Hours & Season Marathons)
    private val friends247Clips = listOf(
        RetroClip("QdQ58BbGRsA", "Friends — The Ones with the Whole Gang (Season 1 Marathon)", 2687, "1994"),
        RetroClip("6nVAQaiLNkY", "Friends — The Ones with the Whole Gang (Season 3 Marathon)", 2217, "1996"),
        RetroClip("Z7UBB41rF_o", "Friends — 90s Power Hour Marathon", 3620, "90s"),
        RetroClip("Wj3ZcW-5JXc", "Friends — The Ones That Make You Laugh (Part 3)", 3603, "90s"),
        RetroClip("a8mgLuqUae4", "Friends — Central Perk Power Hour", 3784, "90s"),
        RetroClip("Lhpu3GdlV3w", "Friends — Classic Comedy Hour", 3020, "90s"),
        RetroClip("UMLUdgJuu60", "Friends — The Ones to Cheer You Up", 3251, "90s"),
        RetroClip("FTtTcxJUS0E", "Friends — The Ones with Joey vs. Everyone Else", 3609, "90s"),
        RetroClip("gcsaDzHAkWk", "Friends — Best Funniest Moments All Seasons (2 Hours)", 6795, "90s")
    )

    // CH 76: WHOSE — 24/7 90s Whose Line Is It Anyway? (Pluto TV Live)
    private val whoseLinePlutoClips = listOf(
        RetroClip("pluto_whose_line_247", "Whose Line Is It Anyway? (24/7 Pluto Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-6ad7a97aa9b3de1ec8f609ad.m3u8")
    )

    // CH 78: CHARM — Original 90s Charmed 24/7 (Pluto TV Live)
    private val charmedPlutoClips = listOf(
        RetroClip("pluto_charmed_247", "Charmed — Original 90s Series (24/7 Pluto Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-6a2b0d669465b98649cd0ba1.m3u8")
    )

    // Sailor Moon (Original 90s DiC/Pioneer English Dub) for Cartoon & Anime rotations
    private val sailorMoonBonusClips = listOf(
        RetroClip("YEdi9GcIW3s", "Sailor Moon (1995 DiC English Dub) — Episode 8 (Full Episode)", 1303, "1995"),
        RetroClip("G_KSUl7eRos", "Sailor Moon S — Classic 90s Pioneer VHS Broadcast", 3606, "90s"),
        RetroClip("V0tN9nNbNPs", "Sailor Moon — Ami's First Love (English Dub)", 952, "1995"),
        RetroClip("Wr4RX3FwRkY", "Sailor Moon SuperS (1995) — Episode 18 (Full Episode)", 1097, "1995"),
        RetroClip("EHBc4mEgQZg", "Sailor Moon SuperS The Movie — Retro 90s Pioneer Release", 3536, "90s")
    )

    // Scare Tactics (Classic Hidden-Camera Horror Pranks) for 90s Horror & Nostalgia rotations
    private val scareTacticsBonusClips = listOf(
        RetroClip("mSzusbEcesw", "Scare Tactics — Classic Scareathon Vol. 1", 5238, "90s/00s"),
        RetroClip("xiPaRvCbRHg", "Best of Scare Tactics — Uncensored Marathon (2 Hours)", 8076, "90s/00s"),
        RetroClip("E8OlYJ6xsCQ", "Best of Scare Tactics — Classic Pranks Hour", 3466, "90s/00s"),
        RetroClip("g5OwtEWaSk4", "Scare Tactics — Classic Scareathon Vol. 8", 5180, "90s/00s"),
        RetroClip("bdbUlPwteGI", "Scare Tactics — Classic Scareathon Vol. 3", 5240, "90s/00s")
    )

    // CH 37: MEN24 — 24/7 Sexy Men (Young Handsome Underwear/Swimwear Runways, Backstage & Teaser Shoots)
    private val men24ChannelClips = listOf(
        RetroClip("IoaSw1_-WFk", "Hunk Menswear — Miami Swim Week 2024 Runway (4K)", 780, "Swim 4K"),
        RetroClip("1UeUJTNUoKM", "Hunk Menswear — Spring/Summer 2025 Miami Swim Week", 740, "Swim 4K"),
        RetroClip("5chPWD6D_d0", "AussieBum Spring/Summer 2025 — Miami Swim Week (4K)", 820, "Swim 4K"),
        RetroClip("VMBUTRr3B7I", "Ca Rio Ca — Miami Swim Week Men's Runway (4K)", 831, "Swim 4K"),
        RetroClip("xbYt0q56mTQ", "Marco Marco Collection 2 — Full Underwear Runway HD", 860, "NYFW"),
        RetroClip("-_xo_aUffTs", "Marco Marco Show — NY Style Fashion Week Underwear", 790, "NYFW"),
        RetroClip("Yb6pdueA_pM", "Marco Marco Spring/Summer — NYFW Underwear Runway", 720, "NYFW"),
        RetroClip("AQJcCgjY04A", "Marco Marco NYFW Runway Showcase", 690, "NYFW"),
        RetroClip("cCHM0j7NXYU", "Marco Marco — Men's Underwear & Swimwear Runway (NYFW)", 888, "NYFW"),
        RetroClip("vRKeJr-GIrs", "Andrew Christian — Underwear Fashion Show", 640, "Teaser"),
        RetroClip("-V64H0q8nns", "Andrew Christian Trophy Boy — Backstage Feature", 420, "Teaser"),
        RetroClip("e9ku2rGD5QY", "Andrew Christian — Radiant Gold Underwear Campaign", 360, "Teaser"),
        RetroClip("d_SRBBdalIg", "Andrew Christian — FlashLift Pro Rouge Campaign", 340, "Teaser"),
        RetroClip("dQQbdqmXGwo", "AussieBum 'Wrestle Me' Swimwear Photoshoot — FashionTV", 480, "Teaser"),
        RetroClip("3qxCoBMNmy8", "AussieBum Retro Swimwear Shoot — Behind The Scenes", 460, "BTS"),
        RetroClip("qJvvS67cgno", "AussieBum Swimwear — World Series Campaign", 410, "Swim"),
        RetroClip("WAMZDgr_4oY", "AussieBum — Retro 70s Men's Swimwear Showcase", 390, "Swim"),
        RetroClip("MqNZdXqnZSE", "ES Collection — Men's Swimwear & Underwear Runway", 760, "Runway"),
        RetroClip("a8wGyYjvh8s", "ES Collection SS19 — Full Men's Swimwear Show", 840, "Runway"),
        RetroClip("yj0-MX1eOio", "RUFSKIN Swimwear Campaign by Rick Day", 450, "Teaser"),
        RetroClip("DqIJ_FBhI7s", "RUFSKIN — South Africa Swimwear Photoshoot", 430, "Teaser"),
        RetroClip("2mY0X2VwUKA", "Argyle Grant — Men's Swimwear Runway", 540, "Swim"),
        RetroClip("CS82htVT5v0", "Rancho Riviera Swim 2025 — Men's Campaign", 490, "Swim"),
        RetroClip("3cFOl_AdLTg", "Mister Global 2026 — Top 20 Swimwear Final", 960, "Swim"),
        RetroClip("yQKdkLK3T8c", "Mister Global 2026 — Swimwear Competition Highlights", 780, "Swim"),
        RetroClip("XwuljxJOWnc", "Mister Global 2026 — Swimsuit Round Showcase", 840, "Swim"),
        RetroClip("64YfiyV6g3Q", "Papi Swim — Men's Swimwear & Resortwear Runway", 584, "Swim"),
        RetroClip("FuWXkOCuFXU", "Capelle Miami — Men's Summer Swimwear Showcase", 646, "Swim"),
        RetroClip("RAHh-VmbvAo", "Ca Rio Ca — Miami Beach Men's Swimwear Show", 1057, "Swim"),
        RetroClip("Ug4r1RFHFr0", "CA-Rio-CA — Men's Beachwear & Poolside Runway", 826, "Swim"),
        RetroClip("iY8f8-PQ4Ck", "Maris Equi — Men's Swimwear Runway (NYFW)", 347, "NYFW"),
        RetroClip("L0MRTwrVwFc", "G SAINTS — Miami Men's Swim Showcase (4K)", 329, "Swim"),
        RetroClip("SVEctzjpteA", "Men's Summer Resort & Underwear Fashion Show", 622, "Runway"),
        RetroClip("zeMxlpIut0o", "Mister Supranational — Men's Underwear Runway", 354, "Runway")
    )

    // CH 44: CAN90 — The CANADA Channel (80s/90s Canadian Commercials, House Hippo, Red Green & More)
    private val canada90sChannelClips = listOf(
        RetroClip("zAlw0CKjA84", "DON'T PUT IT IN YOUR MOUTH & House Hippo — Classic Canadian PSAs", 845, "90s CA"),
        RetroClip("YdVXPzBBDWk", "Canadian 90s Commercial Nostalgia — CTV (Nov 22, 1995)", 953, "1995"),
        RetroClip("hnhyrxJVRqA", "1 Hour of Classic Canadian Commercials — CBC (March 13, 1999)", 3750, "1999"),
        RetroClip("qrsNr0MP0lI", "1999 CBC Canada Commercials Vault — Retro 90s Broadcast", 1027, "1999"),
        RetroClip("J0bBy_wpHVY", "1993 CKCO CTV Canada Commercials — 90s Retro Broadcast", 1019, "1993"),
        RetroClip("wE6qdypK1a4", "The Red Green Show — Snowed In (Full Episode)", 1341, "CBC"),
        RetroClip("rNqsEj4c4RI", "September 1992 CBC Canada Commercials", 1215, "1992"),
        RetroClip("0BMq-ryM5Pk", "The Red Green Show — There's No Place Like the Home", 1340, "CBC"),
        RetroClip("lhCCkbUAW2M", "Classic Canadian 90s Commercials & House Hippo Vault", 720, "90s CA")
    )

    // CH 51: FRASR — Frasier 24/7 (Pluto TV Canada Live HLS)
    private val frasierPlutoClips = listOf(
        RetroClip("pluto_frasier_247", "Frasier (24/7 Pluto TV Live)", 86400, "LIVE", streamUrl = "https://jmp2.uk/plu-62f4f90e39183b000769f12b.m3u8")
    )

    // CH 52: SKIN — SKIN After Dark (Gay Men's Cinema & After-Dark Romantic Films)
    private val skinGayCinemaClips = listOf(
        RetroClip("ZdD96BChoFE", "1:54 — Canadian Gay Drama (Full Feature Film)", 6134, "After Dark"),
        RetroClip("ttycXWUad6s", "Opposites Attract — Gay Romantic Drama (Full Movie)", 5487, "After Dark"),
        RetroClip("NmuQEI_xsQ4", "Crush It — Gay Indie Feature Film", 5730, "After Dark"),
        RetroClip("IhfOq3AZp3Q", "A Stormy Night — Gay Romantic Dramedy (Full Movie)", 4609, "After Dark"),
        RetroClip("BQSvB3VOT7U", "Elliot Loves — Gay Romantic Feature (Full Movie)", 5531, "After Dark"),
        RetroClip("uLt2qwDlVbQ", "One Roster Spot — Gay Sports Romance (Full Film)", 3009, "After Dark"),
        RetroClip("OIYusuvXR0k", "Something About Alex — Gay Coming-of-Age Film", 1112, "After Dark"),
        RetroClip("5tuF7bNrsL4", "Close the Door — Gay Romantic Short Film", 1652, "After Dark"),
        RetroClip("MGLd3KZJ_iI", "This Is Awkward — Gay Romantic Comedy Short", 1002, "After Dark"),
        RetroClip("V6PjF6OE4e4", "Scraps — Gay Drama Short Film", 1646, "After Dark")
    )

    // CH 53: ODDSP — Oddball Sports (Sports for Non-Sports People)
    private val oddballSportsClips = listOf(
        RetroClip("B42VCeZ9puw", "Jelle's Marble Runs — Winter Marble League All Events", 13838, "Marble"),
        RetroClip("-6hiCbK2T-8", "Cooper's Hill Cheese Rolling — 10 Minutes of Pure Mayhem", 711, "Cheese"),
        RetroClip("TKrwnoa-hMI", "Crufts Dog Agility — Championship Final", 2792, "Crufts"),
        RetroClip("Xg_E9BYbC9Y", "World Chase Tag — Championship Finals", 10791, "Tag"),
        RetroClip("KcygF0N504E", "Jelle's Marble League — Full Tournament Broadcast", 10018, "Marble"),
        RetroClip("iRKuT2fBnzg", "Cheese Rolling UK — Thrills, Spills & Flying Wheels", 540, "Cheese"),
        RetroClip("r1aFgPrqHmQ", "Crufts Agility Championship — Small/Medium Final", 1329, "Crufts"),
        RetroClip("eQ19owpPqeo", "Marbula One Grand Prix — Full Race", 740, "Marble"),
        RetroClip("1CzW2tcy6Ss", "Crufts Agility Championship — Intermediate/Large Final", 1720, "Crufts"),
        RetroClip("AQX6UCIessA", "Marble League Classic — All Events Marathon", 11281, "Marble")
    )

    // CH 58: GLDEN — The Golden Girls (Full Episode Marathons)
    private val goldenGirlsFullClips = listOf(
        RetroClip("d6PdKxwY_RE", "The Golden Girls — Season 1 Episodes 1–6 (Full Episodes)", 4669, "1985"),
        RetroClip("zpnWCKLA4_U", "The Golden Girls — That Was No Lady (HD Full Episode)", 1479, "80s"),
        RetroClip("95hDv8e4eFA", "The Golden Girls — Season 2 Episodes 1–6 (Full Episodes)", 4894, "1986"),
        RetroClip("_2f2wt4fyKI", "The Golden Girls — Season 2 Episodes 7–12 (Full Episodes)", 4088, "1986"),
        RetroClip("eHZPsuBwVMo", "The Golden Girls — Season 3 Episodes 1–6 (Full Episodes)", 5333, "1987"),
        RetroClip("mbZNeqs4rmI", "The Golden Girls — Season 5 Episodes 1–6 (Full Episodes)", 5699, "1989"),
        RetroClip("jk8MqKh0a3E", "The Golden Palace — All 24 Full Episodes Marathon", 31219, "1992")
    )

    // CH 67: ER-TV — ER 24/7 (Classic 90s Medical Drama)
    private val erTvClips = listOf(
        RetroClip("jlsYZaw0KR8", "ER — Long, Strange Trip (Full Episode)", 2574, "ER"),
        RetroClip("utZcwxFn5ho", "ER — Heal Thyself (Full Episode)", 2659, "ER"),
        RetroClip("1Dk8EW8EacE", "ER (1994) — Season 1 Classic Opening Marathon", 3221, "1994"),
        RetroClip("LbevxO0owQ8", "ER — Seasons 1–6 Complete Storyline Marathon", 3331, "90s"),
        RetroClip("jeJbok5yNO4", "ER — County General Classic Moments", 2112, "90s"),
        RetroClip("ZSHAHnken9o", "ER — Hell and High Water (George Clooney Classic)", 1328, "1995")
    )

    // CH 79: PARDY — 80s & 90s Parody Channel (Weird Al, In Living Color, MADtv)
    private val parodyChannelClips = listOf(
        RetroClip("FCaQsK_BrcU", "Weird Al Yankovic — Ultimate Parody Music Video Collection", 5138, "80s/90s"),
        RetroClip("pGt87ffkTEU", "In Living Color — Best 90s Parodies (Jim Carrey, Jamie Foxx, Wanda)", 8417, "90s"),
        RetroClip("305aBTkj1eY", "MADtv — Best of 90s TV & Movie Parodies", 4322, "90s"),
        RetroClip("ixEpovJAF5s", "In Living Color — 1992 Music Video Parodies Special", 1115, "1992"),
        RetroClip("cdF1CCgJnYU", "MADtv — Classic 90s Parody Sketches Vol. 1", 4195, "90s"),
        RetroClip("j9L0BYSJ6BA", "In Living Color — Best of Tommy Davidson Parodies", 3083, "90s"),
        RetroClip("MC8wxf47zbo", "MADtv — Classic Parody & Dark Humor Marathon", 3085, "90s"),
        RetroClip("SNT-zOEsfv4", "In Living Color — Top 20 Funniest Parody Sketches", 1503, "90s"),
        RetroClip("Q4_mGEpA8c4", "MADtv — Top Classic Parody Clips", 1561, "90s"),
        RetroClip("SHnTocdD7sk", "Weird Al Yankovic — Trapped in the Drive-Thru", 657, "Parody")
    )

    // CH 82: CHILL — 24/7 Chill Background Music (Lofi, Ambient Lounge & 90s Smooth Jazz)
    private val chillMusicClips = listOf(
        RetroClip("W6ZxmajIt8M", "Cozy Midnight Lofi — 2 Hours Chill Background Beats", 7200, "Chill"),
        RetroClip("VP9r2pW-mdo", "Ambient Chillout Lounge — 3 Hours Relaxing Background Music", 11405, "Lounge"),
        RetroClip("6Z62BboI-MY", "90s Smooth Jazz — Relaxing Grooves & Chill", 4245, "90s Jazz"),
        RetroClip("pm3mXl4Duj0", "Lo-fi Deep Focus — 2 Hours Chill Instrumental Beats", 7777, "Chill"),
        RetroClip("_9e_-nkGAHc", "Balearic Sunset Ambient Chillout — 3 Hours", 12161, "Ambient"),
        RetroClip("16TTpQVhmPE", "90s Smooth Jazz — Timeless Chill Grooves", 5815, "90s Jazz"),
        RetroClip("gwDoRPcPxtc", "Chill Study Beats — Instrumental & Jazz Hip-Hop", 7249, "Chill"),
        RetroClip("Nk7cfDoTELs", "Chillout Lounge — 3 Hours Background Music", 12375, "Lounge")
    )

    /**
     * Archived Christmas clip pools exposed read-only for verification & seasonal audits.
     */
    fun archivedChristmasClipIds(): Set<String> = buildSet {
        listOf(
            xmasSpecialsClips, xmasCommercialsClips, xmasCartoonsClips, xmasMusicClips,
            xmasYuleLogClips, xmasMoviesClips, xmasSitcomsClips, xmasStopMotionClips,
            xmasToysClips, xmasNickDisneyClips, xmasMtvPopClips, xmasJazzLoungeClips,
            xmasGameShowsClips, xmasGoldenAgeClips, xmasWinterVillageClips, xmasClassicTvClips,
            santaNorthPoleClips, xmasMuppetsClips, xmasJflGagsClips, xmasSaturdayCartoonsClips,
            xmasRelocatedArchiveClips
        ).forEach { pool -> pool.forEach { add(it.youtubeId) } }
    }

    /**
     * Non-overlapping curated archive clips for experimental CH 93 CHANNEL ZERO and
     * CH 94 THE OTHER CHANNEL, drawn from verified existing archive pools (distinct per channel).
     */
    private fun buildChannelZeroClips(): List<RetroClip> =
        (ee77PublicAccessClips + ee85TrainingVhsClips + comedyStandupClips.take(4) + news90sClips.filter { it.youtubeId != "I2htks2D0aI" }.take(4))
            .distinctBy { it.youtubeId }

    private fun buildOtherChannelClips(): List<RetroClip> =
        (ee88RetroFutureClips + news90sClips.filter { it.youtubeId != "I2htks2D0aI" }.drop(4) + discoverySpaceClips.take(5) + sitcomsPrimetimeClips.take(5))
            .distinctBy { it.youtubeId }

    fun buildDial(
        seasonMode: RetroSeasonMode = RetroSeasonMode.CLASSIC,
        nowMs: Long = System.currentTimeMillis()
    ): List<RetroChannel> {
        val holidayActive = BroadcastClockEngine.isHolidayActive(seasonMode, nowMs)
        return if (holidayActive) buildHolidayDial() else buildClassicDial()
    }

    private fun fakeUtilityChannelsTop(): List<RetroChannel> = listOf(
        RetroChannel("retro_ch_01_prevue", 1, "GUIDE", "Kingsclear TV Guide", "1995 Kingsclear TV Program Guide & Cable Ads", "Guide", 0xFFFFD54F, RetroChannelKind.PREVUE_GUIDE),
        RetroChannel("retro_ch_02_weather", 2, "TWN94", "The Weather Network • Stormy", "Live Animated Scottish Weather Presenter, Doppler Radar & Alerts", "Utility", 0xFF2196F3, RetroChannelKind.WEATHER_SCAN),
        RetroChannel("retro_ch_03_knn", 3, "KNN", "Kingsclear News Network", "Hourly CBC Maritimes, World, Tech & Economy Desk w/ Graham & Nadine", "News", 0xFFD50000, RetroChannelKind.KNN_NEWS),
        RetroChannel("retro_ch_04_marquee", 4, "WATCH", "The Marquee w/ Mazel Movieton", "Daily What To Watch • Upcoming Episodes, New Movies, Ratings & Schedule", "Entertainment", 0xFFFFD54F, RetroChannelKind.MARQUEE_TV),
        RetroChannel("retro_ch_05_eclipse_top10", 5, "HITS5", "Eclipse Top 10 w/ Jax & Zara", "Weekly MTV-Style Countdown • Hindsight's Hit List | 10 for Mike", "Music TV", 0xFFEC4899, RetroChannelKind.ECLIPSE_TOP10),
        RetroChannel("retro_ch_06_departure_lounge", 6, "ELLA6", "Departure Lounge w/ Ella Geeb-Tee", "24/7 Rome & Celebrity Ascent Travel TV • Going Places, Fabulously 🌈", "Travel", 0xFF10B981, RetroChannelKind.DEPARTURE_LOUNGE),
        RetroChannel("retro_ch_07_reelz", 7, "4REEL", "4ReelZ • Viral Shorts 24/7", "Non-Stop Handsome Men, Hilarious Comedy & Current Viral Reels", "Viral TV", 0xFF38BDF8, RetroChannelKind.REELZ_TV)
    )

    private fun fakeChannelsBottom(): List<RetroChannel> = listOf(
        RetroChannel("retro_ch_68_afv", 68, "AFV90", "America's Funniest Home Videos", "24/7 Classic 90s Home Videos & Fails (Pluto TV Live)", "Comedy", 0xFFFFD54F, RetroChannelKind.HLS_LIVE, clips = afvPlutoClips),
        RetroChannel("retro_ch_69_judge", 69, "JUDGE", "The JUDGE Channel", "24/7 90s TV Judges • Judge Judy & Courtroom TV (Pluto TV Live)", "Court TV", 0xFFFFB300, RetroChannelKind.HLS_LIVE, clips = judgePlutoClips),
        RetroChannel("retro_ch_71_alien", 71, "ALIEN", "Area 51 & 90s UFO TV", "Beyond Belief w/ Jonathan Frakes, Leonard Nimoy, Sightings & Art Bell", "Easter Egg", 0xFF39FF14, RetroChannelKind.YOUTUBE, clips = ee71AlienUfoClips),
        RetroChannel("retro_ch_73_tng", 73, "TNG", "Star Trek: TNG 24/7", "24/7 Full Episodes • Pluto TV The Next Generation Live", "Sci-Fi", 0xFF1E88E5, RetroChannelKind.HLS_LIVE, clips = starTrekTngDedicatedPlutoClips),
        RetroChannel("retro_ch_74_hist", 74, "HIST", "The History Channel '90s", "1996 History Channel Broadcasts, Modern Marvels & Ancient Mysteries", "Docs", 0xFFFFB300, RetroChannelKind.YOUTUBE, clips = history90sClips),
        RetroChannel("retro_ch_75_frnds", 75, "FRNDS", "Friends 24/7", "Central Perk 90s Power Hours & Classic Season Marathons", "Sitcoms", 0xFFFFD54F, RetroChannelKind.YOUTUBE, clips = friends247Clips),
        RetroChannel("retro_ch_76_whose", 76, "WHOSE", "90s Whose Line Is It Anyway?", "24/7 Improv Comedy • Ryan, Colin, Wayne & Drew (Pluto TV Live)", "Comedy", 0xFF00E5FF, RetroChannelKind.HLS_LIVE, clips = whoseLinePlutoClips),
        RetroChannel("retro_ch_77_nbtv", 77, "NB-TV", "The New Brunswick Channel", "Fredericton 90s Flashbacks, Bay of Fundy, 22 Minutes Satire & NB History", "Canada 90s", 0xFFD50000, RetroChannelKind.YOUTUBE, clips = newBrunswickClips),
        RetroChannel("retro_ch_78_charm", 78, "CHARM", "Charmed (Original 90s) 24/7", "The Power of Three • Original 1998 Halliwell Sisters (Pluto TV Live)", "Sci-Fi", 0xFFAB47BC, RetroChannelKind.HLS_LIVE, clips = charmedPlutoClips),
        RetroChannel("retro_ch_79_pardy", 79, "PARDY", "80s & 90s Parody Channel", "Weird Al, In Living Color & MADtv 80s/90s Parodies 24/7", "Comedy", 0xFFFF4081, RetroChannelKind.YOUTUBE, clips = parodyChannelClips),
        RetroChannel("retro_ch_80_games", 80, "GAMES", "24/7 80s–90s Game Shows", "The Price Is Right (Barker Era), Family Feud Classic, Game Show Central & Let's Make a Deal", "Game Shows", 0xFFFFC107, RetroChannelKind.HLS_LIVE, clips = gameShowsPlutoClips),
        RetroChannel("retro_ch_81_fresh", 81, "FRESH", "The Fresh Prince Channel", "24/7 The Fresh Prince of Bel-Air • Full Episodes & Marathons", "Sitcoms", 0xFFFFEA00, RetroChannelKind.YOUTUBE, clips = freshPrinceClips),
        RetroChannel("retro_ch_82_chill", 82, "CHILL", "The Chill Channel", "24/7 Chill Background Music • Lofi, Ambient Lounge & 90s Smooth Jazz", "Music", 0xFF26C6DA, RetroChannelKind.YOUTUBE, clips = chillMusicClips),
        RetroChannel("retro_ch_83_adsb", 83, "RADAR", "CYFC Live ADS-B Radar", "Live Fredericton Air Traffic Control Radar Scope • Click Aircraft for Photos & Routes", "Utility", 0xFF39FF14, RetroChannelKind.ADSB_RADAR),
        RetroChannel("retro_ch_84_peggy", 84, "PEGGY", "Kingsclear Cable Help (PEGGY)", "P.E.G.G.Y. v1.95 • Interactive 1995 Voice Assistant (Click Red Dot)", "Interactive", 0xFFFF1744, RetroChannelKind.PEGGY_AI),
        RetroChannel("retro_ch_85_vhs85", 85, "VHS85", "Cursed 80s/90s Training Tapes", "Wendy's Grill Skills Rap, Pizza Hut 1988, Blockbuster & McDonald's VHS", "Easter Egg", 0xFF7C4DFF, RetroChannelKind.YOUTUBE, clips = vhs85FreshClips),
        RetroChannel("retro_ch_86_fit90", 86, "FIT90", "BodyBreak '94 Neon Fitness", "Mike vs. Chris Live Home Assistant Health Rivalry • 90s Aerobics & Jazzercise", "Fitness", 0xFFFF2E97, RetroChannelKind.FITNESS_90S),
        RetroChannel("retro_ch_88_buffy", 88, "BUFFY", "Buffy the Vampire Slayer", "24/7 Buffy the Vampire Slayer • Sunnydale Full Episodes & Marathons", "Sci-Fi", 0xFFD50000, RetroChannelKind.YOUTUBE, clips = buffyChannelClips),
        RetroChannel("retro_ch_89_boys", 89, "BOYS", "BOYS • All Hot Men 24/7", "Male Fitness Models, Miami Swimwear Runways & Firefighters Calendar", "Pride / Men", 0xFFFF1744, RetroChannelKind.YOUTUBE, clips = boysChannelClips),
        RetroChannel("retro_ch_90_blk90", 90, "BLK90", "90s Blockbuster Movies (Pluto)", "24/7 Retro Action & 90s Blockbuster Movies (Pluto TV Live)", "Movies", 0xFF1565C0, RetroChannelKind.HLS_LIVE, clips = blockbuster90sPlutoClips),
        RetroChannel("retro_ch_91_discv", 91, "DISCV", "Discovery Canada '90s", "How It's Made, Mayday Air Crash Investigation & Daily Planet Canada", "Docs", 0xFF00ACC1, RetroChannelKind.YOUTUBE, clips = discoveryCanada90sClips),
        RetroChannel("retro_ch_92_disney", 92, "DISNY", "Wonderful World of Disney", "Full-Length 90s ABC Sunday Night Disney Movies & Family Features", "Movies", 0xFF2979FF, RetroChannelKind.YOUTUBE, clips = wonderfulWorldOfDisneyClips),
        // 1995 Fundy Cable Fake Pay-Per-View Adult/Mature Block (CH 95–97)
        RetroChannel(
            id = "retro_ch_95_bofx",
            number = 95,
            callSign = "BOF-X",
            name = "BOYS ON FILM • Gay Cinema PPV",
            tagline = "18+ Award-Winning Queer Indie Short Films & Gay Romance Cinema (Fake PPV)",
            category = "PPV 18+",
            accentHex = 0xFFFF2E97,
            kind = RetroChannelKind.YOUTUBE,
            clips = RetroPpvAndPlutoPools.boysOnFilmPpvClips,
            ppvConfig = RetroPpvConfig(
                priceLabel = "\$4.99 / NIGHT",
                ratingLabel = "18+ ADULT",
                eventTitle = "BOYS ON FILM • QUEER CINEMA PAY-PER-VIEW",
                disclaimerLine = "ADULT CONTENT NOTICE (18+): Mature LGBTQ+ indie films, romance & festival shorts. By selecting ORDER NOW you confirm you are 18+ and authorize this parody 1995 cable-box descrambler (\$0.00 real charge)."
            )
        ),
        RetroChannel(
            id = "retro_ch_96_ppv_comedy",
            number = 96,
            callSign = "PPV-1",
            name = "90s UNCUT COMEDY PPV",
            tagline = "18+ Uncensored 1990s HBO & Showtime Stand-Up Specials (Fake PPV)",
            category = "PPV 18+",
            accentHex = 0xFFFFB300,
            kind = RetroChannelKind.YOUTUBE,
            clips = RetroPpvAndPlutoPools.comedyUncutPpvClips,
            ppvConfig = RetroPpvConfig(
                priceLabel = "\$3.99 / EVENT",
                ratingLabel = "18+ UNCUT",
                eventTitle = "90s LATE-NIGHT UNCUT COMEDY SPECIALS",
                disclaimerLine = "MATURE AUDIENCE NOTICE (18+): Unedited 1990s stand-up comedy specials with explicit language & adult humor. Ordering descrambles this channel for the current session (\$0.00 real charge)."
            )
        ),
        RetroChannel(
            id = "retro_ch_97_ppv_afterdark",
            number = 97,
            callSign = "PPV-2",
            name = "AFTER DARK ADULT CINEMA PPV",
            tagline = "18+ Late-Night Indie Dramas, Queer Cinema & 90s Neo-Noir Thrillers (Fake PPV)",
            category = "PPV 18+",
            accentHex = 0xFFD500F9,
            kind = RetroChannelKind.YOUTUBE,
            clips = RetroPpvAndPlutoPools.afterDarkCinemaPpvClips,
            ppvConfig = RetroPpvConfig(
                priceLabel = "\$4.99 / NIGHT",
                ratingLabel = "18+ ADULT",
                eventTitle = "AFTER DARK • LATE-NIGHT ADULT CINEMA PPV",
                disclaimerLine = "ADULT CONTENT NOTICE (18+): Mature late-night indie dramas, queer cinema & R-rated 90s neo-noir thrillers. Ordering authorizes parody cable-box descrambling for this session (\$0.00 real charge)."
            )
        ),
        RetroChannel("retro_ch_98_vcr", 98, "VCR 1", "VIDEO 1 Input", "No Tape Inserted • SP 0:00:00", "Utility", 0xFF1565C0, RetroChannelKind.VCR_BLUE),
        RetroChannel("retro_ch_99_beau", 99, "BEAU", "Beau TV (Beauregard)", "Squirrels, Birds, Nature & Boston Terrier Friends — Made for Beauregard!", "Pets", 0xFFFFAB00, RetroChannelKind.YOUTUBE, clips = beauTvClips),
        RetroChannel("retro_ch_100_secret", 100, "???", "CH 100: Kingsclear Underground", "UNAUTHORIZED PIRATE SIGNAL • GTA-Level Parody & Secret Easter Eggs", "Hidden", 0xFFFF00FF, RetroChannelKind.HIDDEN_100),
        // Digital Cable Tier — Verified Live Pluto TV Channels (CH 101–108)
        RetroChannel("retro_ch_101_brit", 101, "BRIT", "British Comedy 24/7", "24/7 Classic British Sitcoms & Comedy (Pluto TV Live)", "Comedy", 0xFF3B82F6, RetroChannelKind.HLS_LIVE, clips = RetroPpvAndPlutoPools.plutoBritishComedyClips),
        RetroChannel("retro_ch_102_sitcm", 102, "SITCM", "More 90s/00s Comedy", "24/7 Classic Sitcoms & Laughs (Pluto TV Live)", "Sitcoms", 0xFFF59E0B, RetroChannelKind.HLS_LIVE, clips = RetroPpvAndPlutoPools.plutoMoreComedyClips),
        RetroChannel("retro_ch_103_lucy", 103, "LUCY", "I Love Lucy 24/7", "24/7 Lucille Ball & Desi Arnaz Classic Episodes (Pluto TV Live)", "Classic TV", 0xFFEC4899, RetroChannelKind.HLS_LIVE, clips = RetroPpvAndPlutoPools.plutoILoveLucyClips),
        RetroChannel("retro_ch_104_vrty", 104, "VRTY", "Classic TV Variety", "24/7 Golden-Age Variety & Comedy Hours (Pluto TV Live)", "Classic TV", 0xFFA855F7, RetroChannelKind.HLS_LIVE, clips = RetroPpvAndPlutoPools.plutoClassicVarietyClips),
        RetroChannel("retro_ch_105_scifi", 105, "SCIFI", "Pluto TV Sci-Fi 24/7", "24/7 Retro Sci-Fi Movies & Series (Pluto TV Live)", "Sci-Fi", 0xFF06B6D4, RetroChannelKind.HLS_LIVE, clips = RetroPpvAndPlutoPools.plutoSciFiClips),
        RetroChannel("retro_ch_106_cult", 106, "CULT", "Midnight Cult Films", "24/7 Cult Classics & Grindhouse Cinema (Pluto TV Live)", "Movies", 0xFFEF4444, RetroChannelKind.HLS_LIVE, clips = RetroPpvAndPlutoPools.plutoCultFilmsClips),
        RetroChannel("retro_ch_107_vevo9", 107, "VEVO9", "Vevo '90s Music Videos", "24/7 Non-Stop Official 1990s Music Videos (Pluto TV / Vevo Live)", "Music TV", 0xFF10B981, RetroChannelKind.HLS_LIVE, clips = RetroPpvAndPlutoPools.plutoVevo90sClips),
        RetroChannel("retro_ch_108_vpop", 108, "VPOP", "Vevo Pop & Divas", "24/7 Iconic Pop Hits & Music Videos (Pluto TV / Vevo Live)", "Music TV", 0xFFF43F5E, RetroChannelKind.HLS_LIVE, clips = RetroPpvAndPlutoPools.plutoVevoPopClips)
    )

    /**
     * Expanded Holiday Dial (Nov 15 – Jan 5):
     * CH 01 Prevue Guide, CH 02 Live Weather Network '94, CH 12 Just For Laughs Gags,
     * CH 13 Weekly Events Bulletin, CH 18 Star Trek 24/7, CH 20 CFN '94 Finance,
     * 14 Christmas channels, CH 39 Best 90s Sitcoms, CH 40 90s Nostalgia Roulette,
     * CH 49 AI Cinema & Neural TV, CH 50–53 Pride/Men, and CH 68–99 Easter Eggs.
     */
    private fun buildHolidayDial(): List<RetroChannel> = buildList {
        addAll(fakeUtilityChannelsTop())
        add(RetroChannel("retro_mtv", 8, "MTV90", "MTV & VH1 80s/90s", "Original Broadcast Music Video Blocks", "Music TV", 0xFFD81B60, RetroChannelKind.YOUTUBE, clips = mtvMusicClips))
        add(RetroChannel("retro_ch_09_duckt", 9, "DUCKT", "DuckTales & 90s Toons 24/7", "DuckTales, Chip 'n Dale Rescue Rangers, Inspector Gadget & Darkwing Duck", "Cartoons", 0xFFFFB300, RetroChannelKind.YOUTUBE, clips = ducktChannelClips))
        add(RetroChannel("retro_snick", 10, "SNICK", "SNICK & Disney 90s", "Nickelodeon SNICK & The Disney Afternoon", "Kids 90s", 0xFFFF6D00, RetroChannelKind.YOUTUBE, clips = kidsNostalgiaClips))
        add(RetroChannel("retro_comedy", 11, "LAUGH", "90s Stand-Up & Sketch", "Comedy Central, Whose Line & 90s Specials", "Comedy", 0xFFFFCA28, RetroChannelKind.YOUTUBE, clips = comedyStandupClips))
        add(RetroChannel("retro_jfl_gags", 12, "GAGS", "Just For Laughs: Gags", "Non-Stop Classic Hidden Camera Pranks from Montreal", "Comedy", 0xFFFF5252, RetroChannelKind.YOUTUBE, clips = jflGagsClips + xmasJflGagsClips))
        add(RetroChannel("retro_ch_13_events", 13, "EVENT", "Weekly Events Channel", "90s Rotating Community Bulletin • This Week & Weekend", "Community", 0xFF00C853, RetroChannelKind.WEEKLY_EVENTS))
        add(RetroChannel("retro_old_time_tv", 14, "OLDTV", "The Old Time Channel", "Little House, Anne of Green Gables, Road to Avonlea, Lassie, Gilligan, Jeannie & Bewitched", "Classic TV", 0xFF8D6E63, RetroChannelKind.YOUTUBE, clips = oldTimeTvClips))
        add(RetroChannel("retro_scifi", 15, "MYST", "Sci-Fi & Mysteries", "Unsolved Mysteries & MST3K Marathons", "Sci-Fi", 0xFF5E35B1, RetroChannelKind.YOUTUBE, clips = scifiMysteryClips))
        add(RetroChannel("retro_action", 16, "ACTN", "80s/90s Action TV", "Syndicated Action Adventures & Retro Promos", "Action", 0xFFFF5722, RetroChannelKind.YOUTUBE, clips = actionAdventureClips))
        add(RetroChannel("retro_ch_17_dinos", 17, "DINOS", "The Dinosaurs Channel", "24/7 Dinosaurs (1991–1994) • Not the Mama! Full Episodes", "Sitcoms", 0xFF43A047, RetroChannelKind.YOUTUBE, clips = dinosaurs90sClips))
        add(RetroChannel("retro_star_trek", 18, "TREK", "Star Trek 24/7 (Live)", "24/7 Full Episodes • Pluto TV Star Trek (TNG & Classics)", "Sci-Fi", 0xFF42A5F5, RetroChannelKind.HLS_LIVE, clips = starTrekTngPlutoClips))
        add(RetroChannel("retro_toonami", 19, "TOONM", "Toonami & 90s Anime", "Classic Toonami Broadcast Cycles & Bumps", "Anime", 0xFF00B0FF, RetroChannelKind.YOUTUBE, clips = animeToonamiClips + sailorMoonBonusClips))
        add(RetroChannel("retro_ch_20_finance", 20, "MONEY", "Mickey Money Financial Live", "Holistic Markets, Crypto, BoC Rates, Inflation & Portfolio w/ Mickey Money", "Finance", 0xFF00E676, RetroChannelKind.FINANCE_90S))
        add(RetroChannel("retro_commercials", 21, "VAULT", "90s Commercial Vault", "Pure 1990–1999 TV Commercial Marathons", "Nostalgia", 0xFF43A047, RetroChannelKind.YOUTUBE, clips = commercialsVaultClips))
        add(RetroChannel("retro_ch_22_fav90", 22, "FAV90", "90s Favs Channel", "Saved by the Bell, Blossom, Boy Meets World, Breaker High & Ocean Girl", "Sitcoms", 0xFF00BCD4, RetroChannelKind.YOUTUBE, clips = favs90sClips))
        add(RetroChannel("retro_cooking", 23, "COOK", "Retro Cooking & Home", "Julia Child, Yan Can Cook & This Old House", "Lifestyle", 0xFF8BC34A, RetroChannelKind.YOUTUBE, clips = cookingHomeClips))
        // Holiday Prime Block (CH 24–36): 13 dedicated Christmas channels!
        add(RetroChannel("retro_xmas_ads", 24, "XADS", "Holiday Ads & Toons", "Vintage Christmas Commercials & Cartoons", "Holiday", 0xFF2E7D32, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasCommercialsClips + xmasCartoonsClips))
        add(RetroChannel("retro_xmas_yule", 25, "YULE", "WPIX Yule Log & Vinyl", "Crackling Fireplace & Classic Holiday Hits", "Holiday", 0xFFE65100, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasYuleLogClips + xmasMusicClips))
        add(RetroChannel("retro_xmas_movies", 26, "XMVO", "24/7 Christmas Movies", "Full-Length Holiday Classics: Miracle on 34th, Scrooge & More", "Holiday", 0xFFB71C1C, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasMoviesClips))
        add(RetroChannel("retro_xmas_sitcoms", 27, "XSIT", "Holiday Sitcoms & TGIF", "80s/90s Christmas Sitcom Episodes & Marathons", "Holiday", 0xFF388E3C, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasSitcomsClips + xmasRelocatedArchiveClips))
        add(RetroChannel("retro_xmas_santa", 28, "SANTA", "The Santa Channel (North Pole)", "Live from the North Pole • Santa's Village, Toy Factory & Reindeer", "Holiday", 0xFFD50000, RetroChannelKind.YOUTUBE, isHoliday = true, clips = santaNorthPoleClips))
        add(RetroChannel("retro_xmas_toys", 29, "XTOY", "80s/90s Holiday Toy Ads", "Toys R Us, Nintendo, Sega & Classic Toy Ads", "Holiday", 0xFFF9A825, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasToysClips))
        add(RetroChannel("retro_xmas_nick", 30, "XNICK", "90s Nick & Disney Xmas", "Disney Channel, Fox Kids & CN Holiday Blocks", "Holiday", 0xFFFF6D00, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasNickDisneyClips))
        add(RetroChannel("retro_xmas_mtv", 31, "XMTV", "MTV 80s/90s Christmas", "Classic Holiday Pop & MTV Christmas Specials", "Holiday", 0xFFD81B60, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasMtvPopClips))
        add(RetroChannel("retro_xmas_jazz", 32, "XJAZ", "Cozy Christmas Jazz", "Charlie Brown Piano & Vintage Vinyl Lounge", "Holiday", 0xFF00897B, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasJazzLoungeClips))
        add(RetroChannel("retro_xmas_games", 33, "XGAM", "Christmas Game Shows", "Holiday Wheel of Fortune, Price Is Right & Feud", "Holiday", 0xFFFFB300, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasGameShowsClips))
        add(RetroChannel("retro_xmas_golden", 34, "XGOLD", "Golden Age Christmas", "Bing Crosby, Sinatra, Dean Martin & Variety", "Holiday", 0xFFAD1457, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasGoldenAgeClips))
        add(RetroChannel("retro_xmas_village", 35, "XSNOW", "Snowy Village & Cabin", "Winter Trains, Snowfall & Cozy Christmas Eve", "Holiday", 0xFF0288D1, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasWinterVillageClips))
        add(RetroChannel("retro_xmas_classic_tv", 36, "XCLSC", "Classic TV Christmas", "Bewitched, Jeannie, Gilligan, Lucy, Hillbillies & Andy Griffith", "Holiday", 0xFFD84315, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasClassicTvClips))
        // Late-Night & Specialty Cable (CH 37–49)
        add(RetroChannel("retro_ch_37_men24", 37, "MEN24", "24/7 Men (Shirtless & Sexy)", "Diverse Shirtless Men, Swimwear, Resortwear & Underwear Runways 24/7", "Pride / Men", 0xFF38BDF8, RetroChannelKind.YOUTUBE, clips = men24ChannelClips))
        add(RetroChannel("retro_game_shows", 38, "GAME", "Classic Game Shows", "Wheel of Fortune & Price Is Right (80s/90s)", "Game Shows", 0xFFFFC107, RetroChannelKind.YOUTUBE, clips = gameShowsClips))
        add(RetroChannel("retro_best_90s_sitcoms", 39, "SIT90", "Best 90s Sitcoms", "Seinfeld, Fresh Prince, Frasier, 3rd Rock, Home Improvement & Golden Girls", "Sitcoms", 0xFFFFB300, RetroChannelKind.YOUTUBE, clips = best90sSitcomsClips))
        add(RetroChannel("retro_nostalgia_mix", 40, "MIX90", "90s Nostalgia Roulette", "Total 90s Grab Bag: Windows 95, Blockbuster, MTV, SNL, Talk & Ads", "Nostalgia", 0xFFF4511E, RetroChannelKind.YOUTUBE, clips = nostalgia90sMixClips + scareTacticsBonusClips))
        add(RetroChannel("retro_ch_41_heart", 41, "HEART", "The HEART Channel", "Mr. Dressup, Mister Rogers, Lamb Chop & Sharon, Lois & Bram", "Kids 90s", 0xFFFF4081, RetroChannelKind.YOUTUBE, clips = heartChannelClips))
        add(RetroChannel("retro_info", 42, "SHOP", "3 AM Infomercials", "Ron Popeil, QVC & Late-Night Direct TV", "After Hours", 0xFFAB47BC, RetroChannelKind.YOUTUBE, clips = infomercialsQvcClips))
        add(RetroChannel("retro_bobross", 43, "PAINT", "Bob Ross 24/7", "The Joy of Painting — Happy Little Trees", "Cozy", 0xFF26A69A, RetroChannelKind.YOUTUBE, clips = bobRossClips))
        add(RetroChannel("retro_ch_44_can90", 44, "CAN90", "The CANADA Channel", "80s/90s Canadian TV, House Hippo, Don't Put It in Your Mouth, CBC/CTV Ads & Red Green", "Canada 90s", 0xFFD50000, RetroChannelKind.YOUTUBE, clips = canada90sChannelClips + heritageMinutesClips))
        add(RetroChannel("retro_muppets", 45, "MUPP", "The Muppet Channel", "Muppet Family Christmas, Emmet Otter & Classic Muppet Show", "Holiday", 0xFF43A047, RetroChannelKind.YOUTUBE, isHoliday = true, clips = xmasMuppetsClips + muppetsClips.take(4)))
        add(RetroChannel("retro_ytv", 46, "YTV", "YTV Classic Canada", "The Zone w/ PJ Phil & Snit, Uh Oh!, ReBoot & Video Top 10", "Canada 90s", 0xFF00C853, RetroChannelKind.YOUTUBE, clips = ytvCanadaClips))
        add(RetroChannel("retro_90s_toons", 47, "TOON9", "Classic 90s Cartoons", "Animaniacs, Pinky & the Brain, DuckTales, Rescue Rangers & 90s Animation", "Cartoons", 0xFFFFB300, RetroChannelKind.YOUTUBE, clips = RetroCatalog2027Pools.toon9WarnerExpansionClips + classic90sToonsClips))
        add(RetroChannel("retro_heritage", 48, "CANAD", "Heritage Minutes 24/7", "Canadian Heritage Minutes, Burnt Toast, Basketball & House Hippo", "Canada 90s", 0xFFD50000, RetroChannelKind.YOUTUBE, clips = heritageMinutesClips))
        add(RetroChannel("retro_ch_49_oprah", 49, "OPRAH", "The Oprah Channel (90s)", "Classic 1990s The Oprah Winfrey Show • Full Episodes", "Talk TV", 0xFFAB47BC, RetroChannelKind.YOUTUBE, clips = oprah90sClips))
        // Queer & Men's Pride Block (CH 50–53)
        add(RetroChannel("retro_gay_news", 50, "OUTTV", "Gay News & Queer Culture", "Queer News Tonight, The Advocate, OutTV & LGBTQ+ History", "Pride / Men", 0xFFE040FB, RetroChannelKind.YOUTUBE, clips = gayNewsCultureClips))
        add(RetroChannel("retro_ch_51_frasr", 51, "FRASR", "Frasier 24/7", "24/7 Full Episodes • Pluto TV Frasier Live", "Sitcoms", 0xFFFFB300, RetroChannelKind.HLS_LIVE, clips = frasierPlutoClips))
        add(RetroChannel("retro_ch_52_skin", 52, "SKIN", "SKIN After Dark (Gay Cinema)", "Late-Night Gay Men's Cinema, Romance & After-Dark Indie Features", "After Dark", 0xFFD500F9, RetroChannelKind.YOUTUBE, clips = skinGayCinemaClips))
        add(RetroChannel("retro_ch_53_oddsp", 53, "ODDSP", "Oddball Sports 24/7", "Sports for Non-Sports People • Marble League, Cheese Rolling, Crufts & Chase Tag", "Oddball Sports", 0xFF00E676, RetroChannelKind.YOUTUBE, clips = oddballSportsClips))
        // Dedicated 24/7 Full-Episode Star Trek Pluto TV Channels (CH 54–55)
        add(RetroChannel("retro_star_trek_ds9", 54, "DS9", "Star Trek: DS9 24/7", "24/7 Full Episodes • Pluto TV Deep Space Nine Live", "Sci-Fi", 0xFF29B6F6, RetroChannelKind.HLS_LIVE, clips = starTrekDs9PlutoClips))
        add(RetroChannel("retro_star_trek_voy", 55, "VOY", "Star Trek: Voyager 24/7", "24/7 Full Episodes • Pluto TV Voyager Live", "Sci-Fi", 0xFF7E57C2, RetroChannelKind.HLS_LIVE, clips = starTrekVoyPlutoClips))
        // Curated 90s Classics, Divas, Cult TV & Home Robotics (CH 56–66)
        add(RetroChannel("retro_sabrina", 56, "SABRN", "Sabrina the Teenage Witch", "Peak 90s After-School TV • 24/7 Full Episodes (Pluto Live)", "Sitcoms", 0xFFAB47BC, RetroChannelKind.HLS_LIVE, clips = sabrinaPlutoClips))
        add(RetroChannel("retro_xfiles", 57, "XFILE", "The X-Files 24/7", "Paranormal & Sci-Fi Full Episodes • The Truth Is Out There", "Sci-Fi", 0xFF00E676, RetroChannelKind.HLS_LIVE, clips = xFilesPlutoClips))
        add(RetroChannel("retro_golden_girls", 58, "GLDEN", "The Golden Girls", "Full Episodes 24/7 • Sophia, Dorothy, Rose & Blanche", "Sitcoms", 0xFFFFCA28, RetroChannelKind.YOUTUBE, clips = goldenGirlsFullClips))
        add(RetroChannel("retro_steve_irwin", 59, "IRWIN", "Steve Irwin Animal Channel", "Crikey! The Crocodile Hunter & Australia Zoo Wildlife", "Nature", 0xFF66BB6A, RetroChannelKind.YOUTUBE, clips = steveIrwinClips))
        add(RetroChannel("retro_murder_she_wrote", 60, "MURDR", "Murder, She Wrote 24/7", "Jessica Fletcher Mysteries • Cabot Cove 24/7 (Pluto Live)", "Mystery", 0xFFFF7043, RetroChannelKind.HLS_LIVE, clips = murderSheWrotePlutoClips))
        add(RetroChannel("retro_mtv_80s", 61, "MTV80", "All 80s Music Videos (MTV)", "1980s MTV Music Videos, Original VJs & Classic 80s Hits 24/7", "Music TV", 0xFFFF1744, RetroChannelKind.YOUTUBE, clips = mtv80sClips))
        add(RetroChannel("retro_sitcoms", 62, "PRIME", "90s Primetime & TGIF", "TGIF, Nick at Nite & Must See TV Blocks", "Sitcoms", 0xFF7B1FA2, RetroChannelKind.YOUTUBE, clips = sitcomsPrimetimeClips))
        add(RetroChannel("retro_cheers", 63, "CHEER", "Cheers 24/7", "Where Everybody Knows Your Name • 24/7 Full Episodes (Pluto Live)", "Sitcoms", 0xFFFFA726, RetroChannelKind.HLS_LIVE, clips = cheersPlutoClips))
        add(RetroChannel("retro_cher_tv", 64, "CHER", "Cher TV (Living Tribute)", "All Cher, All The Time • Music Videos, Letterman & Sonny & Cher", "Music TV", 0xFFE040FB, RetroChannelKind.YOUTUBE, clips = cherTvClips))
        add(RetroChannel("retro_diva_tv", 65, "DIVAS", "Diva TV • 80s & 90s Hits", "Whitney, Mariah, Céline, Madonna, Tina, Shania, Cyndi & Janet", "Music TV", 0xFFFF4081, RetroChannelKind.YOUTUBE, clips = divaTvClips))
        add(RetroChannel("retro_ch_66_robo", 66, "ROBO", "Gilbert & Anne Robot TV", "Live Robot Vacuum Stats, Floor Maps & Dispatch Controls", "Utility", 0xFF00E5FF, RetroChannelKind.ROBOT_VACUUM))
        add(RetroChannel("retro_ch_67_er", 67, "ER-TV", "ER 24/7", "24/7 Classic 90s ER Medical Drama • County General Full Episodes", "Drama", 0xFF00B0FF, RetroChannelKind.YOUTUBE, clips = erTvClips))
        add(RetroChannel("retro_gilligans_island", 70, "GILLN", "Gilligan's Island", "A Three-Hour Tour • Gilligan, The Skipper, Ginger & Mary Ann", "Classic TV", 0xFFFFB300, RetroChannelKind.YOUTUBE, clips = gilligansIslandClips))
        add(RetroChannel("retro_i_dream_jeannie", 72, "JEANN", "I Dream of Jeannie", "Barbara Eden & Larry Hagman • Full Episodes & Classic Magic", "Classic TV", 0xFFEC407A, RetroChannelKind.YOUTUBE, clips = iDreamOfJeannieClips))
        add(RetroChannel("retro_toons", 87, "TOONS", "Saturday Cartoons", "Fox Kids, Cartoon Network & 90s Holiday Blocks", "Cartoons", 0xFF00ACC1, RetroChannelKind.YOUTUBE, clips = saturdayCartoonsClips + xmasSaturdayCartoonsClips))
        addAll(fakeChannelsBottom())
    }.sortedBy { it.number }

    /**
     * Year-Round Classic 2027 Dial (Post-Christmas Network Rebuild):
     * Restores CH 24–36 Classic Dial with TIMEWARP on CH 25, AFTERSCHOOL '97 on CH 32,
     * expanded Warner/90s TOON9 on CH 33, de-seasonalized MUPP on CH 31, and introduces
     * BACKLOT (38), MIDNIGHT SOCIETY (39), THE MALL (40), SICK DAY (42), SITCOMVERSE (43),
     * HINDSIGHT AFTER HOURS (45), VIDEO RENTAL (46), BLOOP! (47), NFB VAULT (48),
     * CHANNEL ZERO (93), and THE OTHER CHANNEL (94). Zero Christmas programming on default dial.
     */
    private fun buildClassicDial(): List<RetroChannel> = buildList {
        addAll(fakeUtilityChannelsTop())
        add(RetroChannel("retro_movies", 8, "MOVIE", "80s/90s VHS Cinema", "Classic Retro Films & VHS Trailer Reels", "Movies", 0xFFFF7043, RetroChannelKind.YOUTUBE, clips = retroMoviesClips))
        add(RetroChannel("retro_ch_09_duckt", 9, "DUCKT", "DuckTales & 90s Toons 24/7", "DuckTales, Chip 'n Dale Rescue Rangers, Inspector Gadget & Darkwing Duck", "Cartoons", 0xFFFFB300, RetroChannelKind.YOUTUBE, clips = ducktChannelClips))
        add(RetroChannel("retro_comedy", 10, "LAUGH", "90s Stand-Up & Sketch", "Comedy Central, Whose Line & 90s Specials", "Comedy", 0xFFFFCA28, RetroChannelKind.YOUTUBE, clips = comedyStandupClips))
        add(RetroChannel("retro_latenight", 11, "LATE", "Late Night 90s", "Classic Conan & Letterman Broadcasts", "Talk TV", 0xFF3949AB, RetroChannelKind.YOUTUBE, clips = lateNightClips))
        add(RetroChannel("retro_jfl_gags", 12, "GAGS", "Just For Laughs: Gags", "Non-Stop Classic Hidden Camera Pranks from Montreal", "Comedy", 0xFFFF5252, RetroChannelKind.YOUTUBE, clips = jflGagsClips))
        add(RetroChannel("retro_ch_13_events", 13, "EVENT", "Weekly Events Channel", "90s Rotating Community Bulletin • This Week & Weekend", "Community", 0xFF00C853, RetroChannelKind.WEEKLY_EVENTS))
        add(RetroChannel("retro_old_time_tv", 14, "OLDTV", "The Old Time Channel", "Little House, Anne of Green Gables, Road to Avonlea, Lassie, Gilligan, Jeannie & Bewitched", "Classic TV", 0xFF8D6E63, RetroChannelKind.YOUTUBE, clips = oldTimeTvClips))
        add(RetroChannel("retro_scifi", 15, "MYST", "Sci-Fi & Mysteries", "Unsolved Mysteries & MST3K Marathons", "Sci-Fi", 0xFF5E35B1, RetroChannelKind.YOUTUBE, clips = scifiMysteryClips))
        add(RetroChannel("retro_action", 16, "ACTN", "80s/90s Action TV", "Syndicated Action Adventures & Retro Promos", "Action", 0xFFFF5722, RetroChannelKind.YOUTUBE, clips = actionAdventureClips))
        add(RetroChannel("retro_ch_17_dinos", 17, "DINOS", "The Dinosaurs Channel", "24/7 Dinosaurs (1991–1994) • Not the Mama! Full Episodes", "Sitcoms", 0xFF43A047, RetroChannelKind.YOUTUBE, clips = dinosaurs90sClips))
        add(RetroChannel("retro_star_trek", 18, "TREK", "Star Trek 24/7 (Live)", "24/7 Full Episodes • Pluto TV Star Trek (TNG & Classics)", "Sci-Fi", 0xFF42A5F5, RetroChannelKind.HLS_LIVE, clips = starTrekTngPlutoClips))
        add(RetroChannel("retro_toonami", 19, "TOONM", "Toonami & 90s Anime", "Classic Toonami Broadcast Cycles, Bumps & Original Sailor Moon", "Anime", 0xFF00B0FF, RetroChannelKind.YOUTUBE, clips = animeToonamiClips + sailorMoonBonusClips))
        add(RetroChannel("retro_ch_20_finance", 20, "MONEY", "Mickey Money Financial Live", "Holistic Markets, Crypto, BoC Rates, Inflation & Portfolio w/ Mickey Money", "Finance", 0xFF00E676, RetroChannelKind.FINANCE_90S))
        add(RetroChannel("retro_docs", 21, "SPACE", "Discovery & NASA 90s", "Classic Science, Nature & Space Shuttle TV", "Docs", 0xFF00897B, RetroChannelKind.YOUTUBE, clips = discoverySpaceClips))
        add(RetroChannel("retro_ch_22_fav90", 22, "FAV90", "90s Favs Channel", "Saved by the Bell, Blossom, Boy Meets World, Breaker High & Ocean Girl", "Sitcoms", 0xFF00BCD4, RetroChannelKind.YOUTUBE, clips = favs90sClips))
        add(RetroChannel("retro_game_shows", 23, "GAME", "Classic Game Shows", "Wheel of Fortune & Price Is Right (80s/90s)", "Game Shows", 0xFFFFC107, RetroChannelKind.YOUTUBE, clips = gameShowsClips))
        // Restored Classic Dial Core (CH 24–36)
        add(RetroChannel("retro_best_90s_sitcoms", 24, "SIT90", "Best 90s Sitcoms", "Seinfeld, Fresh Prince, Frasier, 3rd Rock, Home Improvement & Golden Girls", "Sitcoms", 0xFFFFB300, RetroChannelKind.YOUTUBE, clips = best90sSitcomsClips))
        add(RetroChannel("retro_timewarp", 25, "WARP", "TIMEWARP", "Cable from another year • 1990–2005 Simulated Archive Broadcast", "Time Capsule", 0xFF2979FF, RetroChannelKind.YOUTUBE, clips = RetroCatalog2027Pools.timewarpClips, overlayMode = RetroStationOverlayMode.TIMEWARP))
        add(RetroChannel("retro_nostalgia_mix", 26, "MIX90", "90s Nostalgia Roulette", "Total 90s Grab Bag: Windows 95, Blockbuster, MTV, SNL, Talk & Ads", "Nostalgia", 0xFFF4511E, RetroChannelKind.YOUTUBE, clips = nostalgia90sMixClips + scareTacticsBonusClips))
        add(RetroChannel("retro_kids80", 27, "KIDS8", "80s Kids & PBS Retro", "Reading Rainbow & 80s Saturday Morning", "Kids 80s", 0xFF29B6F6, RetroChannelKind.YOUTUBE, clips = kids80sClips))
        add(RetroChannel("retro_info", 28, "SHOP", "3 AM Infomercials", "Ron Popeil, QVC & Late-Night Direct TV", "After Hours", 0xFFAB47BC, RetroChannelKind.YOUTUBE, clips = infomercialsQvcClips))
        add(RetroChannel("retro_bobross", 29, "PAINT", "Bob Ross 24/7", "The Joy of Painting — Happy Little Trees", "Cozy", 0xFF26A69A, RetroChannelKind.YOUTUBE, clips = bobRossClips))
        add(RetroChannel("retro_afterhours", 30, "AFTER", "After Hours Analog", "Late-Night Cozy VHS & Weather Vibes", "After Hours", 0xFF5C6BC0, RetroChannelKind.YOUTUBE, clips = afterHoursClips))
        add(RetroChannel("retro_muppets", 31, "MUPP", "The Muppet Channel", "Classic Muppet Show, Muppets Tonight & Jim Henson Specials (Year-Round)", "Classic TV", 0xFF43A047, RetroChannelKind.YOUTUBE, clips = muppetsClips))
        add(RetroChannel("retro_ytv", 32, "AS97", "AFTERSCHOOL '97", "School's out • Animaniacs, Pinky & the Brain, Rugrats, Hey Arnold!, Magic School Bus & YTV", "Kids 90s", 0xFF76FF03, RetroChannelKind.YOUTUBE, clips = (RetroCatalog2027Pools.afterschool97Clips + ytvCanadaClips.filter { it.youtubeId != "-BIExEbeldw" }).distinctBy { it.youtubeId }, overlayMode = RetroStationOverlayMode.AFTERSCHOOL_97))
        add(RetroChannel("retro_90s_toons", 33, "TOON9", "Classic 90s Cartoons", "Warner Bros Animation, Animaniacs, Pinky & the Brain, DuckTales & 90s Favorites", "Cartoons", 0xFFFFB300, RetroChannelKind.YOUTUBE, clips = (RetroCatalog2027Pools.toon9WarnerExpansionClips + classic90sToonsClips).distinctBy { it.youtubeId }, overlayMode = RetroStationOverlayMode.TOON9_WARNER))
        add(RetroChannel("retro_heritage", 34, "CANAD", "Heritage Minutes 24/7", "Canadian Heritage Minutes, Burnt Toast, Basketball & House Hippo", "Canada 90s", 0xFFD50000, RetroChannelKind.YOUTUBE, clips = heritageMinutesClips))
        add(RetroChannel("retro_ai_tv", 35, "AI-TV", "AI Cinema & Neural TV", "Neural Viz, Wonder Studios Sci-Fi, Corridor AI Anime & Unhinged AI Sitcoms", "AI Broadcast", 0xFF00E5FF, RetroChannelKind.YOUTUBE, clips = aiChannelClips))
        add(RetroChannel("retro_commercials", 36, "VAULT", "90s Commercial Vault", "Pure 1990–1999 TV Commercial Marathons", "Nostalgia", 0xFF43A047, RetroChannelKind.YOUTUBE, clips = commercialsVaultClips))
        // New 2027 Signature Cable Network Block (CH 37–48)
        add(RetroChannel("retro_ch_37_men24", 37, "MEN24", "24/7 Men (Shirtless & Sexy)", "Diverse Shirtless Men, Swimwear, Resortwear & Underwear Runways 24/7", "Pride / Men", 0xFF38BDF8, RetroChannelKind.YOUTUBE, clips = men24ChannelClips))
        add(RetroChannel("retro_backlot", 38, "BACK", "BACKLOT", "Behind the television • Cast Interviews, Making-Of Specials & TV Academy Oral History", "TV History", 0xFFFFB300, RetroChannelKind.YOUTUBE, clips = RetroCatalog2027Pools.backlotClips, overlayMode = RetroStationOverlayMode.BACKLOT))
        add(RetroChannel("retro_midnight_society", 39, "NIGHT", "MIDNIGHT SOCIETY", "The good kind of scary • Goosebumps (1995), Are You Afraid of the Dark? & Tales from the Cryptkeeper", "Youth Horror", 0xFFFF6D00, RetroChannelKind.YOUTUBE, clips = RetroCatalog2027Pools.midnightSocietyClips, overlayMode = RetroStationOverlayMode.MIDNIGHT_SOCIETY))
        add(RetroChannel("retro_the_mall", 40, "MALL", "THE MALL", "Meet me at the food court • Virtual 1996 Canadian Shopping Mall & Retail Archives", "Virtual Place", 0xFF26A69A, RetroChannelKind.YOUTUBE, clips = RetroCatalog2027Pools.theMallClips, overlayMode = RetroStationOverlayMode.THE_MALL))
        add(RetroChannel("retro_ch_41_heart", 41, "HEART", "The HEART Channel", "Mr. Dressup, Mister Rogers, Lamb Chop & Sharon, Lois & Bram", "Kids 90s", 0xFFFF4081, RetroChannelKind.YOUTUBE, clips = heartChannelClips))
        add(RetroChannel("retro_sick_day", 42, "SICK", "SICK DAY", "You stayed home from school • Barker Era Price Is Right, Classic Games & Daytime TV", "Daytime TV", 0xFFFFD54F, RetroChannelKind.YOUTUBE, clips = RetroCatalog2027Pools.sickDayClips, overlayMode = RetroStationOverlayMode.SICK_DAY))
        add(RetroChannel("retro_sitcomverse", 43, "SITCOMV", "SITCOMVERSE", "One theme. Many sitcom worlds. • Daily Themed Sitcom Marathons", "Sitcoms", 0xFFE040FB, RetroChannelKind.YOUTUBE, clips = RetroCatalog2027Pools.sitcomverseClips, overlayMode = RetroStationOverlayMode.SITCOMVERSE))
        add(RetroChannel("retro_ch_44_can90", 44, "CAN90", "The CANADA Channel", "80s/90s Canadian TV, House Hippo, Don't Put It in Your Mouth, CBC/CTV Ads & Red Green", "Canada 90s", 0xFFD50000, RetroChannelKind.YOUTUBE, clips = canada90sChannelClips + heritageMinutesClips))
        add(RetroChannel("retro_hindsight_club", 45, "DJH", "HINDSIGHT AFTER HOURS", "Hindsight Club Hour • Mike's 2005–2015 Fredericton Virtual Nightclub TV (Eclipse Music)", "Club TV", 0xFFFF2E97, RetroChannelKind.HINDSIGHT_CLUB))
        add(RetroChannel("retro_video_rental", 46, "VRENT", "VIDEO RENTAL", "Be kind. Rewind. • 90s VHS Opening Reels, Classic Trailers & Staff Picks", "Movies", 0xFFFFEA00, RetroChannelKind.YOUTUBE, clips = RetroCatalog2027Pools.videoRentalClips, overlayMode = RetroStationOverlayMode.VIDEO_RENTAL))
        add(RetroChannel("retro_bloop", 47, "BLOOP", "BLOOP!", "This wasn't supposed to air • Classic TV Bloopers, Outtakes & Control-Room Fails", "Comedy", 0xFFFF5252, RetroChannelKind.YOUTUBE, clips = RetroCatalog2027Pools.bloopClips, overlayMode = RetroStationOverlayMode.BLOOP))
        add(RetroChannel("retro_nfb_vault", 48, "NFB", "NFB VAULT", "A Canadian film time capsule • National Film Board Animation, Vignettes & Documentaries", "Canada Film", 0xFF2E7D32, RetroChannelKind.YOUTUBE, clips = (RetroCatalog2027Pools.nfbVaultClips + RetroCatalog2027Pools.nfbLgbtqEveningClips).distinctBy { it.youtubeId }, overlayMode = RetroStationOverlayMode.NFB_VAULT))
        add(RetroChannel("retro_ch_49_oprah", 49, "OPRAH", "The Oprah Channel (90s)", "Classic 1990s The Oprah Winfrey Show • Full Episodes", "Talk TV", 0xFFAB47BC, RetroChannelKind.YOUTUBE, clips = oprah90sClips))
        add(RetroChannel("retro_gay_news", 50, "OUTTV", "Gay News & Queer Culture", "Queer News Tonight, The Advocate, OutTV & LGBTQ+ History", "Pride / Men", 0xFFE040FB, RetroChannelKind.YOUTUBE, clips = gayNewsCultureClips))
        add(RetroChannel("retro_ch_51_frasr", 51, "FRASR", "Frasier 24/7", "24/7 Full Episodes • Pluto TV Frasier Live", "Sitcoms", 0xFFFFB300, RetroChannelKind.HLS_LIVE, clips = frasierPlutoClips))
        add(RetroChannel("retro_ch_52_skin", 52, "SKIN", "SKIN After Dark (Gay Cinema)", "Late-Night Gay Men's Cinema, Romance & After-Dark Indie Features", "After Dark", 0xFFD500F9, RetroChannelKind.YOUTUBE, clips = skinGayCinemaClips))
        add(RetroChannel("retro_ch_53_oddsp", 53, "ODDSP", "Oddball Sports 24/7", "Sports for Non-Sports People • Marble League, Cheese Rolling, Crufts & Chase Tag", "Oddball Sports", 0xFF00E676, RetroChannelKind.YOUTUBE, clips = oddballSportsClips))
        // Dedicated 24/7 Full-Episode Star Trek Pluto TV Channels (CH 54–55)
        add(RetroChannel("retro_star_trek_ds9", 54, "DS9", "Star Trek: DS9 24/7", "24/7 Full Episodes • Pluto TV Deep Space Nine Live", "Sci-Fi", 0xFF29B6F6, RetroChannelKind.HLS_LIVE, clips = starTrekDs9PlutoClips))
        add(RetroChannel("retro_star_trek_voy", 55, "VOY", "Star Trek: Voyager 24/7", "24/7 Full Episodes • Pluto TV Voyager Live", "Sci-Fi", 0xFF7E57C2, RetroChannelKind.HLS_LIVE, clips = starTrekVoyPlutoClips))
        // Curated 90s Classics, Divas, Cult TV & Home Robotics (CH 56–67)
        add(RetroChannel("retro_sabrina", 56, "SABRN", "Sabrina the Teenage Witch", "Peak 90s After-School TV • 24/7 Full Episodes (Pluto Live)", "Sitcoms", 0xFFAB47BC, RetroChannelKind.HLS_LIVE, clips = sabrinaPlutoClips))
        add(RetroChannel("retro_xfiles", 57, "XFILE", "The X-Files 24/7", "Paranormal & Sci-Fi Full Episodes • The Truth Is Out There", "Sci-Fi", 0xFF00E676, RetroChannelKind.HLS_LIVE, clips = xFilesPlutoClips))
        add(RetroChannel("retro_golden_girls", 58, "GLDEN", "The Golden Girls", "Full Episodes 24/7 • Sophia, Dorothy, Rose & Blanche", "Sitcoms", 0xFFFFCA28, RetroChannelKind.YOUTUBE, clips = goldenGirlsFullClips))
        add(RetroChannel("retro_steve_irwin", 59, "IRWIN", "Steve Irwin Animal Channel", "Crikey! The Crocodile Hunter & Australia Zoo Wildlife", "Nature", 0xFF66BB6A, RetroChannelKind.YOUTUBE, clips = steveIrwinClips))
        add(RetroChannel("retro_murder_she_wrote", 60, "MURDR", "Murder, She Wrote 24/7", "Jessica Fletcher Mysteries • Cabot Cove 24/7 (Pluto Live)", "Mystery", 0xFFFF7043, RetroChannelKind.HLS_LIVE, clips = murderSheWrotePlutoClips))
        add(RetroChannel("retro_mtv_80s", 61, "MTV80", "All 80s Music Videos (MTV)", "1980s MTV Music Videos, Original VJs & Classic 80s Hits 24/7", "Music TV", 0xFFFF1744, RetroChannelKind.YOUTUBE, clips = mtv80sClips))
        add(RetroChannel("retro_toons", 62, "TOONS", "Saturday Cartoons", "Fox Kids, Cartoon Network & 90s Morning Cartoon Blocks", "Cartoons", 0xFF00ACC1, RetroChannelKind.YOUTUBE, clips = saturdayCartoonsClips))
        add(RetroChannel("retro_cheers", 63, "CHEER", "Cheers 24/7", "Where Everybody Knows Your Name • 24/7 Full Episodes (Pluto Live)", "Sitcoms", 0xFFFFA726, RetroChannelKind.HLS_LIVE, clips = cheersPlutoClips))
        add(RetroChannel("retro_cher_tv", 64, "CHER", "Cher TV (Living Tribute)", "All Cher, All The Time • Music Videos, Letterman & Sonny & Cher", "Music TV", 0xFFE040FB, RetroChannelKind.YOUTUBE, clips = cherTvClips))
        add(RetroChannel("retro_diva_tv", 65, "DIVAS", "Diva TV • 80s & 90s Hits", "Whitney, Mariah, Céline, Madonna, Tina, Shania, Cyndi & Janet", "Music TV", 0xFFFF4081, RetroChannelKind.YOUTUBE, clips = divaTvClips))
        add(RetroChannel("retro_ch_66_robo", 66, "ROBO", "Gilbert & Anne Robot TV", "Live Robot Vacuum Stats, Floor Maps & Dispatch Controls", "Utility", 0xFF00E5FF, RetroChannelKind.ROBOT_VACUUM))
        add(RetroChannel("retro_ch_67_er", 67, "ER-TV", "ER 24/7", "24/7 Classic 90s ER Medical Drama • County General Full Episodes", "Drama", 0xFF00B0FF, RetroChannelKind.YOUTUBE, clips = erTvClips))
        add(RetroChannel("retro_gilligans_island", 70, "GILLN", "Gilligan's Island", "A Three-Hour Tour • Gilligan, The Skipper, Ginger & Mary Ann", "Classic TV", 0xFFFFB300, RetroChannelKind.YOUTUBE, clips = gilligansIslandClips))
        add(RetroChannel("retro_i_dream_jeannie", 72, "JEANN", "I Dream of Jeannie", "Barbara Eden & Larry Hagman • Full Episodes & Classic Magic", "Classic TV", 0xFFEC407A, RetroChannelKind.YOUTUBE, clips = iDreamOfJeannieClips))
        add(RetroChannel("retro_mtv", 87, "MTV90", "MTV & VH1 80s/90s", "Original Broadcast Music Video Blocks", "Music TV", 0xFFD81B60, RetroChannelKind.YOUTUBE, clips = mtvMusicClips))
        // Experimental Autonomous & Comparative Cable Stations (CH 93–94 — verified vacant!)
        add(RetroChannel("retro_channel_zero", 93, "ZERO", "CHANNEL ZERO", "Tomorrow this channel may be something else • Autonomous Daily Mini-Network", "Experimental", 0xFF38BDF8, RetroChannelKind.YOUTUBE, clips = buildChannelZeroClips(), overlayMode = RetroStationOverlayMode.CHANNEL_ZERO))
        add(RetroChannel("retro_other_channel", 94, "OTHER", "THE OTHER CHANNEL", "What were you missing? • Era-Inspired Competing TV Comparison Grid", "Experimental", 0xFFF59E0B, RetroChannelKind.YOUTUBE, clips = buildOtherChannelClips(), overlayMode = RetroStationOverlayMode.THE_OTHER_CHANNEL))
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
