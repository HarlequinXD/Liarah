package com.harlequinxd.liarah.world

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Small deterministic RNG (SplitMix64) so the world is identical on every device and every launch. */
class Rng(seed: Long) {
    private var s = seed
    fun nextLong(): Long {
        s += -0x61c8864680b583ebL
        var z = s
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }
    fun nextInt(n: Int): Int = ((nextLong() ushr 1) % n).toInt()
    fun nextFloat(): Float = ((nextLong() ushr 40).toFloat() / (1L shl 24).toFloat())
    fun <T> pick(list: List<T>): T = list[nextInt(list.size)]
    fun chance(p: Float) = nextFloat() < p
    fun range(a: Int, b: Int) = a + nextInt(b - a + 1)

    companion object {
        fun mix(vararg parts: Any): Long {
            var h = 1125899906842597L
            for (p in parts) for (c in p.toString()) h = 31 * h + c.code
            return h
        }
    }
}

data class Place(
    val id: Int,
    val name: String,
    val type: String,
    val district: String,
    val x: Int,
    val y: Int,
    val open: Int,  // hour 0..24
    val close: Int, // hour 0..24 (24 = midnight); open==close means always open
    val parent: Int = -1, // e.g. shops inside the mall
    val blurb: String = "",
) {
    fun isOpen(hour: Int): Boolean = open == close || (if (close > open) hour in open until close else hour >= open || hour < close)
}

data class Article(val site: String, val category: String, val title: String, val body: String, val fact: String)
data class Show(val title: String, val channel: String, val genre: String, val blurb: String, val minutes: Int)

object WorldGen {

    const val HOME_ID = 0
    const val WORK_ID = 1

    private val hours = mapOf(
        "cafe" to (7 to 19), "bakery" to (6 to 16), "restaurant" to (11 to 22), "teahouse" to (9 to 20), "teashop" to (10 to 21),
        "icecream" to (11 to 21), "sweets" to (10 to 19), "grocery" to (7 to 22), "market" to (7 to 15), "mall" to (9 to 21),
        "mallfood" to (10 to 21), "zoo" to (9 to 18), "aquarium" to (9 to 18), "museum" to (10 to 17), "gallery" to (10 to 18),
        "library" to (9 to 20), "cinema" to (10 to 24), "arcade" to (10 to 23), "theater" to (17 to 23), "spa" to (9 to 22),
        "temple" to (6 to 21), "observatory" to (18 to 24), "workshop" to (9 to 17), "florist" to (8 to 18),
    )
    private val alwaysOpen = setOf("park", "garden", "viewpoint", "walk", "plaza", "landmark", "beach", "trail", "spot", "home")

    private fun hoursFor(type: String): Pair<Int, Int> = when {
        type in alwaysOpen -> 0 to 0
        Lore.shopTypes.any { it.type == type } -> 10 to 19
        else -> hours[type] ?: (9 to 18)
    }

    private val spotPatterns = listOf(
        "Mossy Bench on %s Lane", "%s Steps Lookout", "Little Shrine of the %s Moon", "Busker Corner by %s Street", "The %s Mural Alley",
        "%s Wishing Well", "Lantern Arch on %s Row", "Quiet Courtyard of %s House", "%s Canal Steps", "Swing under the %s Tree",
        "%s Clocktower Square", "Fountain of the %s Heron",
    )

