package com.harlequinxd.liarah.world

/**
 * The world of Aethoria and Liarah's home city, Lumenvale.
 * Everything here is original lore. Pure Kotlin (no Android) so it can be tested anywhere.
 */
object Lore {

    const val WORLD = "Aethoria"
    const val CITY = "Lumenvale"
    const val NATION = "the Free Coast of Merivane"
    const val CURRENCY = "lumes"
    const val CURRENCY_SHORT = "L"
    const val NETWORK = "the Wyrdnet"
    const val SOCIAL_APP = "Glimmergram"
    const val YEAR_OFFSET = -979 // real 2026 -> Lantern Age 1047

    fun lanternYear(realYear: Int) = realYear + YEAR_OFFSET

    /** Short world primer that goes into Liarah's system prompt. */
    val primer = """
        You live in $CITY, a lantern-lit seaside city on Silverglass Bay in $NATION, in the world of $WORLD. It is the Lantern Age; two moons (silver Selis and rosy Mirra) light the sky, glowstones light the streets and sky-trams glide between districts.
        Money is counted in $CURRENCY. Your cosy flat is at 14 Lilypad Lane in the Willowmere district, beside the canals. You work as a florist at Moonpetal Florals in Moonpetal Market, with your kind boss Mrs. Hollis Fennimore and your coworker Pip Tansley.
        Gentle magic is everyday life: lanterns that never burn out, flowers that hum at dawn, and fantastic creatures everywhere.
    """.trimIndent()

    data class HistoryEvent(val year: Int, val title: String, val text: String)

    val history = listOf(
        HistoryEvent(-312, "The Long Dusk", "Before the Lantern Age, a century of grey skies called the Long Dusk covered Aethoria after the old sun-mages vanished."),
        HistoryEvent(0, "The First Lantern", "The Lantern Age began when the glassmaker Ilsabet Moor lit the first everlight lantern on the cliffs of Silverglass Bay."),
        HistoryEvent(41, "Founding of Lumenvale", "Fisherfolk and lantern-makers founded Lumenvale around Ilsabet's lighthouse; the old Lantern Quarter still follows their crooked streets."),
        HistoryEvent(118, "The Moonfall Night", "On Moonfall Night a shard of the rosy moon Mirra fell into the sea, and the bay's water has shimmered silver ever since — giving Silverglass Bay its name."),
        HistoryEvent(203, "The Glass Accord", "Merivane's coastal cities signed the Glass Accord, promising that no lantern would ever be used as a weapon."),
        HistoryEvent(277, "Taming of the Skywhales", "Herders from Cloudspire learned to sing to drifting skywhales, starting the first sky-ferries."),
        HistoryEvent(355, "The Great Bloom", "A magical spring called the Great Bloom made flowers across Merivane hum at dawn — a song still heard every morning in Moonpetal Market."),
        HistoryEvent(431, "Founding of the Menagerie", "Naturalist Corwin Glimmerbrook opened the Glimmerbrook Menagerie to protect rare creatures injured in the Thornstorm."),
        HistoryEvent(430, "The Thornstorm", "A wild magic storm grew thorned vines across the north; it is why Merivane's farms still keep thorn-eating mossgoats."),
        HistoryEvent(512, "The Tidebell Rebellion", "Harbour workers rang the Tidebell for forty days until the city council granted every worker a rest day — the origin of the two-day weekend."),
        HistoryEvent(604, "Invention of Glowstones", "Alchemist Rhea Vantor learned to store moonlight inside river pebbles, creating the glowstones that light every home today."),
        HistoryEvent(689, "The Starfall Shower", "A meteor shower lasting a whole week left crystal fragments around the plaza now named Starfall Plaza."),
        HistoryEvent(745, "The Sky-tram Line", "The first sky-tram line opened, connecting the Lantern Quarter to Cloudspire Heights on enchanted silk cables."),
        HistoryEvent(812, "The Quiet Plague", "A sleeping sickness silenced the city for a winter until healers discovered that moonberry tea cured it; Lumenvalers still toast with moonberry on Remembrance Day."),
        HistoryEvent(880, "Birth of the Wyrdnet", "Scholars at Cloudspire Academy linked scrying mirrors into a web of messages — the Wyrdnet, which everyone now browses on glass slates and phones."),
        HistoryEvent(934, "The First Skyball League", "The Skyball League was founded; the Lumenvale Herons won the very first Lantern Cup."),
        HistoryEvent(967, "Starfall Arcade Mall Opens", "The Starfall Arcade Mall opened, built around the largest fallen star crystal ever found."),
        HistoryEvent(1002, "The Millennium Lanterns", "For the thousandth year, every citizen released a paper lantern into the night; the sky was said to glow for three nights."),
        HistoryEvent(1031, "The Hummingfox Rescue", "Volunteers rescued two hundred hummingfoxes from the Mistwood wildfire; the event inspired the hit film 'Embers and Feathers'."),
        HistoryEvent(1044, "The Canal Restoration", "Willowmere's old canals were restored and re-planted with lantern-lilies, making it one of the city's prettiest districts."),
    )

