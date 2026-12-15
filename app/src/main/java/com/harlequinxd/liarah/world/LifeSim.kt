package com.harlequinxd.liarah.world

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.IsoFields
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class Need(val label: String, val decay: Double, val sleepDecay: Double, val weight: Double) {
    HUNGER("Hunger", 6.0, 2.5, 1.3),
    THIRST("Thirst", 8.0, 3.0, 1.3),
    ENERGY("Energy", 4.5, -13.0, 1.2),
    BLADDER("Bladder", 9.0, 3.5, 1.6),
    HYGIENE("Hygiene", 3.5, 1.5, 0.8),
    FUN("Fun", 5.0, 0.0, 1.0),
    SOCIAL("Social", 3.0, 0.0, 0.8),
    COMFORT("Comfort", 4.0, -3.0, 0.7);
}

data class LifeEvent(val ts: Long, val icon: String, val text: String, val big: Boolean = false)
data class Fact(val ts: Long, val text: String, val source: String)

/** One thing Liarah does. Effects are the total change on top of normal need decay. */
data class Act(
    val kind: String,
    val label: String,       // present tense, e.g. "watching 'Moon Hearts' on the couch"
    val minutes: Int,
    val place: Int,
    val room: String = "",
    val effects: DoubleArray = DoubleArray(Need.entries.size),
    val cost: Int = 0,
    val joy: Double = 0.0,
    val qKey: String = kind,
    val payload: String = "",
    val start: Long = 0,
    val end: Long = 0,
) {
    fun eff(vararg pairs: Pair<Need, Double>): Act {
        val e = effects.copyOf(); for ((n, v) in pairs) e[n.ordinal] += v; return copy(effects = e)
    }
}

/** Whether she can look at her phone right now. */
data class Availability(val free: Boolean, val status: String, val freeAt: Long = 0)

/** A candidate for an AI choice, with its utility score. */
data class Choice(val act: Act, val score: Double)

class LifeState {
    var simTime: Long = 0
    val needs = DoubleArray(Need.entries.size) { 80.0 }
    var money: Int = 350
    var pantry: Int = 4
    val inventory = LinkedHashMap<String, Int>()      // pantry snack id -> count
    val possessions = ArrayList<String>()             // things she bought
    var location: Int = WorldGen.HOME_ID
    var room: String = "bedroom"
    var current: Act? = null
    var hoursWorkedWeek: Double = 0.0
    var lastPaidWeek: Int = -1
    var lastRentMonth: Int = -1
    val visited = LinkedHashSet<Int>()
    val visitCounts = HashMap<Int, Int>()
    val creaturesSeen = LinkedHashSet<String>()
    val facts = ArrayList<Fact>()
    val reading = ArrayList<Pair<Long, String>>()     // articles read (ts, "Site: Title")
    val watched = ArrayList<Pair<Long, String>>()     // shows/movies watched
    val q = HashMap<String, Double>()                 // learned enjoyment per activity/place/food
    var lifetimeReward: Double = 0.0
    var todayReward: Double = 0.0
    var rewardDay: Long = 0
    var lastUserChat: Long = 0
    var lastMessagedUser: Long = 0
    val outbox = ArrayList<String>()                  // messages she wants to send the user
    var thought: String = ""
    var counter: Long = 1
    val log = ArrayList<LifeEvent>()
    val recent = ArrayList<String>()                  // last few activity keys (boredom)
    var arrivedAt: Long = 0
    var messagingEnabled: Boolean = true
    var userName: String = ""
}

/**
 * Liarah's life simulation. Runs in real time: [advance] catches the world up to "now",
 * completing activities and choosing new ones with a needs-based utility AI that learns
 * from rewards. The language model can take over choices via [pendingChoices]/[begin].
 */
class LifeSim(val s: LifeState, private val zone: ZoneId = ZoneId.systemDefault()) {

    companion object {
        const val WAGE = 22
        const val RENT = 280
        const val WORK_START = 9 * 60
        const val LUNCH_START = 12 * 60 + 30
        const val LUNCH_END = 13 * 60 + 15
        const val WORK_END = 17 * 60
        const val MAX_LOG = 400
        private const val MIN = 60_000L
    }

    private val home get() = WorldGen.byId.getValue(WorldGen.HOME_ID)
    private val work get() = WorldGen.byId.getValue(WorldGen.WORK_ID)
    private fun here() = WorldGen.byId[s.location] ?: home
    private fun zdt(t: Long) = ZonedDateTime.ofInstant(Instant.ofEpochMilli(t), zone)
    private fun minuteOfDay(t: Long) = zdt(t).let { it.hour * 60 + it.minute }
    private fun isWorkday(t: Long) = zdt(t).dayOfWeek !in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    private fun rng() = Rng(Rng.mix(s.counter++, s.simTime))

    fun need(n: Need) = s.needs[n.ordinal]

    // ------------------------------------------------------------------ weather

    fun weather(t: Long): String {
        val z = zdt(t)
        val r = Rng(Rng.mix("wx", z.year, z.dayOfYear, z.hour / 3))
        val night = z.hour >= 20 || z.hour < 6
        val roll = r.nextInt(100)
        return when {
            roll < 18 -> "soft rain"
            roll < 24 -> "a thunderstorm"
            roll < 34 -> "sea mist"
            roll < 55 -> "cloudy skies"
            night -> "a clear starry night with both moons out"
            else -> "sunshine"
        }
    }
    private fun clearSky(t: Long) = weather(t).let { it.startsWith("a clear") || it == "sunshine" }

    // ------------------------------------------------------------------ main loop