    /** District flavour: extra weight for some place types. */
    private val districtBias = mapOf(
        "willowmere" to listOf("cafe", "bakery", "grocery", "plants", "spot", "park", "walk", "bookshop"),
        "lantern" to listOf("gallery", "museum", "curio", "candles", "spot", "teahouse", "jewelry", "bookshop"),
        "moonpetal" to listOf("market", "plants", "bakery", "sweets", "crafts", "spot", "florist"),
        "starfall" to listOf("boutique", "cosmetics", "arcade", "icecream", "teashop", "shoes", "music"),
        "glimmerbrook" to listOf("park", "garden", "spot", "icecream", "petshop", "walk"),
        "harbor" to listOf("beach", "market", "restaurant", "spot", "viewpoint", "curio"),
        "cloudspire" to listOf("library", "gallery", "jewelry", "teahouse", "viewpoint", "boutique"),
        "copperkettle" to listOf("restaurant", "cafe", "bakery", "teashop", "icecream", "sweets", "teahouse"),
        "thistledown" to listOf("park", "grocery", "library", "petshop", "crafts", "cafe", "garden"),
        "emberforge" to listOf("workshop", "gallery", "candles", "curio", "music", "cafe"),
        "mistwood" to listOf("trail", "spot", "viewpoint", "spa", "restaurant", "garden"),
        "rosevault" to listOf("garden", "theater", "spa", "spot", "jewelry", "cafe", "candles"),
    )
    private val genericTypes = listOf(
        "cafe", "bakery", "restaurant", "teashop", "grocery", "park", "spot", "bookshop", "boutique", "plants", "sweets", "stationery",
        "crafts", "curio", "candles", "music", "toys", "cosmetics", "shoes", "icecream",
    )

    val places: List<Place> by lazy { generate() }
    val byId: Map<Int, Place> by lazy { places.associateBy { it.id } }

    private fun generate(): List<Place> {
        val rng = Rng(1047L)
        val out = mutableListOf<Place>()
        val used = HashSet<String>()
        var id = 0
        fun add(name: String, type: String, d: Lore.District, parent: Int = -1, blurb: String = "", near: Int = 420): Int {
            val a = rng.nextFloat() * 6.283f
            val r = sqrt(rng.nextFloat()) * near
            val (o, c) = hoursFor(type)
            val p = Place(id, name, type, d.id, d.x + (cos(a) * r).toInt(), d.y + (sin(a) * r).toInt(), o, c, parent, blurb)
            out += p; used += name.lowercase(); return id++
        }
        fun uniqueName(make: () -> String): String {
            repeat(40) { val n = make(); if (n.lowercase() !in used) return n }
            var n = make(); var k = 2
            while (n.lowercase() in used) n = make() + " " + (k++)
            return n
        }

        val willow = Lore.districts.first { it.id == "willowmere" }
        val moon = Lore.districts.first { it.id == "moonpetal" }
        add("Liarah's flat (14 Lilypad Lane)", "home", willow, blurb = "a cosy one-bedroom flat with a little balcony over the canal", near = 0)
        // workplace is the Moonpetal Florals landmark (id 1)
        add("Moonpetal Florals", "florist", moon, blurb = "the flower shop where Liarah works", near = 60)

        for (d in Lore.districts) {
            for ((name, type) in d.landmarks) {
                if (name.lowercase() in used) continue
                val pid = add(name, type, d, blurb = "a well-known landmark of ${d.name}", near = 300)
                if (type == "mall") buildMall(pid, d, ::add, ::uniqueName, rng)
            }
            val bias = districtBias[d.id] ?: emptyList()
            val target = 88
            while (out.count { it.district == d.id } < target) {
                val type = if (rng.chance(0.55f) && bias.isNotEmpty()) rng.pick(bias) else rng.pick(genericTypes)
                val name = uniqueName { placeName(type, rng) }
                add(name, type, d, blurb = blurbFor(type, d, rng))
            }
        }
        return out
    }

    private fun buildMall(
        mallId: Int, d: Lore.District,
        add: (String, String, Lore.District, Int, String, Int) -> Int,
        uniqueName: (() -> String) -> String, rng: Rng,
    ) {
        val shopTypes = Lore.shopTypes.map { it.type } + listOf("teashop", "icecream", "sweets", "bookshop", "boutique", "cosmetics", "toys")
        repeat(52) {
            val t = rng.pick(shopTypes)
            add(uniqueName { placeName(t, rng) }, t, d, mallId, "a shop inside the Starfall Arcade Mall", 80)
        }
        val stalls = listOf("Dumpling Bar", "Noodle Stall", "Crêpe Cart", "Pearl Tea Kiosk", "Flatbread Oven", "Salad Garden", "Sweet Corner", "Ice Cream Cloud")
        stalls.forEach { s -> add(uniqueName { "${rng.pick(Lore.nameAdjectives)} $s" }, "mallfood", d, mallId, "a food-court stall at the Starfall Arcade Mall", 60) }
    }