    data class District(
        val id: String,
        val name: String,
        val vibe: String,
        val x: Int, // map position in metres from the harbour
        val y: Int,
        val landmarks: List<Pair<String, String>>, // name -> place type
    )

    val districts = listOf(
        District("willowmere", "Willowmere", "quiet canals, willow trees and lantern-lilies", 1200, 1500, listOf(
            "Lantern-Lily Canal Walk" to "walk", "Willowmere Footbridge" to "viewpoint", "Old Willow Park" to "park", "Willowmere Corner Grocer" to "grocery", "The Sleepy Heron Café" to "cafe")),
        District("lantern", "Old Lantern Quarter", "cobblestones, historic lanterns and crooked old streets", 600, 900, listOf(
            "Ilsabet's Lighthouse Museum" to "museum", "Cathedral of the Twin Moons" to "temple", "Lumenvale History Hall" to "museum", "The Lamplighter's Square" to "plaza", "Moorglass Gallery" to "gallery")),
        District("moonpetal", "Moonpetal Market", "open-air stalls, humming flowers and street music", 1500, 800, listOf(
            "Moonpetal Florals" to "florist", "Moonpetal Grand Market" to "market", "Dawnsong Flower Hall" to "garden", "The Hummingbloom Fountain" to "plaza", "Market Street Bakery" to "bakery")),
        District("starfall", "Starfall Plaza", "glittering crystal shards, crowds and neon lanterns", 2200, 1100, listOf(
            "Starfall Arcade Mall" to "mall", "Starfall Crystal Monument" to "landmark", "Lumière Grand Cinema" to "cinema", "Starfall Arcade Games" to "arcade", "Comet Plaza Fountain" to "plaza")),
        District("glimmerbrook", "Glimmerbrook", "rolling parkland, streams and the famous menagerie", 2600, 2000, listOf(
            "Glimmerbrook Menagerie" to "zoo", "Glimmerbrook Botanical Conservatory" to "garden", "Brookside Meadow" to "park", "The Feathered Aviary" to "zoo", "Glimmerbrook Aquarium of the Deep" to "aquarium")),
        District("harbor", "Silverglass Harbour", "shimmering silver water, gulls, ships and sea breezes", 200, 400, listOf(
            "Silverglass Beach" to "beach", "Harbourmaster's Pier" to "viewpoint", "The Old Tidebell Tower" to "landmark", "Silverglass Fish Market" to "market", "Seaglass Cove" to "beach")),
        District("cloudspire", "Cloudspire Heights", "elegant towers, the academy and sky views", 3000, 400, listOf(
            "Cloudspire Observatory" to "observatory", "Cloudspire Academy Library" to "library", "Skywhale Docking Spire" to "landmark", "The Cloudwalk Promenade" to "viewpoint", "Aether Science Museum" to "museum")),
        District("copperkettle", "Copperkettle Row", "steaming kitchens, cafés and the best food in the city", 1800, 1400, listOf(
            "The Copper Kettle Teahouse" to "teahouse", "Mother Dumpling's" to "restaurant", "Pearl & Petal Tea Bar" to "teashop", "Honeycomb Creamery" to "icecream", "The Saffron Lantern" to "restaurant")),
        District("thistledown", "Thistledown Commons", "friendly suburbs, gardens and the public library", 800, 2200, listOf(
            "Thistledown Public Library" to "library", "Thistledown Green" to "park", "Commons Community Garden" to "garden", "Thistledown Market Hall" to "grocery", "The Little Acorn Bookshop" to "bookshop")),
        District("emberforge", "Emberforge Ward", "glassblowers, artisans and warm workshop glow", 300, 1700, listOf(
            "Emberforge Glassworks" to "workshop", "The Ember Market" to "market", "Anvil & Ash Gallery" to "gallery", "Glassblowers' Lane" to "walk", "The Kiln Café" to "cafe")),
        District("mistwood", "Mistwood Edge", "misty forest trails, hot springs and wild creatures", 3400, 2600, listOf(
            "Mistwood Trailhead" to "trail", "Fernsong Hot Springs" to "spa", "Glowcap Hollow" to "trail", "Mistwood Lookout" to "viewpoint", "The Mossy Stump Inn" to "restaurant")),
        District("rosevault", "Rosevault Gardens", "romantic rose gardens, the opera and the theatre", 2000, 2400, listOf(
            "Rosevault Rose Labyrinth" to "garden", "The Rosevault Opera House" to "theater", "Lovers' Lantern Bridge" to "viewpoint", "The Velvet Curtain Theatre" to "theater", "Rosewater Spa" to "spa")),
    )