    /**
     * Advances the world to [now]. Returns choices for the language model if a decision
     * is due right now and [live] is true; otherwise she decides by herself.
     */
    fun advance(now: Long, live: Boolean): List<Choice>? {
        if (s.simTime == 0L) {
            s.simTime = now; s.visited += WorldGen.HOME_ID
            log(now, "🏠", "Woke up in her cosy flat at 14 Lilypad Lane, Willowmere.", true)
        }
        if (now - s.simTime > 3L * 24 * 60 * MIN) { // long absence: skip ahead quietly
            s.simTime = now - 2L * 24 * 60 * MIN
            s.current = null
            s.location = WorldGen.HOME_ID; s.room = "living room"
            for (n in Need.entries) s.needs[n.ordinal] = 70.0
            log(s.simTime, "🌙", "Some quiet days passed by…")
        }
        var guard = 0
        while (guard++ < 3000) {
            val cur = s.current
            if (cur != null) {
                if (cur.end > now) return null
                complete(cur)
                s.current = null
                continue
            }
            if (s.simTime > now) return null
            checkMoney(s.simTime)
            val choices = candidates(s.simTime)
            if (live && now - s.simTime < 3 * MIN && choices.size > 1) return choices.take(4)
            begin(pick(choices), "")
        }
        return null
    }

    /** Starts an activity (called by the AI picker or the language model). */
    fun begin(c: Choice, thought: String) {
        val t = s.simTime
        val a = c.act.copy(start = t, end = t + max(1, c.act.minutes) * MIN)
        s.current = a
        if (a.room.isNotBlank()) s.room = a.room
        if (thought.isNotBlank()) {
            s.thought = thought
            log(t, "💭", thought)
        }
    }

    /** Lets the simulation decide by itself (used when the language model is busy). */
    fun autoPick(cs: List<Choice>): Choice = pick(cs)

    private fun pick(cs: List<Choice>): Choice {
        if (cs.size == 1) return cs[0]
        val r = rng()
        val top = cs.take(6)
        val temp = 0.35
        val best = top.maxOf { it.score }
        val w = top.map { exp((it.score - best) / temp) }
        var x = r.nextFloat() * w.sum()
        for (i in top.indices) { x -= w[i]; if (x <= 0) return top[i] }
        return top.last()
    }

    // ------------------------------------------------------------------ completing activities

    private fun complete(a: Act) {
        val hours = (a.end - a.start) / 3_600_000.0
        val before = s.needs.copyOf()
        val sleeping = a.kind == "sleep" || a.kind == "nap"
        for (n in Need.entries) {
            val d = if (sleeping) n.sleepDecay else n.decay
            s.needs[n.ordinal] = (s.needs[n.ordinal] - d * hours + a.effects[n.ordinal]).coerceIn(0.0, 100.0)
        }
        s.money -= a.cost
        s.simTime = a.end
        s.recent += a.qKey
        s.recent += "k:" + a.kind
        if (a.kind == "eat_out" || a.kind == "snack" || a.kind == "cook") s.recent += "eating"
        trim(s.recent, 12)
        var bonus = 0.0
        val r = rng()
        val t = a.end
        val p = WorldGen.byId[a.place] ?: here()

        when (a.kind) {
            "go" -> {
                val dest = a.payload.toInt()
                s.location = dest
                s.arrivedAt = a.end
                s.room = if (dest == WorldGen.HOME_ID) "living room" else ""
                val place = WorldGen.byId.getValue(dest)
                val first = s.visited.add(dest)
                s.visitCounts[dest] = (s.visitCounts[dest] ?: 0) + 1
                if (dest == WorldGen.HOME_ID) log(t, "🏠", "Got back home.")
                else if (dest != WorldGen.WORK_ID) {
                    log(t, if (first) "✨" else "📍", (if (first) "Discovered " else "Arrived at ") + "${place.name} — ${place.blurb}.", first)
                    if (first) bonus += 2.5
                }
            }
            "sleep" -> log(t, "☀️", "Woke up${if (s.needs[Need.ENERGY.ordinal] > 85) " feeling rested" else " a little groggy"}.")
            "work" -> {
                s.hoursWorkedWeek += hours
                val story = r.pick(listOf(
                    "made a bouquet of lantern-lilies for a couple's anniversary", "helped a nervous boy pick roses for a first date",
                    "arranged humming-daisies in the window display", "wrapped forty tulip bunches for the Lantern Festival order",
                    "helped Mrs. Fennimore repot the moonpetals", "laughed with Pip about a bumbleowl that got stuck in the shop",
                    "made a sympathy wreath and felt quietly sad for the family", "delivered flowers to the Rosevault Opera House",
                    "trimmed thorns from a whole bucket of starlight roses", "taught a little girl how to press flowers",
                ))
                log(t, "💐", "At Moonpetal Florals she $story.")
            }
            "web" -> {
                val art = WorldGen.article(a.payload.toLong())
                s.reading += t to "${art.site}: ${art.title}"
                trim(s.reading, 80)
                if (learn(t, art.fact, art.site)) bonus += 1.5
                log(t, "💻", "Read \"${art.title}\" on ${art.site}.")
            }
            "museum", "library" -> {
                val fact = if (a.kind == "museum" && p.district != "cloudspire") {
                    val h = Lore.history.sortedBy { it.year }[r.nextInt(Lore.history.size)]
                    "In the year ${h.year} — ${h.title}: ${h.text}"
                } else WorldGen.article(r.nextLong()).fact
                if (learn(t, fact, p.name)) bonus += 1.5
                log(t, if (a.kind == "museum") "🏛️" else "📚", "Learned something at ${p.name}: $fact")
            }
            "zoo", "stroll" -> {
                val cr = a.payload.takeIf { it.isNotBlank() }?.let { id -> Lore.creatures.firstOrNull { it.id == id } }
                if (cr != null) {
                    val first = s.creaturesSeen.add(cr.id)
                    if (first) bonus += 3.0
                    log(t, "🐾", (if (first) "Saw a ${cr.name} for the first time! " else "Watched a ${cr.name} — ") + cr.looks + ".", first)
                } else log(t, "🌿", "Enjoyed ${a.label}.")
            }
            "tv", "movie" -> {
                s.watched += t to a.payload
                trim(s.watched, 60)
                log(t, if (a.kind == "movie") "🎬" else "📺", "Finished watching ${a.payload}.")
            }
            "phone" -> log(t, "📱", "Scrolling ${Lore.SOCIAL_APP}: ${a.payload}.")
            "buy" -> {
                s.possessions += a.payload
                log(t, "🛍️", "Bought ${a.payload} for ${a.cost} ${Lore.CURRENCY}.", true)
            }
            "groceries" -> {
                s.pantry += 5
                a.payload.split('|').filter { it.isNotBlank() }.forEach { id -> s.inventory[id] = (s.inventory[id] ?: 0) + 2 }
                log(t, "🧺", "Bought groceries for ${a.cost} ${Lore.CURRENCY}.")
            }
            "snack" -> {
                val id = a.payload
                s.inventory[id] = (s.inventory[id] ?: 1) - 1
                if ((s.inventory[id] ?: 0) <= 0) s.inventory.remove(id)
                log(t, "🍓", "Had ${(Lore.pantryItems.firstOrNull { it.id == id }?.name ?: id)} at home.")
            }
            "cook" -> { s.pantry = max(0, s.pantry - 1); log(t, "🍳", "Cooked and ate ${a.payload}.") }
            "eat_out" -> log(t, "🍽️", "Had ${a.payload} at ${p.name}.")
            "message" -> {
                s.outbox += a.payload
                s.lastMessagedUser = t
                log(t, "💌", "Sent a message to ${s.userName.ifBlank { "you" }}.", true)
            }
            "stargaze" -> log(t, "🌙", "Stargazed from her balcony; ${r.pick(listOf("spotted the Hummingfox constellation", "watched the two moons drift together", "saw a shooting star and made a wish", "counted star-starlings over the bay"))}.")
            else -> if (a.minutes >= 10) log(t, iconFor(a.kind), a.label.replaceFirstChar { it.uppercase() } + ".")
        }

        // reward = how much needs improved where they mattered + enjoyment + discoveries
        var reward = a.joy / 10.0 + bonus
        for (n in Need.entries) {
            val urgency = ((100 - before[n.ordinal]) / 100.0).pow(2) * n.weight
            reward += urgency * (s.needs[n.ordinal] - before[n.ordinal]) / 25.0
        }
        if (s.needs.any { it < 12 }) reward -= 0.6
        if (a.cost > 0 && s.money < 120) reward -= a.cost / 40.0
        val old = s.q[a.qKey] ?: 0.0
        s.q[a.qKey] = old + 0.2 * (reward - old)
        val day = t / (24 * 3_600_000L)
        if (day != s.rewardDay) { s.rewardDay = day; s.todayReward = 0.0 }
        s.todayReward += reward
        s.lifetimeReward += reward
    }