    private fun placeName(type: String, rng: Rng): String {
        val adj = rng.pick(Lore.nameAdjectives)
        val noun = rng.pick(Lore.nameNouns)
        val owner = rng.pick(Lore.ownerNames)
        fun style(word: String) = when (rng.nextInt(3)) {
            0 -> "$adj${noun.lowercase()} $word"
            1 -> "$owner's $word"
            else -> "The $adj $noun $word"
        }
        val shop = Lore.shopTypes.firstOrNull { it.type == type }
        return when {
            shop != null -> style(rng.pick(shop.nameWords))
            type == "cafe" -> style(rng.pick(Lore.cafeWords))
            type == "bakery" -> style(rng.pick(Lore.bakeryWords))
            type == "restaurant" -> style(rng.pick(Lore.restaurantWords))
            type == "teashop" -> style(rng.pick(listOf("Pearl Tea", "Tea Bar", "Bubble Tea")))
            type == "teahouse" -> style("Teahouse")
            type == "icecream" -> style(rng.pick(listOf("Creamery", "Ice Cream Parlour", "Gelato")))
            type == "sweets" -> style(rng.pick(listOf("Sweet Shop", "Confectionery", "Candy Jar")))
            type == "grocery" -> style(rng.pick(listOf("Grocer", "Market", "Pantry")))
            type == "market" -> "$adj ${rng.pick(listOf("Fruit Stall", "Flower Stall", "Street Food Stall", "Fish Stall", "Spice Stall", "Bread Stall"))}"
            type == "park" -> "$adj$noun ${rng.pick(listOf("Park", "Green", "Gardens", "Meadow"))}".replace(noun, noun.lowercase())
            type == "garden" -> "The $adj ${rng.pick(listOf("Rose Garden", "Herb Garden", "Moon Garden", "Butterfly Garden"))}"
            type == "spot" -> rng.pick(spotPatterns).format(adj)
            type == "walk" -> "$adj ${rng.pick(listOf("Canal Walk", "Riverside Path", "Promenade"))}"
            type == "viewpoint" -> "$adj ${rng.pick(listOf("Hill Lookout", "Rooftop Terrace", "Bridge View"))}"
            type == "trail" -> "$adj ${rng.pick(listOf("Trail", "Fern Path", "Forest Loop"))}"
            type == "library" -> "$adj ${rng.pick(listOf("Reading Room", "Library Branch"))}"
            type == "gallery" -> style(rng.pick(listOf("Gallery", "Art House", "Studio")))
            type == "workshop" -> style(rng.pick(listOf("Glassworks", "Pottery", "Workshop", "Forge")))
            type == "spa" -> style(rng.pick(listOf("Bathhouse", "Spa", "Springs")))
            type == "theater" -> "The $adj ${rng.pick(listOf("Playhouse", "Theatre", "Music Hall"))}"
            type == "beach" -> "$adj ${rng.pick(listOf("Cove", "Sands", "Tidepools"))}"
            else -> style(type.replaceFirstChar { it.uppercase() })
        }
    }