    /** Fantasy creatures of Aethoria, with enough detail for Liarah to describe them. */
    data class Creature(
        val id: String,
        val name: String,
        val looks: String,
        val size: String,
        val nature: String,
        val diet: String,
        val habitat: String, // zoo, aviary, aquarium, wild, harbor, park, sky
        val fact: String,
    )

    val creatures = listOf(
        Creature("hummingfox", "Hummingfox", "a fox no bigger than a teacup with iridescent green-gold fur and two pairs of translucent hummingbird wings on its shoulders; its tail ends in a puff that glows faintly orange", "teacup-sized", "curious and quick, it hovers in front of faces to sniff noses", "flower nectar and honey", "aviary", "A hummingfox's wings beat so fast they hum a single musical note, and every hummingfox hums a slightly different one."),
        Creature("lanternback", "Lanternback Tortoise", "a huge slow tortoise whose domed shell is made of amber-coloured crystal plates; at night the plates glow like stained-glass lanterns", "as big as a garden shed", "patient and gentle; children are allowed to read on its shell", "fallen fruit and moss", "zoo", "Lanternback tortoises can live for six hundred years, and their glow gets warmer as they age."),
        Creature("skywhale", "Skywhale", "an enormous whale of pale lavender hide floating through the clouds, with fins like silk sails and constellations of white freckles along its belly", "longer than three sky-trams", "serene; it sings deep songs that make windows tremble", "cloud plankton", "sky", "Skywhales sleep while floating on warm air currents above the bay and are older than the city itself."),
        Creature("puffmoss", "Puffmoss Lamb", "a round lamb whose wool is soft green moss dotted with tiny white flowers, with little black hooves and droopy leaf-shaped ears", "knee-high", "affectionate and sleepy; it rolls when happy", "sunlight and rainwater (it photosynthesises through its wool)", "zoo", "Puffmoss lambs bloom in spring and their wool smells like fresh rain."),
        Creature("glassfin", "Glassfin Koi", "a long koi with completely transparent scales so you can see its tiny glowing heart; its fins trail like ribbons of light", "arm-length", "graceful and shy", "water-lily seeds", "aquarium", "Glassfin koi change the colour of their glowing heart depending on their mood."),
        Creature("thornback", "Thornback Mossgoat", "a sturdy goat with curling bark-like horns and a back covered in harmless soft thorns; its eyes are bright amber", "pony-sized", "stubborn but friendly to anyone carrying apples", "thorned vines and brambles", "zoo", "Mossgoats were bred after the Thornstorm to eat the magic thorn-vines that still grow in the north."),
        Creature("starling", "Star-Starling", "a small black bird whose feathers are speckled with real twinkling points of light, like a piece of night sky", "palm-sized", "chatty; flocks form moving constellations at dusk", "fireflies and berries", "wild", "Murmurations of star-starlings over Silverglass Bay are said to spell out words if you watch long enough."),
        Creature("velvetmoth", "Velvet Moonmoth", "a moth as large as a dinner plate with silvery-blue velvet wings patterned with crescent moons; its antennae are fluffy feathers", "dinner-plate wingspan", "drawn to music; it dances around singers", "night-blooming lily nectar", "aviary", "Moonmoths only come out on nights when both moons are visible."),
        Creature("kettledrake", "Kettle Drake", "a tiny copper-scaled dragon the size of a cat that puffs steam from its nostrils instead of fire; its belly is warm enough to heat a teapot", "cat-sized", "lazy and cuddly, loves warm laps", "toast crusts and coal crumbs", "zoo", "Copperkettle Row is named after the kettle drakes that used to keep the old teahouses' kettles warm."),
        Creature("bubbleseal", "Bubble Seal", "a plump silver seal that blows shimmering soap-like bubbles from its whiskers; the bubbles float for minutes before popping into sea spray", "beanbag-sized", "playful show-off that loves applause", "silver sardines", "harbor", "Bubble seals compete to blow the biggest bubble, and the winner gets to nap on the warmest rock."),
        Creature("crystalstag", "Crystal Stag", "a tall white deer with antlers of clear quartz that refract sunlight into rainbows across the forest floor", "horse-sized", "proud and elusive", "frost-ferns and clover", "wild", "Seeing a crystal stag in Mistwood is considered a sign of good luck for a whole year."),
        Creature("pillowbear", "Pillow Bear", "a pastel-pink bear with fur so thick it looks like a stack of pillows, round ears and a white star on its chest", "bigger than a sofa", "sleeps eighteen hours a day and snores like a purring cat", "honey-mushrooms and blueberries", "zoo", "Pillow bears were once kept by ancient queens as living beds."),
        Creature("inkwing", "Inkwing Raven", "a raven whose feathers drip harmless ink that writes glowing letters in the air as it flies", "raven-sized", "clever; it can copy simple words", "seeds and shiny trinkets", "aviary", "Old scribes trained inkwing ravens to carry messages before the Wyrdnet existed."),
        Creature("meadowmouse", "Bellflower Mouse", "a tiny mouse wearing a natural bellflower-shaped cap of petals on its head that rings softly when it runs", "thumb-sized", "timid but musical", "seeds and dew", "park", "Bellflower mice ring together at sunrise, which is part of the dawn song in Moonpetal Market."),
        Creature("sundial", "Sundial Lizard", "a flat golden lizard whose back has a raised fin that casts a shadow telling the exact time", "hand-sized", "sunbathes all day, very punctual", "sunbeetles", "park", "People used to set their clocks by sundial lizards; they always sleep at exactly sunset."),
        Creature("cloudcat", "Cloud Lynx", "a lynx made of dense white mist with solid silver ear tufts and paws; it fades a little when it is nervous", "large-dog-sized", "aloof but secretly loves being brushed", "fog-fish caught from the clouds", "zoo", "Cloud lynxes drink only morning dew and can walk on fog banks."),
        Creature("jellybloom", "Jellybloom", "a jellyfish shaped like an upside-down rose, with petals of pink translucent jelly and trailing stems that sparkle", "rose-sized to umbrella-sized", "drifts peacefully, harmless to touch", "moonlight on the water's surface", "aquarium", "Jellyblooms gather by the thousands on the night of the Moonfall festival."),
        Creature("tidehorse", "Tidehorse", "a seahorse as large as a real horse, scaled in sea-green and coral, with a mane of floating kelp ribbons", "horse-sized", "gentle; harbour guards ride them", "kelp and sea grapes", "harbor", "Tidehorse fathers carry the eggs, just like tiny seahorses."),
        Creature("emberwisp", "Ember Wisp", "a floating spark of warm orange light with two tiny dark eyes and a tail of embers; it crackles softly", "candle-flame-sized", "mischievous; it steals warmth from teacups", "heat and candlelight", "wild", "Glassblowers in Emberforge keep ember wisps to keep furnaces burning overnight."),
        Creature("dandelionhare", "Dandelion Hare", "a hare with fur like a dandelion clock — a puff of white seeds that drift away when it hops and regrow overnight", "rabbit-sized", "skittish and quick", "clover and dandelion leaves", "park", "Making a wish on a seed from a dandelion hare is a Lumenvale tradition."),
        Creature("owlbeast", "Lantern Owl", "a round snowy owl with huge eyes that glow like twin lanterns and soft gold-tipped feathers", "cat-sized", "wise and calm, turns its head almost all the way round", "moths and mice", "aviary", "Lantern owls were the first night-guards of Lumenvale's lighthouse."),
        Creature("mirrorfrog", "Mirror Frog", "a frog with a perfectly reflective, mirror-like skin; you can see yourself in its back", "fist-sized", "vain; it croaks louder when looked at", "mosquitoes", "zoo", "Mirror frogs are hard to spot because they reflect whatever is around them."),
        Creature("rainbowsnail", "Prism Snail", "a slow snail with a spiral shell of clear crystal that splits light into rainbows; it leaves a glittering trail", "apple-sized", "peaceful", "rose petals", "garden", "Prism snail trails are collected to make sparkly ink."),
        Creature("deepangler", "Lantern Angler Whale", "a dark blue deep-sea whale with a long glowing lure that looks like a little street lantern", "ship-sized", "slow and mysterious", "deep krill", "aquarium", "Sailors say the first lanterns were inspired by these whales' lures."),
        Creature("bramblepup", "Bramble Pup", "a fluffy puppy with leafy ears and fur that grows tiny wild strawberries in summer", "puppy-sized", "loyal and bouncy", "berries and biscuits", "zoo", "You can pick strawberries from a bramble pup's back and it loves the attention."),
        Creature("frostfawn", "Frost Fawn", "a small fawn with pale blue spots that leaves frost prints wherever it steps; its breath makes tiny snowflakes", "fawn-sized", "shy, sleeps curled in snow", "icicle mint", "zoo", "Frost fawns keep the menagerie's ice cream stall cold in summer."),
        Creature("songcrab", "Harp Crab", "a peach-coloured crab with long claws strung like a harp; it plucks its claws to make music", "dinner-plate-sized", "a performer, plays for coins", "seaweed and shrimp", "harbor", "Harp crabs gather on Silverglass Beach for 'crab concerts' at low tide."),
        Creature("silkworm", "Lunar Silkspinner", "a pale moth caterpillar that spins silk which glows in moonlight", "finger-sized", "busy and diligent", "mulberry leaves", "garden", "The sky-tram cables are woven from lunar silk."),
        Creature("gloomslug", "Glowcap Slug", "a soft blue slug with tiny mushroom caps sprouting from its back that light up when touched", "banana-sized", "sleepy", "fallen leaves", "wild", "Glowcap Hollow is named after the thousands of glowcap slugs that light it at night."),
        Creature("windkite", "Kite Ray", "a manta-like ray that glides through the air on warm winds, with a long ribbon tail and patterned wings like a festival kite", "bedsheet-sized", "playful; follows children's kites", "airborne pollen", "sky", "On windy festival days, kite rays join the kite-flying contests on the beach."),
        Creature("pebblegolem", "Pebble Golem", "a little golem made of smooth river stones held together by moss, with two glowstone eyes", "toddler-sized", "helpful, loves stacking things", "minerals from spring water", "zoo", "Pebble golems at the menagerie help keep the paths tidy."),
        Creature("honeyowlbee", "Bumbleowl", "a fuzzy owl-sized bumblebee with tiny owl ear tufts and big gentle eyes", "owl-sized", "friendly and buzzy, loves flowers", "nectar", "garden", "Bumbleowls pollinate the moonpetal flowers that only open at night."),
    )

