package com.harlequinxd.liarah.data

import android.content.Context

/** Small key/value state: relationship progress, settings and onboarding. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("liarah", Context.MODE_PRIVATE)

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) = sp.edit().putBoolean("onboarded", v).apply()

    var userName: String
        get() = sp.getString("userName", "") ?: ""
        set(v) = sp.edit().putString("userName", v).apply()

    /** User confirmed they are 18+. Romance can only ever unlock when this is true. */
    var isAdult: Boolean
        get() = sp.getBoolean("isAdult", false)
        set(v) = sp.edit().putBoolean("isAdult", v).apply()

    var romanceEnabled: Boolean
        get() = isAdult && sp.getBoolean("romance", true)
        set(v) = sp.edit().putBoolean("romance", v).apply()

    // ---- relationship ----
    var affection: Int
        get() = sp.getInt("affection", 20)
        set(v) = sp.edit().putInt("affection", v.coerceIn(0, 1000)).apply()

    var confessed: Boolean
        get() = sp.getBoolean("confessed", false)
        set(v) = sp.edit().putBoolean("confessed", v).apply()

    var stageIndex: Int
        get() = sp.getInt("stage", 0)
        set(v) = sp.edit().putInt("stage", v).apply()

    var mood: String
        get() = sp.getString("mood", "HAPPY") ?: "HAPPY"
        set(v) = sp.edit().putString("mood", v).apply()

    var dailyGain: Int
        get() = if (sp.getLong("gainDay", 0) == today()) sp.getInt("dailyGain", 0) else 0
        set(v) = sp.edit().putInt("dailyGain", v).putLong("gainDay", today()).apply()

    var discoveredLikes: Set<String>
        get() = sp.getStringSet("discLikes", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("discLikes", HashSet(v)).apply()

    var discoveredDislikes: Set<String>
        get() = sp.getStringSet("discDislikes", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("discDislikes", HashSet(v)).apply()

    var lastSeen: Long
        get() = sp.getLong("lastSeen", 0)
        set(v) = sp.edit().putLong("lastSeen", v).apply()

    var userMessageCount: Int
        get() = sp.getInt("userMsgs", 0)
        set(v) = sp.edit().putInt("userMsgs", v).apply()

    /** Liarah's running memory of "our story so far". */
    var storySummary: String
        get() = sp.getString("summary", "") ?: ""
        set(v) = sp.edit().putString("summary", v).apply()

    /** Snapshot of notes baked into the system prompt (refreshed occasionally to keep the KV cache warm). */
    var memorySnapshot: String
        get() = sp.getString("memSnap", "") ?: ""
        set(v) = sp.edit().putString("memSnap", v).apply()

    var snapshotAtMessage: Int
        get() = sp.getInt("memSnapAt", -100)
        set(v) = sp.edit().putInt("memSnapAt", v).apply()

    // ---- life simulation ----
    var lifeMessages: Boolean
        get() = sp.getBoolean("lifeMsgs", true)
        set(v) = sp.edit().putBoolean("lifeMsgs", v).apply()

    var lifeLlmChoices: Boolean
        get() = sp.getBoolean("lifeLlm", true)
        set(v) = sp.edit().putBoolean("lifeLlm", v).apply()

    /** What she knows about her world (baked into the system prompt with the memory snapshot). */
    var worldSnapshot: String
        get() = sp.getString("worldSnap", "") ?: ""
        set(v) = sp.edit().putString("worldSnap", v).apply()

    var notifiedUnreadId: Long
        get() = sp.getLong("notifUnread", -1)
        set(v) = sp.edit().putLong("notifUnread", v).apply()

    // ---- roleplay ----
    /** Off (default) = you're texting her. On = she's right there with you (*actions*, scenes). */
    var roleplayMode: Boolean
        get() = sp.getBoolean("roleplay", false)
        set(v) = sp.edit().putBoolean("roleplay", v).apply()

    var scene: String
        get() = sp.getString("scene", "") ?: ""
        set(v) = sp.edit().putString("scene", v).apply()

    var extraPersona: String
        get() = sp.getString("extraPersona", "") ?: ""
        set(v) = sp.edit().putString("extraPersona", v).apply()

    // ---- model + generation ----
    var modelPath: String
        get() = sp.getString("modelPath", "") ?: ""
        set(v) = sp.edit().putString("modelPath", v).apply()

    var downloadId: Long
        get() = sp.getLong("dlId", -1)
        set(v) = sp.edit().putLong("dlId", v).apply()

    var downloadModelId: String
        get() = sp.getString("dlModel", "") ?: ""
        set(v) = sp.edit().putString("dlModel", v).apply()

    var temperature: Float
        get() = sp.getFloat("temp", 0.85f)
        set(v) = sp.edit().putFloat("temp", v).apply()

    var maxReplyTokens: Int
        get() = sp.getInt("maxTokens", 320)
        set(v) = sp.edit().putInt("maxTokens", v).apply()

    var threads: Int
        get() = sp.getInt("threads", defaultThreads())
        set(v) = sp.edit().putInt("threads", v).apply()

    var contextSize: Int
        get() = sp.getInt("ctx", 4096)
        set(v) = sp.edit().putInt("ctx", v).apply()

    var llmNotes: Boolean
        get() = sp.getBoolean("llmNotes", true)
        set(v) = sp.edit().putBoolean("llmNotes", v).apply()

    fun resetRelationship() {
        sp.edit()
            .remove("affection").remove("confessed").remove("stage").remove("mood")
            .remove("dailyGain").remove("gainDay").remove("discLikes").remove("discDislikes")
            .remove("userMsgs").remove("summary").remove("memSnap").remove("memSnapAt")
            .remove("lastSeen").remove("scene")
            .apply()
    }

    companion object {
        fun today(): Long = System.currentTimeMillis() / 86_400_000L
        fun defaultThreads(): Int {
            val cores = Runtime.getRuntime().availableProcessors()
            // big + mid cores only; little cores slow token generation down
            return (cores / 2).coerceIn(2, 4)
        }
    }
}