    val typeLabels = mapOf(
        "cafe" to "café", "bakery" to "bakery", "restaurant" to "restaurant", "teahouse" to "teahouse", "teashop" to "pearl tea bar",
        "icecream" to "ice cream parlour", "sweets" to "sweet shop", "grocery" to "grocer", "market" to "market stall", "mall" to "shopping mall",
        "mallfood" to "food-court stall", "zoo" to "menagerie", "aquarium" to "aquarium", "museum" to "museum", "gallery" to "art gallery",
        "library" to "library", "cinema" to "cinema", "arcade" to "games arcade", "theater" to "theatre", "spa" to "bathhouse",
        "temple" to "temple", "observatory" to "observatory", "workshop" to "workshop", "florist" to "flower shop", "park" to "park",
        "garden" to "garden", "viewpoint" to "lookout", "walk" to "scenic walk", "plaza" to "plaza", "landmark" to "landmark",
        "beach" to "beach", "trail" to "forest trail", "spot" to "hidden spot", "boutique" to "clothing boutique", "cosmetics" to "beauty shop",
        "bookshop" to "bookshop", "toys" to "toy shop", "music" to "music shop", "stationery" to "stationery shop", "candles" to "candle shop",
        "plants" to "plant nursery", "jewelry" to "jeweller", "shoes" to "shoe shop", "petshop" to "pet shop", "curio" to "curio shop",
        "crafts" to "craft store", "home" to "home",
    )
    fun label(type: String) = typeLabels[type] ?: type

    private fun blurbFor(type: String, d: Lore.District, rng: Rng): String {
        val bits = mapOf(
            "cafe" to listOf("with mismatched teacups and window seats", "with a cat asleep on the counter", "full of fairy lights and the smell of cinnamon"),
            "bakery" to listOf("with trays of warm buns in the window", "with a bell that jingles when the door opens", "with flour-dusted wooden shelves"),
            "restaurant" to listOf("with steaming pots and paper lanterns", "with red booths and a busy kitchen", "with a tiny candlelit terrace"),
            "park" to listOf("with old trees and a duck pond", "where dandelion hares hop in the grass", "with benches under blossoms"),
            "spot" to listOf("that only locals know", "perfect for people-watching", "that's peaceful at any hour"),
            "garden" to listOf("buzzing with bumbleowls", "with winding paths and hidden benches"),
        )
        val extra = bits[type]?.let { " " + rng.pick(it) } ?: ""
        val adj = rng.pick(listOf("cosy", "little", "charming", "pretty", "busy", "quaint", "lovely"))
        return "a $adj ${label(type)}$extra in ${d.name}"
    }

    // ------------------------------------------------------------------ helpers

    fun distance(a: Place, b: Place): Int {
        val dx = (a.x - b.x).toDouble(); val dy = (a.y - b.y).toDouble()
        return sqrt(dx * dx + dy * dy).toInt()
    }

    /** Travel: walking under ~1.4 km, otherwise sky-tram (faster, costs 2 lumes). */
    fun travel(a: Place, b: Place): Triple<Int, Boolean, Int> {
        val d = distance(a, b)
        return if (d <= 1400) Triple((d / 75).coerceAtLeast(3), false, 0)
        else Triple(10 + d / 400, true, 2)
    }

    fun districtName(id: String) = Lore.districts.firstOrNull { it.id == id }?.name ?: id

    fun creaturesAt(place: Place): List<Lore.Creature> {
        val habitats = when (place.type) {
            "zoo" -> setOf("zoo", "aviary")
            "aquarium" -> setOf("aquarium")
            "beach" -> setOf("harbor", "sky")
            "park", "walk", "spot" -> setOf("park")
            "garden" -> setOf("garden", "park")
            "trail" -> setOf("wild")
            "viewpoint", "observatory" -> setOf("sky", "wild")
            else -> emptySet()
        }
        return Lore.creatures.filter { it.habitat in habitats || (place.district == "harbor" && it.habitat == "harbor" && place.type in setOf("viewpoint", "market", "spot")) }
    }

    // ------------------------------------------------------------------ media generators