    data class Food(
        val id: String,
        val name: String,
        val kind: String,          // meal, snack, sweet, drink
        val hunger: Int,           // restores
        val thirst: Int,
        val joy: Int,
        val price: Int,
        val soldAt: List<String>,  // place types
        val desc: String,
    )

    val foods = listOf(
        Food("crepe", "starfruit crêpe", "sweet", 25, 0, 14, 6, listOf("cafe", "mallfood", "market"), "a thin crêpe folded around sliced starfruit and honey cream"),
        Food("pearltea", "strawberry pearl tea", "drink", 6, 45, 15, 5, listOf("teashop", "mallfood", "cafe"), "milky strawberry tea with chewy glowpearls"),
        Food("moonberrytea", "moonberry tea", "drink", 0, 40, 8, 4, listOf("teahouse", "cafe"), "a deep purple tea that tastes like blackberries and vanilla"),
        Food("dumplings", "steamed lantern dumplings", "meal", 55, 5, 10, 11, listOf("restaurant", "mallfood"), "pleated dumplings filled with mushroom and herb, shaped like little lanterns"),
        Food("noodles", "kelp noodle soup", "meal", 60, 20, 8, 10, listOf("restaurant", "mallfood"), "a warm bowl of silver kelp noodles in seaweed broth"),
        Food("bun", "honeymelon bun", "snack", 22, 0, 10, 4, listOf("bakery", "market", "cafe"), "a crackly sweet bun shaped like a melon with honey inside"),
        Food("croissant", "rosebutter croissant", "snack", 25, 0, 9, 4, listOf("bakery", "cafe"), "a flaky croissant brushed with rose-scented butter"),
        Food("icecream", "cloud-cream ice cream", "sweet", 15, 5, 18, 5, listOf("icecream", "mallfood", "zoo"), "airy ice cream that floats a little above the cone"),
        Food("pie", "fernberry pie slice", "sweet", 28, 0, 13, 6, listOf("bakery", "cafe", "restaurant"), "a lattice pie of tart blue fernberries"),
        Food("fishcake", "silverfish cakes", "meal", 50, 0, 7, 9, listOf("market", "restaurant"), "crispy fish cakes made with silver sardines from the bay"),
        Food("curry", "saffron lantern curry", "meal", 65, 0, 11, 14, listOf("restaurant"), "a golden, gently spiced curry served with flatbread"),
        Food("salad", "petal garden salad", "meal", 40, 10, 6, 9, listOf("cafe", "restaurant", "mallfood"), "greens with edible lily petals and citrus dressing"),
        Food("sandwich", "egg and cress sandwich", "meal", 42, 0, 5, 6, listOf("cafe", "grocery", "mallfood"), "a soft sandwich with egg and peppery cress"),
        Food("cocoa", "starlight cocoa", "drink", 8, 35, 14, 5, listOf("cafe", "teahouse", "mallfood"), "hot cocoa sprinkled with sugar that twinkles"),
        Food("lemonade", "sparkling lilymonade", "drink", 0, 50, 9, 4, listOf("cafe", "market", "mallfood", "zoo", "beach"), "fizzy lemonade infused with lily nectar"),
        Food("macarons", "twin-moon macarons", "sweet", 14, 0, 16, 7, listOf("bakery", "sweets"), "one silver and one rose macaron, like the two moons"),
        Food("mochi", "puffmoss mochi", "sweet", 16, 0, 15, 5, listOf("sweets", "teashop", "market"), "green, pillowy mochi filled with sweet bean"),
        Food("skewers", "grilled sea-grape skewers", "snack", 30, 5, 10, 6, listOf("market", "beach"), "street-food skewers of grilled sea grapes with salt"),
        Food("pancakes", "fluffy cloud pancakes", "meal", 45, 0, 14, 9, listOf("cafe"), "a stack of soufflé pancakes with whipped cream"),
        Food("pizza", "glowcap flatbread", "meal", 55, 0, 12, 10, listOf("restaurant", "mallfood"), "crispy flatbread with glowcap mushrooms and cheese"),
        Food("water", "glass of water", "drink", 0, 40, 0, 0, listOf(), "cool water"),
        Food("coffee", "black coffee", "drink", 0, 25, -4, 3, listOf("cafe"), "bitter black coffee (she dislikes it)"),
    )

