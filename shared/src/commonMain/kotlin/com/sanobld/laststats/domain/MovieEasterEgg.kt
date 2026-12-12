package com.sanobld.laststats.domain

/**
 * Easter egg: tracks from the Cars, How to Train Your Dragon and WALL-E films show an emoji
 * instead of the arrow on the back button.
 */
object MovieEasterEgg {
    const val CARS = "🏎️"
    const val DRAGON = "🐉"
    const val WALLE = "🤖"

    private val brackets = Regex("""\(.*?\)|\[.*?\]""")
    private val notAlnum = Regex("[^a-z0-9]")
    private val accentE = Regex("[éèê]")

    /** Title: no bracket text, lower case, letters and digits only. */
    private fun normTitle(s: String): String =
        s.lowercase().replace(brackets, " ").replace("œ", "oe").replace(notAlnum, "")

    /** Artist or album: lower case, letters and digits only. */
    private fun normArtist(s: String): String = s.lowercase().replace(accentE, "e").replace(notAlnum, "")

    // Normalised title to artists (normalised parts). An empty list matches any artist.
    private val cars: Map<String, List<String>> = mapOf(
        // Cars (2006)
        "realgone" to listOf("sherylcrow"), "route66" to listOf("chuckberry", "johnmayer"),
        "lifeisahighway" to listOf("rascalflatts"), "behindtheclouds" to listOf("bradpaisley"),
        "ourtown" to listOf("jamestaylor", "randynewman"), "shboom" to listOf("thechords"),
        "findyourself" to listOf("bradpaisley"), "myheartwouldknow" to listOf("hankwilliams"),
        "openingrace" to listOf("randynewman"), "mcqueenslost" to listOf("randynewman"),
        "bessie" to listOf("randynewman"), "dirtisdifferent" to listOf("randynewman"),
        "newroad" to listOf("randynewman"), "tractortipping" to listOf("randynewman"),
        "mcqueenandsally" to listOf("randynewman"), "prerace pageantry" to listOf("randynewman"),
        "preracepageantry" to listOf("randynewman"),
        "thepistoncup" to listOf("randynewman"), "thebigrace" to listOf("randynewman"),
        // Cars 2
        "youmightthink" to listOf("weezer"), "collisionofworlds" to listOf("robbiewilliams", "bradpaisley"),
        "moncoeurfaitvroum" to listOf("benabar", "bénabar"), "nobodysfool" to listOf("bradpaisley"),
        "polyrhythm" to listOf("perfume"), "turbotransmission" to listOf("giacchino"),
        "itsfinnmcmissile" to listOf("giacchino"), "towkyotakeout" to listOf("giacchino"),
        "tarmacthemagnificent" to listOf("giacchino"), "portocorsa" to listOf("giacchino"),
        "thelemonpledge" to listOf("giacchino"), "materthewaiter" to listOf("giacchino"),
        "materofdisguise" to listOf("giacchino"), "matersthebomb" to listOf("giacchino"),
        "blunderandlightning" to listOf("giacchino"), "axlerodexposed" to listOf("giacchino"),
        "theturbomater" to listOf("giacchino"), "radiatorreunion" to listOf("giacchino"),
        "crankinguptheheat" to listOf("giacchino"),
        // Cars 3
        "runthatrace" to listOf("danauerbach"), "ride" to listOf("zzward"),
        "kingshighway" to listOf("jamesbay"), "glorydays" to listOf("andraday"),
        "drivemycar" to listOf("jorgeblanco"), "freewayoflove" to listOf("leadelaria"),
        "truckaroo" to listOf("bradpaisley"), "thunderhollowbreakdown" to listOf("bradpaisley"),
        "ifthistrackcouldtalk" to listOf("randynewman"),
    )

    private val dragon: Map<String, List<String>> = mapOf(
        "sticksandstones" to listOf("jonsi"), "togetherfromafar" to listOf("jonsi", "powell"),
        "wherenoonegoes" to listOf("jonsi"), "togetherwemaptheworld" to listOf("powell", "jonsi"),
        "dragonracing" to listOf("powell"), "valkasdragonsanctuary" to listOf("powell"),
        "thehiddenworld" to listOf("powell", "jonsi"), "testdrive" to listOf("powell"),
        "romanticflight" to listOf("powell"), "forbiddenfriendship" to listOf("powell"),
        "thisisberk" to listOf("powell"), "dragontraining" to listOf("powell"),
        "dragonbattle" to listOf("powell"), "thedowneddragon" to listOf("powell"),
        "thedragonbook" to listOf("powell"), "dragonsden" to listOf("powell"),
    )

    private val walle: Map<String, List<String>> = mapOf(
        "downtoearth" to listOf("petergabriel"), "definedancing" to listOf("thomasnewman"),
        "thespaceship" to listOf("thomasnewman"), "directive" to listOf("thomasnewman"),
        "putonyoursundayclothes" to listOf("michaelcrawford", "pearlbailey"),
        "itonlytakesamoment" to listOf("michaelcrawford", "pearlbailey"),
    )

    private fun hit(map: Map<String, List<String>>, title: String, artist: String): Boolean {
        val who = map[title] ?: return false
        return who.isEmpty() || who.any { artist.contains(it) }
    }

    /**
     * The emoji of a track that belongs to a Cars, Dragon or WALL-E film, or null.
     * [album] is optional but makes the detection more reliable (and catches songs shared with other albums).
     */
    fun emojiFor(title: String, artist: String, album: String = ""): String? {
        val t = normTitle(title)
        val ar = normArtist(artist)
        // Album keeps its bracket text: "(Original Motion Picture Soundtrack)" is what tells a soundtrack.
        val al = normArtist(album.replace("œ", "oe"))

        val soundtrack = al.contains("soundtrack") || al.contains("motionpicture") ||
            al.contains("score") || al.contains("ost") || al.contains("musicfrom")
        if (al.startsWith("cars") && soundtrack) return CARS
        if (al.contains("howtotrainyourdragon")) return DRAGON
        if (al.startsWith("walle")) return WALLE

        if (hit(cars, t, ar)) return CARS
        if (hit(dragon, t, ar)) return DRAGON
        if (hit(walle, t, ar)) return WALLE
        return null
    }
}

/** Same as [MovieEasterEgg.emojiFor], for call sites that read better as a function. */
fun movieEasterEgg(title: String, artist: String, album: String = ""): String? =
    MovieEasterEgg.emojiFor(title, artist, album)