    /** Fills {placeholders}; the n-th use of a placeholder gets the same value across calls sharing [memo]. */
    private fun fill(t: String, r: Rng, memo: MutableMap<String, MutableList<String>> = HashMap()): String {
        var s = t
        val subs = mapOf(
            "{creature}" to { r.pick(Lore.creatures).name },
            "{district}" to { r.pick(Lore.districts).name },
            "{place}" to { r.pick(places.filter { it.type !in setOf("home", "spot") }).name },
            "{eatery}" to { r.pick(places.filter { it.type in setOf("cafe", "restaurant", "bakery", "teahouse", "mallfood") }).name },
            "{celeb}" to { r.pick(Lore.celebrities) },
            "{team}" to { r.pick(Lore.skyballTeams) },
            "{team2}" to { r.pick(Lore.skyballTeams) },
            "{song}" to { r.pick(Lore.songs) },
            "{food}" to { r.pick(Lore.foods.dropLast(2)).name },
            "{recipe}" to { r.pick(Lore.homeRecipes).first },
            "{num}" to { (r.range(2, 98)).toString() },
            "{owner}" to { r.pick(Lore.ownerNames) },
            "{adj}" to { r.pick(Lore.nameAdjectives) },
            "{noun}" to { r.pick(Lore.nameNouns) },
            "{year}" to { r.range(40, 1040).toString() },
        )
        for ((k, v) in subs) {
            var n = 0
            while (s.contains(k)) {
                val vals = memo.getOrPut(k) { mutableListOf() }
                if (n >= vals.size) vals += v()
                s = s.replaceFirst(k, vals[n]); n++
            }
        }
        return s
    }