    /** Things she can cook at home (uses one pantry portion). */
    val homeRecipes = listOf(
        "creamy mushroom pasta" to 60, "tomato egg rice" to 55, "veggie stir-fry with noodles" to 58, "pumpkin soup with toast" to 52,
        "omelette with cheese and herbs" to 48, "honey glazed salmon with rice" to 65, "potato and leek pie" to 62,
        "miso soup with tofu" to 40, "strawberry overnight oats" to 42, "grilled cheese and tomato soup" to 55,
        "fernberry porridge" to 45, "lantern dumplings from scratch" to 60, "curry rice" to 64, "fluffy pancakes" to 50,
    )

    /** Snacks and drinks she can keep at home (bought at groceries). */
    val pantryItems = listOf(
        Food("strawberrymilk", "strawberry milk", "drink", 8, 40, 10, 3, listOf("grocery", "mallfood"), "a carton of pink strawberry milk"),
        Food("teabags", "moonberry tea bags", "drink", 0, 40, 8, 4, listOf("grocery", "teashop"), "a box of moonberry tea"),
        Food("cookies", "lily shortbread cookies", "snack", 15, 0, 9, 4, listOf("grocery", "bakery"), "buttery cookies stamped with lilies"),
        Food("apples", "sun apples", "snack", 14, 6, 4, 3, listOf("grocery", "market"), "crisp golden apples"),
        Food("chocolate", "starlight chocolate bar", "sweet", 12, 0, 13, 3, listOf("grocery", "sweets", "mallfood"), "milk chocolate with popping star sugar"),
        Food("juice", "moonberry juice", "drink", 4, 45, 8, 3, listOf("grocery", "market"), "sweet purple juice"),
    )