    private fun learn(t: Long, fact: String, source: String): Boolean {
        if (s.facts.any { it.text == fact }) return false
        s.facts += Fact(t, fact, source)
        trim(s.facts, 160)
        return true
    }

    private fun <T> trim(l: MutableList<T>, max: Int) { while (l.size > max) l.removeAt(0) }

    private fun log(t: Long, icon: String, text: String, big: Boolean = false) {
        s.log += LifeEvent(t, icon, text, big)
        trim(s.log, MAX_LOG)
    }

    private fun iconFor(kind: String) = when (kind) {
        "toilet", "public_toilet" -> "🚻"; "shower", "bath" -> "🛁"; "couch" -> "🛋️"; "draw" -> "🎨"; "sing" -> "🎶"; "read" -> "📖"
        "plants" -> "🪴"; "tidy" -> "🧹"; "journal" -> "📔"; "dressup" -> "👗"; "drink" -> "🥤"; "nap" -> "😴"; "spa" -> "♨️"
        "browse" -> "🛍️"; "arcade" -> "🕹️"; "theater" -> "🎭"; "people_watch" -> "☕"; "lunch" -> "🥪"; "craft" -> "🧶"
        else -> "•"
    }

    // ------------------------------------------------------------------ money

    private fun checkMoney(t: Long) {
        val z = zdt(t)
        val week = z.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) + z.year * 100
        val payTime = z.dayOfWeek == DayOfWeek.FRIDAY && z.hour * 60 + z.minute >= WORK_END ||
            z.dayOfWeek == DayOfWeek.SATURDAY || z.dayOfWeek == DayOfWeek.SUNDAY
        if (payTime && s.lastPaidWeek != week && s.hoursWorkedWeek > 0.5) {
            val pay = (s.hoursWorkedWeek * WAGE).toInt()
            s.money += pay
            s.lastPaidWeek = week
            s.hoursWorkedWeek = 0.0
            log(t, "💰", "Pay day! Earned $pay ${Lore.CURRENCY} this week at Moonpetal Florals.", true)
            s.q["payday"] = 2.0
        }
        if (z.dayOfWeek == DayOfWeek.MONDAY && s.lastPaidWeek != week && s.hoursWorkedWeek > 30) {
            // safety net if pay day was missed during a long gap
            s.lastPaidWeek = week - 1
        }
        val month = z.year * 100 + z.monthValue
        if (s.lastRentMonth != month) {
            if (s.lastRentMonth != -1) {
                s.money -= RENT
                log(t, "🏠", "Paid ${RENT} ${Lore.CURRENCY} rent for the flat.")
            }
            s.lastRentMonth = month
        }
    }

    // ------------------------------------------------------------------ choosing

    private fun urgency(n: Need) = ((100 - need(n)) / 100.0).pow(2) * n.weight

    /** Predicted value of an act: needs it fixes + enjoyment + what she has learned + novelty. */
    private fun score(a: Act, r: Rng): Double {
        var v = 0.0
        val hours = a.minutes / 60.0
        for (n in Need.entries) {
            val gain = min(a.effects[n.ordinal], 100 - need(n) + n.decay * hours)
            v += urgency(n) * gain / 25.0
        }
        v += a.joy / 10.0
        v += (s.q[a.qKey] ?: 0.0) * 0.6
        if (a.cost > 0) v -= a.cost * (if (s.money < 150) 0.08 else 0.012)
        if (a.cost > s.money) v -= 50.0
        // boredom: doing the same thing again and again is less appealing
        val last = s.recent.takeLast(9)
        val repeats = last.count { it == a.qKey } + (if (a.kind in setOf("eat_out", "snack", "cook")) last.count { it == "eating" } else 0)
        val sameKind = if (a.kind in setOf("go", "toilet", "public_toilet", "sleep", "work", "lunch")) 0 else last.count { it == "k:" + a.kind }
        v -= repeats * 1.3 + sameKind * 0.9
        v += (r.nextFloat() - 0.5) * 0.5
        return v
    }

    private fun act(kind: String, label: String, minutes: Int, room: String = "", joy: Double = 0.0, cost: Int = 0, qKey: String = kind, payload: String = "") =
        Act(kind, label, minutes, s.location, room, DoubleArray(Need.entries.size), cost, joy, qKey, payload)

    fun candidates(t: Long): List<Choice> {
        val r = rng()
        val mod = minuteOfDay(t)
        val hour = mod / 60
        val out = ArrayList<Act>()
        val atHome = s.location == WorldGen.HOME_ID
        val atWork = s.location == WorldGen.WORK_ID
        val workday = isWorkday(t)
        val p = here()
        val night = hour >= 23 || hour < 6
        val bedtime = hour >= 22 || hour < 6

        // --- mandatory: work schedule ---
        if (workday) {
            val commute = WorldGen.travel(p, work).first
            val leaveBy = WORK_START - commute - 5
            if (!atWork && mod in leaveBy until WORK_END - 60 && !(mod in LUNCH_START until LUNCH_END)) {
                return listOf(Choice(goTo(work), 100.0))
            }
            if (atWork && mod in (WORK_START - 30) until LUNCH_START) return listOf(Choice(workAct(LUNCH_START - mod.coerceAtLeast(WORK_START - 30)), 100.0))
            if (atWork && mod in LUNCH_START until LUNCH_END) {
                val food = r.pick(Lore.foods.filter { it.kind == "meal" && "market" in it.soldAt || it.id in setOf("sandwich", "bun", "salad") })
                return listOf(Choice(act("lunch", "having lunch on the bench outside Moonpetal Florals (${food.name})", LUNCH_END - mod, cost = food.price, joy = 4.0)
                    .eff(Need.HUNGER to food.hunger.toDouble(), Need.THIRST to 30.0, Need.SOCIAL to 6.0, Need.BLADDER to -5.0, Need.COMFORT to 10.0), 100.0))
            }
            if (atWork && mod in LUNCH_END until WORK_END) return listOf(Choice(workAct(WORK_END - mod), 100.0))
        }

        // --- urgent bodily needs ---
        if (need(Need.BLADDER) < 30) {
            out += if (atHome) act("toilet", "using the bathroom", 4, "bathroom").eff(Need.BLADDER to 100.0, Need.HYGIENE to -2.0)
            else act("public_toilet", "popping into the restroom at ${p.name}", 5).eff(Need.BLADDER to 100.0)
        }

        // --- sleep ---
        if (atHome && (bedtime || need(Need.ENERGY) < 15)) {
            val wake = wakeMinute(t)
            val until = if (mod >= wake) (24 * 60 - mod) + wake else wake - mod
            if (bedtime && until in 240..720) {
                out += act("sleep", "asleep in bed, curled up under her lavender blanket", until, "bedroom", joy = 2.0)
                    .eff(Need.COMFORT to 30.0)
            }
        }
        if (atHome && !bedtime && need(Need.ENERGY) < 40) out += act("nap", "napping on the couch", 30 + r.nextInt(40), "living room", joy = 3.0)

        if (atHome) homeActs(out, t, r, hour, night) else outActs(out, t, r, p, hour)

        // message the user when bored or lonely (not too often, not at night)
        val sinceChat = t - s.lastUserChat
        val sinceMsg = t - s.lastMessagedUser
        val excited = s.log.lastOrNull { it.big }?.let { t - it.ts < 90 * MIN && it.icon != "💌" } == true
        if (s.messagingEnabled && hour in 9..21 && s.current?.kind != "work" && sinceMsg > 5 * 60 * MIN && sinceChat > 3 * 60 * MIN &&
            (need(Need.SOCIAL) < 60 || need(Need.FUN) < 50 || excited || hour in 19..21)
        ) {
            out += act("message", "texting ${s.userName.ifBlank { "you" }}", 3, payload = composeMessage(t, r), joy = 6.0)
                .eff(Need.SOCIAL to 15.0, Need.FUN to 5.0)
        }

        val scored = out.map { Choice(it, score(it, r) + timeFit(it, t, hour, bedtime)) }.sortedByDescending { it.score }
        return scored.ifEmpty { listOf(Choice(act("idle", "daydreaming by the window", 15, joy = 1.0).eff(Need.COMFORT to 5.0), 0.0)) }
    }

    private fun timeFit(a: Act, t: Long, hour: Int, bedtime: Boolean): Double = when {
        a.kind == "sleep" -> if (hour >= 22 || hour < 5) 3.0 + (if (hour in 0..4) 3.0 else 0.0) else 0.0
        a.kind == "go" && a.payload.toInt() == WorldGen.HOME_ID -> when {
            hour >= 21 || hour < 6 -> 4.0
            need(Need.ENERGY) < 30 -> 2.0
            else -> 0.0
        } + (if (s.money < 40) 1.5 else 0.0)
        a.kind == "go" && bedtime -> -6.0
        a.kind == "go" && s.location != WorldGen.HOME_ID && s.location != WorldGen.WORK_ID ->
            if (t - s.arrivedAt < 25 * MIN) -3.0 else ((t - s.arrivedAt) / 3_600_000.0 - 0.75).coerceIn(0.0, 3.0) * 1.2
        a.kind == "go" && s.location == WorldGen.HOME_ID && hour in 9..19 && !(isWorkday(t) && hour < 17) ->
            ((t - s.arrivedAt) / 3_600_000.0 - 2.0).coerceIn(0.0, 3.0) * 0.9 // cabin fever
        a.kind == "groceries" -> if (s.pantry < 2) 4.0 else if (s.pantry < 4) 1.0 else -2.0
        a.kind in setOf("web", "library", "museum") && s.facts.size < 40 -> 1.0
        a.kind == "zoo" -> 1.0
        a.kind == "go" && isWorkday(t) && hour < 17 && hour >= 7 -> -1.0
        else -> 0.0
    }

    private fun wakeMinute(t: Long): Int {
        // wake for the *next* morning
        val z = zdt(t)
        val next = if (z.hour >= 12) z.plusDays(1) else z
        val workday = next.dayOfWeek !in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        return if (workday) 7 * 60 + 15 else 9 * 60
    }

    private fun workAct(minutes: Int) = act("work", "working at Moonpetal Florals, arranging flowers and helping customers", max(5, minutes), joy = 4.0)
        .eff(Need.SOCIAL to 6.0 * minutes / 60, Need.FUN to 3.0 * minutes / 60, Need.ENERGY to -1.0 * minutes / 60, Need.COMFORT to 1.0 * minutes / 60)

    private fun goTo(dest: Place, joy: Double = 0.0): Act {
        val (mins, tram, cost) = WorldGen.travel(here(), dest)
        val how = if (tram) "riding the sky-tram to" else "walking to"
        val novelty = if (dest.id !in s.visited) 1.6 else 0.0
        val attraction = when (dest.type) {
            "zoo", "aquarium" -> 2.5
            "museum", "cinema", "mall", "spa", "theater", "beach", "garden", "observatory" -> 1.5
            else -> 0.0
        }
        return act("go", "$how ${dest.name} in ${WorldGen.districtName(dest.district)}", mins, cost = cost, joy = joy + novelty + attraction,
            qKey = "visit:${dest.type}", payload = dest.id.toString())
            .eff(Need.FUN to if (tram) 3.0 else 2.0, Need.COMFORT to -2.0, Need.ENERGY to -mins * 0.05)
    }

    private fun homeActs(out: MutableList<Act>, t: Long, r: Rng, hour: Int, night: Boolean) {
        if (need(Need.BLADDER) < 75) out += act("toilet", "using the bathroom", 4, "bathroom").eff(Need.BLADDER to 100.0)
        if (need(Need.HYGIENE) < 70) out += act("shower", "taking a warm shower", 15, "bathroom", joy = 2.0).eff(Need.HYGIENE to 100.0, Need.COMFORT to 10.0)
        if (need(Need.HYGIENE) < 60 || need(Need.COMFORT) < 40) out += act("bath", "soaking in a bubble bath with a rain-scented candle", 40, "bathroom", joy = 6.0)
            .eff(Need.HYGIENE to 100.0, Need.COMFORT to 40.0, Need.FUN to 10.0)
        if (s.pantry > 0 && need(Need.HUNGER) < 75 && !night) {
            val (recipe, h) = r.pick(Lore.homeRecipes)
            out += act("cook", "cooking $recipe in her little kitchen", 35, "kitchen", joy = 5.0, qKey = "cook", payload = recipe)
                .eff(Need.HUNGER to h.toDouble(), Need.THIRST to 10.0, Need.FUN to 6.0, Need.HYGIENE to -3.0)
        }
        for ((id, _) in s.inventory.entries.toList().take(4)) {
            val f = Lore.pantryItems.firstOrNull { it.id == id } ?: continue
            if (f.id == "teabags") {
                out += act("drink", "making a cup of moonberry tea", 8, "kitchen", joy = 5.0, qKey = "tea").eff(Need.THIRST to 40.0, Need.COMFORT to 10.0, Need.BLADDER to -12.0)
            } else if (need(Need.HUNGER) < 80 || need(Need.THIRST) < 70) out += act("snack", "snacking on ${f.name}", 6, "kitchen", joy = f.joy.toDouble(), qKey = "food:${f.id}", payload = f.id)
                .eff(Need.HUNGER to f.hunger.toDouble(), Need.THIRST to f.thirst.toDouble(), Need.BLADDER to -f.thirst * 0.3)
        }
        if (need(Need.THIRST) < 80) out += act("drink", "drinking a glass of water", 2, "kitchen", qKey = "water").eff(Need.THIRST to 40.0, Need.BLADDER to -12.0)
        out += act("couch", "curled up on the couch with a blanket", 30, "living room", joy = 3.0).eff(Need.COMFORT to 25.0, Need.ENERGY to 3.0)
        val show = WorldGen.show(r.nextLong(), movie = r.chance(0.3f))
        val isMovie = show.minutes > 90
        out += act("tv", "watching \"${show.title}\" (${show.genre}) on ${show.channel} from the couch", show.minutes, "living room",
            joy = 4.0 + WorldGen.showAffinity(show.genre) / 2.0, qKey = "tv:${show.genre}",
            payload = "\"${show.title}\", a ${show.genre}${if (isMovie) " film" else if (show.genre.endsWith("show")) "" else " show"} — ${show.blurb}")
            .eff(Need.FUN to 15.0 + WorldGen.showAffinity(show.genre) * 2.0 + if (isMovie) 10.0 else 0.0, Need.COMFORT to 15.0)
        out += act("phone", "scrolling through ${Lore.SOCIAL_APP} on her phone", 15, "bedroom", joy = 3.0, payload = WorldGen.feedPost(r.nextLong()))
            .eff(Need.FUN to 8.0, Need.SOCIAL to 8.0)
        val seed = r.nextLong() and 0xffffffffL
        val art = WorldGen.article(seed)
        out += act("web", "browsing ${Lore.NETWORK} on her laptop, reading \"${art.title}\" on ${art.site}", 20 + r.nextInt(20), "living room",
            joy = 4.0, qKey = "web:${art.category}", payload = seed.toString())
            .eff(Need.FUN to 10.0)
        s.possessions.filter { it.contains("novel") || it.contains("book") || it.contains("collection") || it.contains("guide") }.randomOrNull(r)?.let {
            out += act("read", "reading ${it.removePrefix("a ")} in bed", 40, "bedroom", joy = 6.0, qKey = "read").eff(Need.FUN to 18.0, Need.COMFORT to 12.0)
        }
        out += act("plants", "watering her lantern-lilies on the balcony", 10, "balcony", joy = 4.0).eff(Need.FUN to 5.0, Need.COMFORT to 5.0)
        out += act("draw", "sketching ${r.pick(listOf("the canal outside her window", "a hummingfox from memory", "flowers from the shop", "a dreamy outfit idea"))}", 40, "living room", joy = 6.0)
            .eff(Need.FUN to 18.0, Need.ENERGY to -2.0)
        out += act("sing", "singing along to '${r.pick(Lore.songs)}' while dancing around the flat", 15, "living room", joy = 7.0).eff(Need.FUN to 14.0, Need.ENERGY to -3.0)
        if (need(Need.COMFORT) < 60) out += act("tidy", "tidying up the flat and lighting a candle", 25, "living room", joy = 2.0).eff(Need.COMFORT to 25.0, Need.ENERGY to -3.0)
        out += act("journal", "writing in her pastel journal", 20, "bedroom", joy = 5.0).eff(Need.FUN to 8.0, Need.COMFORT to 8.0)
        if (s.possessions.any { listOf("dress", "skirt", "cardigan", "scarf", "beret", "sneakers", "boots").any { w -> it.contains(w) } })
            out += act("dressup", "trying on outfits in front of the mirror", 20, "bedroom", joy = 6.0).eff(Need.FUN to 14.0)
        if (s.possessions.any { it.contains("yarn") || it.contains("crochet") || it.contains("bead") })
            out += act("craft", "crocheting something cute", 45, "living room", joy = 6.0).eff(Need.FUN to 16.0, Need.COMFORT to 6.0)
        if ((hour >= 20 || hour < 2) && clearSky(t)) out += act("stargaze", "stargazing from the balcony", 25, "balcony", joy = 8.0).eff(Need.FUN to 15.0, Need.COMFORT to 8.0)

        // going out (not at night)
        if (hour in 7..20) {
            for (dest in destinations(r, t)) out += goTo(dest, joy = 2.0)
        }
    }

    private fun <T> List<T>.randomOrNull(r: Rng): T? = if (isEmpty()) null else this[r.nextInt(size)]

    /** Places worth going: needs-driven, favourites, and somewhere new (exploration). */
    private fun destinations(r: Rng, t: Long): List<Place> {
        val hour = minuteOfDay(t) / 60
        val open = WorldGen.places.filter { it.id > 1 && it.isOpen(hour) && it.type != "home" }
        val near = open.sortedBy { WorldGen.distance(here(), it) }
        val picks = LinkedHashSet<Place>()
        if (need(Need.HUNGER) < 60) open.filter { it.type in setOf("cafe", "restaurant", "bakery", "mallfood", "teahouse") }.randomOrNull(r)?.let { picks += it }
        if (s.pantry < 2 || s.inventory.isEmpty()) near.firstOrNull { it.type == "grocery" }?.let { picks += it }
        near.take(40).filter { it.id !in s.visited }.randomOrNull(r)?.let { picks += it }
        open.filter { it.id !in s.visited }.randomOrNull(r)?.let { picks += it }
        val fav = s.visitCounts.entries.sortedByDescending { it.value }.take(5).mapNotNull { WorldGen.byId[it.key] }.filter { it.isOpen(hour) && it.id > 1 }
        fav.randomOrNull(r)?.let { picks += it }
        open.filter { it.type in setOf("zoo", "aquarium", "garden", "park", "beach", "museum", "mall", "cinema") }.randomOrNull(r)?.let { picks += it }
        return picks.take(5)
    }

    private fun outActs(out: MutableList<Act>, t: Long, r: Rng, p: Place, hour: Int) {
        val open = p.isOpen(hour)
        val foodsHere = (Lore.foods + Lore.pantryItems).filter { (p.type in it.soldAt && p.type != "grocery") || (p.type == "zoo" && "zoo" in it.soldAt) }
            .filter { f -> if (f.kind == "drink") need(Need.THIRST) < 75 else need(Need.HUNGER) < (if (f.kind == "sweet") 85 else 70) }
        if (open) {
            foodsHere.shuffledWith(r).take(3).forEach { f ->
                val meal = f.kind != "drink"
                out += act("eat_out", "${if (meal) "eating" else "sipping"} ${f.name} at ${p.name}", if (f.kind == "meal") 30 else 15,
                    joy = f.joy.toDouble(), cost = f.price, qKey = "food:${f.id}", payload = f.name)
                    .eff(Need.HUNGER to f.hunger.toDouble(), Need.THIRST to f.thirst.toDouble(), Need.SOCIAL to 4.0, Need.BLADDER to -f.thirst * 0.3, Need.COMFORT to 8.0)
            }
            when (p.type) {
                "grocery" -> {
                    val snacks = Lore.pantryItems.shuffledWith(r).take(2)
                    val cost = 14 + snacks.sumOf { it.price }
                    out += act("groceries", "doing her grocery shopping at ${p.name}", 20, joy = 2.0, cost = cost, payload = snacks.joinToString("|") { it.id })
                        .eff(Need.COMFORT to 2.0)
                }
                "zoo", "aquarium" -> {
                    val cr = WorldGen.creaturesAt(p).randomOrNull(r)
                    if (cr != null) out += act("zoo", "watching the ${cr.name}s at ${p.name}", 40, joy = 9.0, qKey = "zoo", payload = cr.id)
                        .eff(Need.FUN to 25.0, Need.ENERGY to -4.0)
                }
                "museum", "gallery", "observatory" -> out += act("museum", "exploring the exhibits at ${p.name}", 50, joy = 6.0, qKey = "museum").eff(Need.FUN to 18.0, Need.ENERGY to -4.0)
                "library", "bookshop" -> out += act("library", "browsing books at ${p.name}", 40, joy = 6.0, qKey = "library").eff(Need.FUN to 15.0, Need.COMFORT to 8.0)
                "cinema" -> {
                    val m = WorldGen.show(r.nextLong(), movie = true)
                    out += act("movie", "watching \"${m.title}\" (${m.genre}) at ${p.name}", m.minutes, cost = 9, joy = 6.0 + WorldGen.showAffinity(m.genre) / 2.0,
                        qKey = "movie:${m.genre}", payload = "\"${m.title}\", a ${m.genre} film — ${m.blurb}")
                        .eff(Need.FUN to 25.0 + WorldGen.showAffinity(m.genre) * 2.0, Need.SOCIAL to 5.0)
                }
                "arcade" -> out += act("arcade", "playing claw machines and rhythm games at ${p.name}", 40, cost = 5, joy = 7.0).eff(Need.FUN to 25.0, Need.ENERGY to -5.0)
                "spa" -> out += act("spa", "relaxing in the warm baths at ${p.name}", 60, cost = 12, joy = 8.0).eff(Need.HYGIENE to 60.0, Need.COMFORT to 45.0, Need.ENERGY to 10.0)
                "theater" -> out += act("theater", "watching a show at ${p.name}", 120, cost = 18, joy = 9.0).eff(Need.FUN to 35.0, Need.SOCIAL to 8.0)
                "plaza", "spot", "landmark" -> out += act("people_watch", "people-watching at ${p.name}", 25, joy = 4.0).eff(Need.FUN to 8.0, Need.SOCIAL to 8.0, Need.COMFORT to 6.0)
                "temple" -> out += act("stroll", "lighting a lantern at ${p.name}", 20, joy = 5.0, qKey = "temple").eff(Need.COMFORT to 20.0)
            }
            val shop = Lore.shopTypes.firstOrNull { it.type == p.type }
            if (shop != null || p.type in setOf("mall", "market", "florist", "sweets", "bookshop")) {
                out += act("browse", "browsing at ${p.name}", 20, joy = 4.0, qKey = "browse:${p.type}").eff(Need.FUN to 10.0)
                shop?.goods?.shuffledWith(r)?.take(2)?.forEach { (item, price) ->
                    if (s.money - price > 90 && item !in s.possessions) {
                        out += act("buy", "buying $item at ${p.name}", 8, joy = 7.0 + (s.q["buy"] ?: 0.0), cost = price, qKey = "buy", payload = item)
                            .eff(Need.FUN to 12.0)
                    }
                }
            }
        }
        if (p.type in setOf("park", "garden", "walk", "trail", "beach", "viewpoint", "spot", "zoo")) {
            val cr = if (r.chance(0.5f)) WorldGen.creaturesAt(p).randomOrNull(r) else null
            out += act("stroll", "taking a slow walk around ${p.name}", 30, joy = 6.0, qKey = "stroll:${p.type}", payload = cr?.id ?: "")
                .eff(Need.FUN to 14.0, Need.COMFORT to 6.0, Need.ENERGY to -3.0)
        }
        out += act("phone", "checking ${Lore.SOCIAL_APP} on a bench", 10, joy = 2.0, payload = WorldGen.feedPost(r.nextLong())).eff(Need.SOCIAL to 6.0, Need.FUN to 4.0)
        if (need(Need.BLADDER) < 70) out += act("public_toilet", "using the restroom at ${p.name}", 5).eff(Need.BLADDER to 100.0)
        // move on
        out += goTo(home)
        for (dest in destinations(r, t).take(3)) if (dest.id != p.id) out += goTo(dest, joy = 1.0)
    }

    private fun <T> List<T>.shuffledWith(r: Rng): List<T> {
        val l = toMutableList()
        for (i in l.size - 1 downTo 1) { val j = r.nextInt(i + 1); val x = l[i]; l[i] = l[j]; l[j] = x }
        return l
    }

    // ------------------------------------------------------------------ messages + descriptions

    private fun composeMessage(t: Long, r: Rng): String {
        val p = here()
        val last = s.log.lastOrNull { it.icon in setOf("🐾", "✨", "🛍️", "💰", "🎬", "📺", "💻", "🍽️") }
        val bit = when (last?.icon) {
            "🐾" -> "I just saw ${last.text.substringAfter("Saw a ").substringAfter("Watched a ").substringBefore(" for the first").substringBefore(" —")}!! It was so cute~"
            "✨" -> "I found a new place today — ${last.text.substringAfter("Discovered ").substringBefore(" —")}! ✨"
            "🛍️" -> "I treated myself to ${last.text.substringAfter("Bought ").substringBefore(" for")} hehe"
            "💰" -> "It's pay day!! 💰 I feel rich (for a day, lol)"
            "🎬", "📺" -> "I just finished watching ${last.text.substringAfter("watching ").removeSuffix(".")}, have you seen it?"
            "💻" -> "I was reading ${last.text.substringAfter("Read ").substringBefore(" on ")} on ${Lore.NETWORK}, it was so interesting!"
            "🍽️" -> "I just had ${last.text.substringAfter("Had ").substringBefore(" at ")}, so yummy~"
            else -> null
        }
        val where = if (s.location == WorldGen.HOME_ID) "I'm at home ${r.pick(listOf("on the couch", "in my pyjamas", "with a cup of tea"))}"
        else "I'm at ${p.name}"
        val opener = r.pick(listOf("Hiii~", "Hey you! 💗", "Psst…", "Heyy,", "Hello hello!"))
        val ask = r.pick(listOf("What are you up to?", "I was thinking about you. How's your day?", "Are you busy? I'm a little bored…", "Talk to me when you can? 🥺"))
        return listOfNotNull(opener, "$where.", bit, ask).joinToString(" ")
    }

    /** Can she text right now? Asleep, working or in the bath means she'll reply later. */
    fun availability(now: Long): Availability {
        val a = s.current ?: return Availability(true, "Online")
        val left = a.end - now
        return when (a.kind) {
            "sleep" -> Availability(false, "Asleep 💤", a.end)
            "work" -> Availability(false, "At work 💐", a.end)
            "shower", "bath", "spa" -> Availability(false, if (a.kind == "spa") "At the bathhouse ♨️" else "In the bath 🛁", a.end)
            "movie", "theater" -> if (left < 150 * MIN) Availability(false, if (a.kind == "movie") "At the cinema 🎬" else "At the theatre 🎭", a.end) else Availability(true, "Online")
            "nap" -> Availability(false, "Napping 😴", a.end)
            else -> Availability(true, "Online")
        }
    }

    /** Short natural description of what she's doing, for the chat model and the UI. */
    fun describeNow(now: Long): String {
        val a = s.current
        val p = here()
        val where = if (s.location == WorldGen.HOME_ID) "at home${if (s.room.isNotBlank()) " (${s.room})" else ""}" else "at ${p.name} in ${WorldGen.districtName(p.district)}"
        return if (a == null) "relaxing $where" else when (a.kind) {
            "go" -> a.label
            else -> "${a.label} ($where)"
        }
    }

    fun feelings(): String {
        val low = Need.entries.filter { need(it) < 35 }.map {
            when (it) {
                Need.HUNGER -> "hungry"; Need.THIRST -> "thirsty"; Need.ENERGY -> "sleepy"; Need.BLADDER -> "needs the bathroom"
                Need.HYGIENE -> "wants a bath"; Need.FUN -> "bored"; Need.SOCIAL -> "lonely"; Need.COMFORT -> "uncomfortable"
            }
        }
        return if (low.isEmpty()) "content" else low.joinToString(", ")
    }

    /** Compact life context for the chat prompt (~60-90 tokens). */
    fun chatContext(now: Long): String {
        val z = zdt(now)
        val day = z.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
        val time = "%s %02d:%02d".format(day, z.hour, z.minute)
        val recent = s.log.filter { it.icon !in setOf("💭", "•", "🚻") }.takeLast(3).joinToString("; ") { it.text.take(90) }
        val asleep = s.current?.kind == "sleep"
        return buildString {
            append("It's $time, ${weather(now)}. ")
            if (asleep) append("You're in bed. ")
            else append("Right now you are ${describeNow(now)}. ")
            append("You feel ${feelings()}; you have ${s.money} ${Lore.CURRENCY}. ")
            if (recent.isNotBlank()) append("Earlier: $recent.")
        }
    }

    fun nextPayday(now: Long): String {
        val z = zdt(now)
        var d = z
        while (d.dayOfWeek != DayOfWeek.FRIDAY) d = d.plusDays(1)
        return if (d.toLocalDate() == z.toLocalDate()) (if (z.hour >= 17) "today (paid)" else "today at 17:00") else d.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
    }

    fun progress(now: Long): Float = s.current?.let { a ->
        ((now - a.start).toFloat() / (a.end - a.start).coerceAtLeast(1)).coerceIn(0f, 1f)
    } ?: 0f

    /** Best liked things she has learned from rewards. */
    fun favourites(n: Int = 6): List<Pair<String, Double>> =
        s.q.entries.filter { it.key !in setOf("payday", "idle", "toilet", "public_toilet", "sleep", "nap", "water", "shower", "lunch", "work", "message") }.sortedByDescending { it.value }.take(n).map { prettyKey(it.key) to it.value }

    fun prettyKey(k: String): String = when {
        k.startsWith("food:") -> (Lore.foods + Lore.pantryItems).firstOrNull { it.id == k.removePrefix("food:") }?.name ?: k
        k.startsWith("visit:") -> "visiting ${WorldGen.label(k.removePrefix("visit:"))}s"
        k.startsWith("tv:") -> "watching ${k.removePrefix("tv:")} shows"
        k.startsWith("movie:") -> "${k.removePrefix("movie:")} films at the cinema"
        k.startsWith("web:") -> "reading about ${k.removePrefix("web:")} online"
        k.startsWith("stroll:") -> "walks in ${WorldGen.label(k.removePrefix("stroll:"))}s"
        k.startsWith("browse:") -> "browsing ${WorldGen.label(k.removePrefix("browse:"))}s"
        else -> when (k) {
            "cook" -> "cooking at home"; "tea" -> "moonberry tea"; "zoo" -> "visiting creatures"; "buy" -> "shopping"
            "sing" -> "singing"; "draw" -> "drawing"; "journal" -> "journaling"; "stargaze" -> "stargazing"; "bath" -> "bubble baths"
            "phone" -> "scrolling ${Lore.SOCIAL_APP}"; "couch" -> "cosy couch time"; "museum" -> "museums"; "library" -> "books and libraries"
            "work" -> "her job at the florist"; "message" -> "texting you"; "plants" -> "her balcony plants"
            else -> k
        }
    }
}