    private val articleTemplates: Map<String, List<Pair<String, String>>> = mapOf(
        "news" to listOf(
            "Lantern-lilies bloom early along {district} canals" to "Lantern-lilies bloomed early in {district} this year because of the warm sea winds.",
            "{place} to host a midnight lantern festival" to "{place} is hosting a midnight lantern festival this month.",
            "City council approves new sky-tram stop near {place}" to "A new sky-tram stop is being built near {place}.",
            "Rescued {creature} returns home to Glimmerbrook" to "A rescued {creature} was released back home at Glimmerbrook.",
            "Record crowds at Moonpetal Market's dawn song" to "Over {num} hundred people gathered to hear the flowers hum at dawn in Moonpetal Market.",
        ),
        "weather" to listOf(
            "Soft rain expected over Silverglass Bay" to "Rain in Lumenvale usually rolls in from Silverglass Bay in the afternoon.",
            "Both moons full this week — perfect for stargazing" to "When silver Selis and rosy Mirra are both full, the nights are bright enough to read by.",
            "Sea mist to roll into Mistwood Edge" to "Morning mist in Mistwood Edge comes from the warm hot springs meeting cold air.",
        ),
        "skyball" to listOf(
            "{team} edge past {team2} in a thrilling final minute" to "The {team} won a thrilling skyball match against the {team2}.",
            "{celeb} predicts a Lantern Cup upset" to "{celeb} predicted a surprise winner for this season's Lantern Cup.",
            "Skyball explained: why players ride kite rays" to "Skyball players ride trained kite rays and score by passing a glowing ball through floating hoops.",
        ),
        "recipes" to listOf(
            "Five-minute {recipe} for busy evenings" to "You can make a quick {recipe} with just a few pantry ingredients.",
            "The secret to a perfect {food}" to "The secret to a great {food} is patience and fresh ingredients from Moonpetal Market.",
            "Mama Juniper Quill's cosy rainy-day menu" to "Chef Mama Juniper Quill says rainy days call for soup, cocoa and a good book.",
        ),
        "fashion" to listOf(
            "Pastel knits are this season's must-have" to "Pastel knitwear is the most popular fashion in Lumenvale this season.",
            "{celeb} spotted in a moon-print scarf" to "{celeb} made moon-print scarves trendy again.",
            "How to style ribbon hair clips five ways" to "Ribbon hair clips can be styled in braids, buns, half-ups, side parts or bows.",
        ),
        "gossip" to listOf(
            "Is {celeb} secretly dating {celeb}?" to "Rumours say {celeb} has been seen having dinner at {eatery}.",
            "{celeb} adopts a {creature}" to "{celeb} adopted a {creature} and posts about it every day.",
            "The Twin Moons announce a surprise reunion tour" to "Pop duo The Twin Moons are going on a reunion tour.",
        ),
        "history" to listOf(
            "What really happened on Moonfall Night?" to "On Moonfall Night in the year 118, a shard of the moon Mirra fell into the bay, making its water shimmer silver.",
            "Ilsabet Moor and the first everlight lantern" to "The glassmaker Ilsabet Moor lit the first everlight lantern, beginning the Lantern Age.",
            "Why we have weekends: the Tidebell Rebellion" to "Harbour workers rang the Tidebell for forty days in 512 to win a rest day for every worker.",
            "The Long Dusk: a century without sun" to "Before the Lantern Age came the Long Dusk, a century of grey skies.",
            "How glowstones were invented" to "Alchemist Rhea Vantor invented glowstones in 604 by storing moonlight in river pebbles.",
            "The Quiet Plague and the miracle of moonberry tea" to "Moonberry tea cured the Quiet Plague of 812, which is why people toast with it on Remembrance Day.",
        ),
        "creatures" to Lore.creatures.map { c -> "All about the ${c.name}" to "${c.name}: ${c.fact}" },
        "arcana" to listOf(
            "Why do everlight lanterns never burn out?" to "Everlight lanterns never burn out because their glass is spun with a thread of captured dawn.",
            "Scholars study the humming of moonpetal flowers" to "Moonpetal flowers hum in a key that matches the bellflower mice's morning ringing.",
            "Can skywhale song heal plants?" to "Researchers found that plants near skywhale songs grow {num} percent faster.",
        ),
        "astronomy" to listOf(
            "Silver Selis and rosy Mirra: a guide to the twin moons" to "Selis is the silver moon and Mirra is the rosy moon; they line up once every {num} days.",
            "Spot the Hummingfox constellation tonight" to "The Hummingfox constellation is easiest to see in the north after midnight.",
            "Starfall shower expected to return" to "Astronomers think the Starfall meteor shower may return within the century.",
        ),
        "travel" to listOf(
            "Hidden gems of {district}" to "{district} hides lovely spots like {place}.",
            "A day trip to the Fernsong Hot Springs" to "The Fernsong Hot Springs in Mistwood Edge are warm all year round.",
            "Riding a skywhale ferry to Cloudspire" to "Skywhale ferries were made possible when herders learned to sing to skywhales in 277.",
        ),
        "gardening" to listOf(
            "How to keep lantern-lilies glowing all winter" to "Lantern-lilies glow longest when watered with a little moonlit rainwater.",
            "Prism snails: friend or foe of your roses?" to "Prism snails eat rose petals but leave glittering trails that gardeners love.",
            "Grow humming-daisies on your balcony" to "Humming-daisies grow well on sunny balconies and hum softly at dawn.",
        ),
        "music" to listOf(
            "'{song}' tops the Melody Charts again" to "The song '{song}' is number one on the Melody Charts.",
            "{celeb} reveals the story behind '{song}'" to "{celeb} wrote '{song}' on a rainy night in {district}.",
            "Harp crab concerts return to Silverglass Beach" to "Harp crabs gather to play music on Silverglass Beach at low tide.",
        ),
        "movies" to listOf(
            "Review: '{adj} {noun}' will melt your heart" to "The film '{adj} {noun}' is a heartwarming romance set in {district}.",
            "Why 'Embers and Feathers' is still a classic" to "'Embers and Feathers' is based on the real Hummingfox Rescue of 1031.",
            "{celeb} to star in a new fantasy musical" to "{celeb} is starring in a new fantasy musical filmed at {place}.",
        ),
        "games" to listOf(
            "Top ten cosy games for rainy days" to "Cosy games about farming and decorating are the most popular games on rainy days.",
            "Lumen Games announces 'Skyball Legends 4'" to "'Skyball Legends 4' will let players ride a {creature}.",
        ),
        "pets" to listOf(
            "Can you keep a bellflower mouse at home?" to "Bellflower mice can be kept as pets but they ring at sunrise every day.",
            "Tips for brushing a cloud lynx" to "Cloud lynxes love being brushed with soft goose-feather brushes.",
        ),
        "crafts" to listOf(
            "Crochet your own puffmoss lamb plush" to "A puffmoss lamb plush can be crocheted in an afternoon with green yarn.",
            "Pressed flower bookmarks with moonpetals" to "Moonpetal flowers keep a faint glow even after being pressed.",
        ),
        "finance" to listOf(
            "Lume holds steady as harbour trade grows" to "The lume is the currency of the Free Coast of Merivane.",
            "Saving tips: the jar method" to "Many Lumenvalers save coins in a jar for each month of the year.",
        ),
        "health" to listOf(
            "Why a warm bath helps you sleep" to "A warm bath an hour before bed helps the body fall asleep faster.",
            "Drink more water, say Wellspring healers" to "Healers recommend about eight glasses of water a day.",
        ),
        "poetry" to listOf(
            "Poem of the day: 'Lanterns on the Canal'" to "Today's poem described lanterns floating on the canal like little lost stars.",
            "Poem: 'The Moth Who Loved the Moon'" to "A popular poem tells of a velvet moonmoth that flew towards the moon every night.",
        ),
        "advice" to listOf(
            "Dear Aunt Marigold: how do I tell my friend I like them?" to "Aunt Marigold advises being honest and gentle when telling someone you like them.",
            "Dear Aunt Marigold: I feel lonely in a big city" to "Aunt Marigold suggests joining a club or visiting the same café often to make friends.",
        ),
        "deals" to listOf(
            "Half-price pearl tea at the Starfall Arcade Mall today" to "Pearl tea is half price at the Starfall Arcade Mall food court today.",
            "Spring sale at {place}" to "{place} is having a spring sale.",
        ),
        "gadgets" to listOf(
            "The new glowstone slate is thinner than ever" to "The newest glowstone slates can store a whole library of books.",
            "Do enchanted kettles really boil faster?" to "Enchanted kettles boil water in about half the time.",
        ),
        "myths" to listOf(
            "The legend of the sleeping skywhale under the bay" to "Legend says a giant skywhale sleeps beneath Silverglass Bay and will wake when the moons kiss.",
            "Do crystal stags grant wishes?" to "Folklore says touching a crystal stag's antler grants one small wish.",
        ),
        "comics" to listOf(
            "New chapter of 'Pip & the Pebble Golem'" to "The comic 'Pip & the Pebble Golem' is about a girl and her stone friend.",
            "Inkwing Comics' funniest strip of the week" to "This week's funniest comic was about a kettle drake that refused to get off a sofa.",
        ),
        "jobs" to listOf(
            "Glimmerbrook Menagerie hiring creature keepers" to "The Glimmerbrook Menagerie is hiring creature keepers.",
            "Florists in demand for the Lantern Festival" to "Florists are extra busy before the Lantern Festival.",
        ),
        "homes" to listOf(
            "Ten ways to make a small flat feel cosy" to "Fairy lights, plants and soft blankets make small flats feel cosy.",
            "Canal-side living in Willowmere" to "Willowmere's canals were restored in 1044 and planted with lantern-lilies.",
        ),
        "science" to listOf(
            "Why does the bay shimmer silver?" to "Silverglass Bay shimmers because of moon-dust from the shard that fell on Moonfall Night.",
            "How do sky-trams float?" to "Sky-trams run on cables of glowing lunar silk.",
        ),
        "food-reviews" to listOf(
            "We tried every dish at {eatery}" to "Reviewers loved the {food} at {eatery}.",
            "Best {food} in Lumenvale, ranked" to "Critics say the best {food} in the city is in {district}.",
        ),
        "language" to listOf(
            "Word of the day: 'glimmerlight'" to "'Glimmerlight' is the old Merivan word for the light just before dawn.",
            "Word of the day: 'tidewish'" to "A 'tidewish' is a wish made while a wave washes over your feet.",
            "Word of the day: 'lanternheart'" to "'Lanternheart' means someone who stays warm and kind no matter what.",
        ),
    )