    data class ShopType(val type: String, val label: String, val nameWords: List<String>, val goods: List<Pair<String, Int>>)

    /** Non-food shops and what she might buy there (name to price in lumes). */
    val shopTypes = listOf(
        ShopType("boutique", "boutique", listOf("Boutique", "Wardrobe", "Atelier", "Closet"), listOf(
            "a lavender knit cardigan" to 38, "a white sundress with tiny embroidered lilies" to 45, "a pleated pink skirt" to 32, "a cosy moon-print scarf" to 18, "a ribbon hair clip" to 6, "a soft cream beret" to 16)),
        ShopType("cosmetics", "beauty shop", listOf("Beauty", "Glow Parlour", "Cosmetics", "Rouge"), listOf(
            "a rosewater face mist" to 12, "a cherry lip tint" to 9, "a glitter nail polish" to 7, "a lily-scented hand cream" to 8, "a moonpearl highlighter" to 15)),
        ShopType("bookshop", "bookshop", listOf("Books", "Bookshop", "Pages", "Reading Nook"), listOf(
            "a romance novel" to 11, "a book of fairy tales" to 13, "a guide to the creatures of Merivane" to 19, "a poetry collection" to 10, "a cosy mystery novel" to 12, "a cookbook of Copperkettle recipes" to 16)),
        ShopType("toys", "toy shop", listOf("Toys", "Toybox", "Playthings", "Curiosities"), listOf(
            "a plush hummingfox" to 14, "a plush pillow bear" to 18, "a wind-up bubble seal" to 9, "a puzzle of the Starfall monument" to 12)),
        ShopType("music", "music shop", listOf("Records", "Music", "Melodies", "Sound Shop"), listOf(
            "a record by Seraphine Vale" to 15, "a small music box" to 20, "a pack of guitar strings" to 6, "a lyre-shaped hair pin" to 8)),
        ShopType("stationery", "stationery shop", listOf("Stationery", "Paper & Ink", "Pens", "Notebook Nook"), listOf(
            "a pastel journal" to 9, "a set of glitter gel pens" to 7, "washi tape with tiny moons" to 4, "a sketchbook" to 8, "watercolour paints" to 14)),
        ShopType("candles", "candle shop", listOf("Candles", "Wax & Wick", "Lanterns", "Glow Shop"), listOf(
            "a strawberry-scented candle" to 9, "a tiny everlight lantern" to 22, "rain-scented incense" to 5)),
        ShopType("plants", "plant nursery", listOf("Nursery", "Greenhouse", "Plant Shop", "Seedlings"), listOf(
            "a potted lantern-lily" to 12, "a tiny cactus with a flower" to 6, "a hanging fern" to 14, "a packet of humming-daisy seeds" to 3)),
        ShopType("jewelry", "jeweller", listOf("Jewels", "Gems", "Silverworks", "Trinkets"), listOf(
            "a silver crescent-moon necklace" to 40, "star-crystal stud earrings" to 28, "a rose-gold ring with a tiny pearl" to 55)),
        ShopType("shoes", "shoe shop", listOf("Shoes", "Footwear", "Steps", "Cobbler"), listOf(
            "a pair of white sneakers" to 35, "cute pink rain boots" to 26, "fluffy cloud slippers" to 15)),
        ShopType("petshop", "pet shop", listOf("Pets", "Critters", "Pet Parlour", "Paws & Feathers"), listOf(
            "a bag of bellflower mouse treats" to 4, "a tiny knitted creature sweater" to 9)),
        ShopType("curio", "curio shop", listOf("Curios", "Oddities", "Wonders", "Charms"), listOf(
            "a jar of captured starlight" to 16, "a lucky dandelion hare seed charm" to 5, "an old map of Aethoria" to 21, "a snow globe of Lumenvale" to 13)),
        ShopType("crafts", "craft store", listOf("Crafts", "Yarn & Thread", "Makers", "Craft Corner"), listOf(
            "pastel yarn" to 6, "a crochet hook set" to 8, "a bead kit for bracelets" to 7, "pressed flower paper" to 5)),
    )

