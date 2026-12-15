package com.harlequinxd.liarah.world

/** Converts [LifeState] to/from JSON. */
object LifeStore {

    private fun actToMap(a: Act) = mapOf(
        "kind" to a.kind, "label" to a.label, "minutes" to a.minutes, "place" to a.place, "room" to a.room,
        "effects" to a.effects.toList(), "cost" to a.cost, "joy" to a.joy, "qKey" to a.qKey, "payload" to a.payload,
        "start" to a.start, "end" to a.end,
    )

    private fun actFrom(m: Map<String, Any?>): Act {
        val eff = DoubleArray(Need.entries.size)
        m.list("effects").forEachIndexed { i, v -> if (i < eff.size) eff[i] = (v as? Number)?.toDouble() ?: 0.0 }
        return Act(
            m.str("kind"), m.str("label"), m.int("minutes"), m.int("place"), m.str("room"), eff, m.int("cost"), m.dbl("joy"),
            m.str("qKey"), m.str("payload"), m.long("start"), m.long("end"),
        )
    }

    fun toJson(s: LifeState): String = MiniJson.write(
        mapOf(
            "v" to 1,
            "simTime" to s.simTime, "needs" to s.needs.toList(), "money" to s.money, "pantry" to s.pantry,
            "inventory" to s.inventory, "possessions" to s.possessions, "location" to s.location, "room" to s.room,
            "current" to s.current?.let { actToMap(it) }, "hoursWorkedWeek" to s.hoursWorkedWeek, "lastPaidWeek" to s.lastPaidWeek,
            "lastRentMonth" to s.lastRentMonth, "visited" to s.visited.toList(),
            "visitCounts" to s.visitCounts.mapKeys { it.key.toString() }, "creaturesSeen" to s.creaturesSeen.toList(),
            "facts" to s.facts.map { listOf(it.ts, it.text, it.source) },
            "reading" to s.reading.map { listOf(it.first, it.second) }, "watched" to s.watched.map { listOf(it.first, it.second) },
            "q" to s.q, "lifetimeReward" to s.lifetimeReward, "todayReward" to s.todayReward, "rewardDay" to s.rewardDay,
            "lastUserChat" to s.lastUserChat, "lastMessagedUser" to s.lastMessagedUser, "outbox" to s.outbox, "thought" to s.thought,
            "counter" to s.counter, "log" to s.log.map { listOf(it.ts, it.icon, it.text, it.big) },
            "messagingEnabled" to s.messagingEnabled, "userName" to s.userName, "recent" to s.recent, "arrivedAt" to s.arrivedAt,
        )
    )

    @Suppress("UNCHECKED_CAST")
    fun fromJson(json: String?): LifeState {
        val s = LifeState()
        if (json.isNullOrBlank()) return s
        val m = runCatching { MiniJson.parse(json) as Map<String, Any?> }.getOrNull() ?: return s
        s.simTime = m.long("simTime")
        m.list("needs").forEachIndexed { i, v -> if (i < s.needs.size) s.needs[i] = (v as? Number)?.toDouble() ?: 70.0 }
        s.money = m.int("money", 350)
        s.pantry = m.int("pantry", 4)
        m.obj("inventory").forEach { (k, v) -> s.inventory[k] = (v as? Number)?.toInt() ?: 0 }
        m.list("possessions").forEach { s.possessions += it.toString() }
        s.location = m.int("location")
        s.room = m.str("room")
        (m["current"] as? Map<String, Any?>)?.let { s.current = actFrom(it) }
        s.hoursWorkedWeek = m.dbl("hoursWorkedWeek")
        s.lastPaidWeek = m.int("lastPaidWeek", -1)
        s.lastRentMonth = m.int("lastRentMonth", -1)
        m.list("visited").forEach { (it as? Number)?.let { n -> s.visited += n.toInt() } }
        m.obj("visitCounts").forEach { (k, v) -> s.visitCounts[k.toInt()] = (v as? Number)?.toInt() ?: 0 }
        m.list("creaturesSeen").forEach { s.creaturesSeen += it.toString() }
        m.list("facts").forEach { (it as? List<Any?>)?.let { f -> s.facts += Fact((f[0] as Number).toLong(), f[1].toString(), f[2].toString()) } }
        m.list("reading").forEach { (it as? List<Any?>)?.let { f -> s.reading += (f[0] as Number).toLong() to f[1].toString() } }
        m.list("watched").forEach { (it as? List<Any?>)?.let { f -> s.watched += (f[0] as Number).toLong() to f[1].toString() } }
        m.obj("q").forEach { (k, v) -> s.q[k] = (v as? Number)?.toDouble() ?: 0.0 }
        s.lifetimeReward = m.dbl("lifetimeReward")
        s.todayReward = m.dbl("todayReward")
        s.rewardDay = m.long("rewardDay")
        s.lastUserChat = m.long("lastUserChat")
        s.lastMessagedUser = m.long("lastMessagedUser")
        m.list("outbox").forEach { s.outbox += it.toString() }
        s.thought = m.str("thought")
        s.counter = m.long("counter", 1)
        m.list("log").forEach { (it as? List<Any?>)?.let { e -> s.log += LifeEvent((e[0] as Number).toLong(), e[1].toString(), e[2].toString(), e[3] == true) } }
        s.messagingEnabled = m.bool("messagingEnabled", true)
        s.userName = m.str("userName")
        m.list("recent").forEach { s.recent += it.toString() }
        s.arrivedAt = m.long("arrivedAt")
        return s
    }
}