    fun article(seed: Long, preferCategory: String? = null): Article {
        val r = Rng(seed)
        val (cat, site) = if (preferCategory != null) Lore.websiteCategories.first { it.first == preferCategory } else r.pick(Lore.websiteCategories)
        val (t, f) = r.pick(articleTemplates[cat] ?: articleTemplates.getValue("news"))
        val memo = HashMap<String, MutableList<String>>() // same names in title and fact
        val r2 = Rng(seed xor 0x5bd1e995L)
        val title = fill(t, r2, memo)
        val fact = fill(f, r2, memo)
        return Article(site, cat, title, fact, fact)
    }

    private val genres = listOf(
        "romance" to listOf("A shy lantern-maker falls for a travelling musician in {district}.", "Two rival florists fall in love during the Lantern Festival."),
        "fantasy adventure" to listOf("A young lamplighter rides a skywhale to find the lost third moon.", "A {creature} and a runaway princess cross the Mistwood."),
        "mystery" to listOf("A detective with an inkwing raven investigates a stolen everlight lantern.", "Who emptied the jar of captured starlight at {place}?"),
        "comedy" to listOf("A kettle drake opens a café and nothing goes right.", "Three roommates in Copperkettle Row try to win a baking contest."),
        "musical" to listOf("A singing harp crab dreams of performing at the Rosevault Opera House.", "Lumenvale bursts into song when the moons align."),
        "documentary" to listOf("Inside the Glimmerbrook Menagerie: a year with the {creature}s.", "Secrets of Silverglass Bay, from bubble seals to jellyblooms."),
        "animated" to listOf("A tiny bellflower mouse wants to ring the biggest bell in the city.", "Puffmoss lambs go on a cloud adventure."),
        "drama" to listOf("A fisherman's daughter restores her grandmother's lighthouse.", "A family bakery in {district} fights to stay open."),
        "horror" to listOf("Something whispers in the fog of Mistwood Edge.", "The haunted lantern of the Old Lantern Quarter."),
        "cooking show" to listOf("Mama Juniper Quill cooks {recipe} live.", "Bakers race to make the best {food}."),
        "baking contest" to listOf("Episode {num}: the twin-moon macaron challenge.", "Showstopper round: a cake shaped like a skywhale."),
    )