    val restaurantWords = listOf("Kitchen", "Bistro", "Dining Room", "Noodle House", "Grill", "Dumpling House", "Eatery", "Table")
    val cafeWords = listOf("Café", "Coffeehouse", "Tea Corner", "Brew", "Cup")
    val bakeryWords = listOf("Bakery", "Patisserie", "Oven", "Bakehouse")
    val nameAdjectives = listOf(
        "Amber", "Honey", "Willow", "Silver", "Rose", "Moon", "Star", "Lily", "Velvet", "Copper", "Golden", "Misty", "Bluebell", "Cinnamon",
        "Clover", "Coral", "Dandelion", "Dewdrop", "Ember", "Fern", "Frost", "Glimmer", "Heather", "Ivory", "Juniper", "Lantern", "Lavender",
        "Maple", "Meadow", "Nutmeg", "Opal", "Peach", "Pebble", "Pine", "Plum", "Poppy", "Primrose", "Quill", "Rain", "Saffron", "Sage",
        "Seashell", "Snowdrop", "Sparrow", "Sugar", "Sunny", "Thistle", "Tulip", "Twilight", "Violet", "Wren", "Bramble", "Cloud", "Pearl",
    )
    val nameNouns = listOf(
        "Lane", "Corner", "Nook", "Hollow", "Garden", "Lantern", "Kettle", "Spoon", "Petal", "Feather", "Thimble", "Teacup", "Ribbon", "Button",
        "Bell", "Acorn", "Harbour", "Bridge", "Window", "Cottage", "Basket", "Candle", "Comet", "Willow", "Wish", "Whisker", "Moth", "Fox",
    )
    val ownerNames = listOf(
        "Mabel", "Theo", "Odette", "Bram", "Clementine", "Felix", "Ingrid", "Jasper", "Lottie", "Marlowe", "Nell", "Otto", "Perrin", "Quinn",
        "Rosalind", "Silas", "Tilda", "Ulric", "Vera", "Wendell", "Yara", "Zinnia", "Agnes", "Barnaby", "Cosima", "Dorian", "Elodie", "Florian",
    )

    /** Famous people, teams and media of Aethoria (for news, gossip and TV). */
    val celebrities = listOf(
        "singer Seraphine Vale", "actor Orin Ashgrove", "chef Mama Juniper Quill", "skyball captain Dax Rennick", "novelist Imelda Thorne",
        "astronomer Professor Aldous Wyn", "fashion designer Coco Marchetti", "pop duo The Twin Moons", "magician Fennick the Fabulous",
        "creature keeper Rosa Glimmerbrook", "actress Lyra Delacour", "baker Benedict Crumb",
    )
    val skyballTeams = listOf("Lumenvale Herons", "Cloudspire Comets", "Harbour Krakens", "Emberforge Anvils", "Mistwood Stags", "Rosevault Roses")
    val songs = listOf(
        "Lanterns in Your Eyes", "Twin Moon Waltz", "Rainy Day Letters", "Sugar & Starlight", "The Harbour Song", "Petals on the Canal",
        "Hummingfox Heart", "Midnight Sky-tram", "Little Glowstone", "Under the Rosevault Bridge",
    )
    val tvChannels = listOf("LVTV One", "Bloom Channel", "Creature World", "Starlight Cinema Channel", "Kitchen Glow TV", "Skyball Live")

    val websiteCategories = listOf(
        "news" to "Lantern Gazette", "weather" to "Bay Weather Watch", "skyball" to "Skyball Daily", "recipes" to "Copperkettle Kitchen",
        "fashion" to "Glimmer Style", "gossip" to "Starlight Whispers", "history" to "The Aethoria Archive", "creatures" to "Creaturepedia",
        "arcana" to "Arcana & Science Monthly", "astronomy" to "Twin Moons Observatory Blog", "travel" to "Wanderers of Merivane",
        "gardening" to "Hummingbloom Gardening", "music" to "Melody Charts", "movies" to "Silver Screen Reviews", "games" to "Lumen Games",
        "pets" to "Paws & Feathers Forum", "crafts" to "Cosy Makers", "finance" to "Lume Exchange", "health" to "Wellspring Health",
        "poetry" to "Petal Poems", "advice" to "Dear Aunt Marigold", "deals" to "Starfall Deals", "gadgets" to "Glowstone Gadgets",
        "myths" to "Myths of the Long Dusk", "comics" to "Inkwing Comics", "jobs" to "Lumenvale Jobs Board", "homes" to "Cosy Homes Magazine",
        "science" to "Curious Minds", "food-reviews" to "Bite-Sized Reviews", "language" to "Old Merivan Word of the Day",
    )
}