    fun show(seed: Long, movie: Boolean): Show {
        val r = Rng(seed)
        val (genre, plots) = r.pick(genres)
        val titlePatterns = listOf("{adj} {noun}", "The {adj} {noun}", "{noun} of the Twin Moons", "Letters from {district}", "Under the {adj} Lantern", "My {creature} and Me", "{adj} Hearts")
        val title = fill(r.pick(titlePatterns), r)
        val blurb = fill(r.pick(plots), r)
        val channel = if (movie) "Lumière Pictures" else r.pick(Lore.tvChannels)
        val minutes = if (movie) r.range(95, 130) else r.range(25, 50)
        return Show(title + if (!movie && r.chance(0.6f)) " (S${r.range(1, 4)} E${r.range(1, 12)})" else "", channel, genre, blurb, minutes)
    }

    fun feedPost(seed: Long): String {
        val r = Rng(seed)
        val people = listOf("Pip Tansley", "Mrs. Hollis Fennimore", "your neighbour Odette", "Clementine from the bakery", "Theo from the library") + Lore.celebrities
        val posts = listOf(
            "posted a photo of a {creature} at {place}", "shared a recipe for {recipe}", "is listening to '{song}' on repeat",
            "posted a sunset over Silverglass Bay", "says the {food} at {eatery} is the best in the city", "is at the {team} game!",
            "posted a mirror selfie in a moon-print scarf", "shared a video of bubble seals blowing bubbles", "went to see a movie at Lumière Grand Cinema",
            "posted pressed moonpetal flowers", "asked everyone for cosy book recommendations", "shared a cute meme about kettle drakes",
        )
        return r.pick(people) + " " + fill(r.pick(posts), r)
    }

    /** Liarah's taste in shows: positive = enjoys. */
    fun showAffinity(genre: String): Int = when (genre) {
        "romance", "musical", "documentary", "animated", "baking contest" -> 8
        "fantasy adventure", "comedy", "cooking show" -> 5
        "mystery", "drama" -> 2
        "horror" -> -10
        else -> 0
    }
}
