package com.harlequinxd.liarah.brain

import com.harlequinxd.liarah.data.LiarahDb
import com.harlequinxd.liarah.data.Message
import com.harlequinxd.liarah.data.Prefs
import com.harlequinxd.liarah.engine.ChatTurn
import com.harlequinxd.liarah.engine.LlamaEngine
import com.harlequinxd.liarah.engine.ModelFamily
import com.harlequinxd.liarah.engine.SamplingParams
import java.util.Calendar

data class ReplyResult(
    val userMessage: Message,
    val reply: Message?,
    val reaction: HeartReaction,
    val oldStage: Stage,
    val newStage: Stage,
    val error: String? = null,
)

/**
 * Everything Liarah "is": builds prompts from persona + memories + relationship state,
 * talks to the model, cleans her replies, updates affection and keeps her notebook.
 */
class LiarahBrain(
    private val db: LiarahDb,
    private val prefs: Prefs,
    private val engine: LlamaEngine,
    /** What she's doing in her simulated life right now (null if unavailable). */
    private val lifeContext: () -> String? = { null },
    /** Short summary of what she knows/loves in her world, for the system prompt. */
    private val worldKnowledge: () -> String = { "" },
) {
    companion object {
        private const val THINK_OFF = "<think>\n\n</think>\n\n"
        private const val SUMMARY_TRIGGER = 36
        private const val SUMMARY_BATCH = 16
        private const val NOTES_EVERY = 4
        private const val SNAPSHOT_EVERY = 16
    }

    /** First message id still inside the model's window (older ones live on in the story summary). */
    private var windowStartId: Long = 0

    fun stage(): Stage = Stage.forAffection(prefs.affection, prefs.romanceEnabled, prefs.confessed)

    private val userName get() = prefs.userName.ifBlank { "you" }

    // ------------------------------------------------------------------ prompt

    private fun timeOfDay(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "morning"
        in 12..16 -> "afternoon"
        in 17..20 -> "evening"
        in 21..23 -> "late at night"
        else -> "the middle of the night"
    }

    private fun hintFor(reaction: HeartReaction, stage: Stage, extra: String?): String = buildString {
        append("(Private note for Liarah, never mention or repeat it: ")
        val life = runCatching { lifeContext() }.getOrNull()
        if (!life.isNullOrBlank()) append(life).append(" ") else append("it's ").append(timeOfDay()).append(". ")
        append("Emotionally you feel ").append(reaction.mood.promptHint)
        append("; bond: ").append(stage.title)
        if (reaction.feeling.isNotBlank()) append("; ").append(reaction.feeling)
        if (!extra.isNullOrBlank()) append("; ").append(extra)
        append(".)")
    }

    fun refreshSnapshot() {
        val notes = db.notes()
        val lines = NoteTaker.categoryOrder.flatMap { cat ->
            notes.filter { it.category == cat }.take(if (cat == "about") 10 else 6).map { "- ${it.text}" }
        }.take(32)
        prefs.memorySnapshot = lines.joinToString("\n")
        prefs.worldSnapshot = runCatching { worldKnowledge() }.getOrDefault("")
        prefs.snapshotAtMessage = prefs.userMessageCount
    }

    private fun systemPrompt(stage: Stage) = Persona.systemPrompt(
        userName = prefs.userName,
        stage = stage,
        romanceEnabled = prefs.romanceEnabled,
        memorySnapshot = prefs.memorySnapshot,
        storySummary = prefs.storySummary,
        scene = prefs.scene,
        extraPersona = prefs.extraPersona,
        worldSnapshot = prefs.worldSnapshot,
        roleplay = prefs.roleplayMode,
    )

    private fun turnsFor(messages: List<Message>, family: ModelFamily): List<ChatTurn> =
        messages.filter { it.role != "event" && !it.summarized && it.id >= windowStartId }.map { m ->
            if (m.role == "user") {
                ChatTurn("user", if (m.hint.isNullOrBlank()) m.content else m.content + "\n\n" + m.hint)
            } else {
                ChatTurn("assistant", if (family == ModelFamily.QWEN) THINK_OFF + m.content else m.content)
            }
        }

    private suspend fun buildPrompt(stage: Stage, maxTokens: Int): String {
        val family = engine.family
        val budget = (engine.contextSize.takeIf { it > 0 } ?: prefs.contextSize) - maxTokens - 96
        val all = db.messages()
        val sys = ChatTurn("system", systemPrompt(stage))

        suspend fun render(): String {
            val p = engine.format(listOf(sys) + turnsFor(all, family), addAssistant = true)
            return if (family == ModelFamily.QWEN) p + THINK_OFF else p
        }

        var prompt = render()
        if (engine.countTokens(prompt) <= budget) return prompt

        // Over budget: slide the window forward in one big step (to ~65%) so the
        // cached prefix stays valid for many turns instead of shifting every message.
        val live = all.filter { it.role != "event" && !it.summarized && it.id >= windowStartId }
        var idx = 0
        while (idx < live.size - 2) {
            idx += 2
            windowStartId = live[idx].id
            prompt = render()
            if (engine.countTokens(prompt) <= budget * 65 / 100) break
        }
        return prompt
    }

    // ------------------------------------------------------------------ replies

    private val stopMarkers: List<String>
        get() = listOf("\n$userName:", "\nUser:", "\nuser:", "\nYou:", "<|im_end|>", "<|eot_id|>", "<|im_start|>", "<end_of_turn>", "(Private note")

    fun cleanReply(raw: String): String {
        var s = raw
        s = s.replace(Regex("(?s)<think>.*?</think>"), "")
        if (s.contains("<think>")) s = s.substringBefore("<think>")
        for (m in stopMarkers) if (s.contains(m)) s = s.substringBefore(m)
        s = s.replace(Regex("<\\|[^|>]{1,30}\\|>"), "")
        s = s.trim().removePrefix("Liarah:").removePrefix("**Liarah:**").trim()
        if (!prefs.roleplayMode) {
            s = s.replace(Regex("\\*[^*\\n]{1,200}\\*"), "").replace(Regex("[ \\t]{2,}"), " ")
            s = s.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
        }
        s = s.replace(Regex("\n{3,}"), "\n\n")
        return s.trim()
    }

    private fun shouldStop(raw: String): Boolean = stopMarkers.any { raw.contains(it) }

    /**
     * Handles one user message end to end. [onStream] receives her cleaned reply as it grows.
     */
    /** The heart reaction to the newest unread message (used when she finally replies). */
    private var pendingReaction: HeartReaction? = null

    /**
     * Step 1 — a text arrives. Her heart reacts and she takes notes instantly, but she
     * may not *read* it yet (asleep, at work…). Returns the reaction + stage change.
     */
    fun receive(userText: String): ReplyResult {
        val oldStage = stage()
        prefs.userMessageCount = prefs.userMessageCount + 1

        val reaction = Affection.react(
            userText, prefs.affection, oldStage, prefs.romanceEnabled, prefs.confessed,
            prefs.dailyGain, prefs.discoveredLikes, prefs.discoveredDislikes,
        )
        if (reaction.delta > 0) prefs.dailyGain = prefs.dailyGain + reaction.delta
        prefs.affection = prefs.affection + reaction.delta
        prefs.mood = reaction.mood.name
        if (reaction.newlyFoundLikes.isNotEmpty()) {
            prefs.discoveredLikes = prefs.discoveredLikes + reaction.newlyFoundLikes.map { it.id }
            reaction.newlyFoundLikes.forEach { db.addMoment("Discovered something she loves", it.label) }
        }
        if (reaction.newlyFoundDislikes.isNotEmpty()) {
            prefs.discoveredDislikes = prefs.discoveredDislikes + reaction.newlyFoundDislikes.map { it.id }
        }
        if (reaction.confession == Confession.ACCEPTED) {
            prefs.confessed = true
            prefs.affection = maxOf(prefs.affection, Stage.SWEETHEART.threshold)
            db.addMoment("You became sweethearts", "You confessed, and Liarah said yes.")
        }
        val newStage = stage()
        if (newStage != oldStage) {
            prefs.stageIndex = newStage.ordinal
            db.addMoment(
                if (newStage.ordinal > oldStage.ordinal) "Became ${newStage.title.lowercase()}s" else "Grew a little distant",
                "Liarah now sees you as: ${newStage.title}",
            )
            refreshSnapshot() // stage lives in the system prompt
        }

        NoteTaker.extract(userText).forEach { n ->
            db.upsertNote(n.category, n.text, n.key)
            if (n.key == "name" && prefs.userName.isBlank()) prefs.userName = n.text.removePrefix("Name is ")
        }

        pendingReaction = reaction
        val userMsg = db.addMessage("user", userText.trim(), hint = null, read = false)
        return ReplyResult(userMsg, null, reaction, oldStage, newStage)
    }

    fun hasUnread(): Boolean = db.unread().isNotEmpty()

    /**
     * Step 2 — she's free and reads her unread texts, then replies.
     * Returns her reply, or an error message.
     */
    suspend fun respond(onStream: (String) -> Unit): Pair<Message?, String?> {
        val unread = db.unread()
        if (unread.isEmpty()) return null to null
        if (!engine.isLoaded) return null to "Liarah's mind isn't loaded yet."

        // only the newest unread text carries the private note (so older turns stay byte-identical)
        val now = System.currentTimeMillis()
        val oldest = unread.first()
        val waited = now - oldest.ts
        val delayNote = if (waited > 5 * 60_000L) {
            val t = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(oldest.ts))
            "they texted you at $t while you were busy and you've only just seen ${if (unread.size > 1) "their messages" else "it"} now — reply naturally to everything they said"
        } else null
        val welcomeBack = (now - prefs.lastSeen).let { gap ->
            if (prefs.lastSeen > 0 && gap > 8 * 3_600_000L) "you haven't talked in ${gap / 3_600_000L} hours; you missed them" else null
        }
        val reaction = pendingReaction ?: HeartReaction(0, Mood.of(prefs.mood), emptyList(), emptyList(), Confession.NONE, "")
        val hint = hintFor(reaction, stage(), listOfNotNull(delayNote, welcomeBack).joinToString("; ").ifBlank { null })
        unread.dropLast(1).forEach { if (it.hint != null) db.setHint(it.id, null) }
        db.setHint(unread.last().id, hint)
        db.markAllRead()
        pendingReaction = null
        prefs.lastSeen = now

        engine.preemptBackground()
        val params = replyParams()
        val raw = StringBuilder()
        var code = generateOnce(stage(), params, raw, onStream)
        if (code == -3) { // prompt too long: shrink window hard and retry
            windowStartId = db.messages().filter { it.role != "event" }.takeLast(6).firstOrNull()?.id ?: windowStartId
            raw.clear()
            code = generateOnce(stage(), params, raw, onStream)
        }
        if (code < 0) return null to "She lost her train of thought (error $code). Try again?"
        val text = cleanReply(raw.toString()).ifBlank { if (prefs.roleplayMode) "*smiles softly at you* …" else "hehe 💗" }
        return db.addMessage("liarah", text) to null
    }

    private fun replyParams(): SamplingParams {
        val max = if (prefs.roleplayMode) prefs.maxReplyTokens else minOf(prefs.maxReplyTokens, 200)
        return SamplingParams.forModel(engine.family, prefs.temperature, max)
    }

    /** Re-generates Liarah's last reply. */
    suspend fun regenerate(onStream: (String) -> Unit): Message? {
        val msgs = db.messages()
        val last = msgs.lastOrNull() ?: return null
        if (last.role != "liarah") return null
        db.deleteMessage(last.id)
        val params = replyParams()
        val raw = StringBuilder()
        val code = generateOnce(stage(), params, raw, onStream)
        if (code < 0) return null
        val text = cleanReply(raw.toString()).ifBlank { "hmm…" }
        return db.addMessage("liarah", text)
    }

    private suspend fun generateOnce(stage: Stage, params: SamplingParams, raw: StringBuilder, onStream: (String) -> Unit): Int {
        val prompt = buildPrompt(stage, params.maxTokens)
        return engine.generate(LlamaEngine.SEQ_CHAT, prompt, params) { piece ->
            raw.append(piece)
            val s = raw.toString()
            onStream(cleanReply(s))
            !shouldStop(s)
        }
    }

    // ------------------------------------------------------------------ background thinking

    private fun transcript(messages: List<Message>): String = messages.filter { it.role != "event" }.joinToString("\n") {
        (if (it.role == "user") prefs.userName.ifBlank { "User" } else "Liarah") + ": " + it.content.replace('\n', ' ')
    }

    suspend fun backgroundGenerate(system: String, user: String, maxTokens: Int): String? {
        val family = engine.family
        var prompt = engine.format(listOf(ChatTurn("system", system), ChatTurn("user", user)), addAssistant = true)
        if (family == ModelFamily.QWEN) prompt += THINK_OFF
        val out = StringBuilder()
        val code = engine.generate(LlamaEngine.SEQ_BACKGROUND, prompt, SamplingParams.background(maxTokens)) { piece ->
            out.append(piece); true
        }
        engine.clear(LlamaEngine.SEQ_BACKGROUND) // free the shared cache for chat
        return if (code < 0) null else cleanReply(out.toString())
    }

    /**
     * Lets the language model choose what Liarah does next in her life.
     * Returns (index, thought) or null if the model is busy or unsure.
     */
    suspend fun chooseLifeAction(context: String, options: List<String>): Pair<Int, String>? {
        if (!engine.isLoaded || engine.busySeq >= 0) return null
        val list = options.mapIndexed { i, o -> "${i + 1}. $o" }.joinToString("\n")
        val out = backgroundGenerate(
            "You are Liarah, a gentle, kind, sometimes bubbly young woman living your own life. You decide what to do next, following your heart, needs and mood.",
            "$context\n\nWhat do you do next?\n$list\n\nAnswer with the number of your choice, then a short first-person thought (under 15 words), like: 2 - Ooh, I could really use some pearl tea~",
            40,
        ) ?: return null
        val idx = Regex("\\d+").find(out)?.value?.toIntOrNull()?.minus(1) ?: return null
        if (idx !in options.indices) return null
        val thought = out.substringAfter(Regex("\\d+").find(out)!!.value).trimStart(' ', '.', '-', ':', ')').trim().lines().first().take(120)
        return idx to thought
    }

    /** Has the model write the text she sends when she's bored or excited. */
    suspend fun writeLifeMessage(context: String, idea: String): String? {
        if (!engine.isLoaded || engine.busySeq >= 0) return null
        val name = prefs.userName.ifBlank { "your friend" }
        val out = backgroundGenerate(
            "You are Liarah, a gentle, kind, sometimes bubbly young woman texting $name, who you care about (bond: ${stage().title}).",
            "$context\n\nWrite one short, natural text message (1-2 sentences, maybe an emoji) to start a chat with $name about what you're doing. Idea: $idea\nOnly write the message.",
            70,
        )
        return out?.trim()?.trim('"')?.takeIf { it.length in 4..400 }
    }

    /** Runs after a reply, when the user is reading. Returns true if memories changed. */
    suspend fun thinkInBackground(): Boolean {
        if (!engine.isLoaded) return false
        var changed = false
        var summarized = false
        val msgs = db.messages()
        val name = prefs.userName.ifBlank { "the user" }

        // a) smart note-taking
        if (prefs.llmNotes && prefs.userMessageCount % NOTES_EVERY == 0) {
            val recent = msgs.filter { it.role != "event" }.takeLast(8)
            val known = db.notes().take(30).joinToString("\n") { "- ${it.text}" }.ifBlank { "(nothing yet)" }
            val out = backgroundGenerate(
                "You are a careful note-taker. You only record facts that were clearly stated.",
                "Conversation between $name and Liarah:\n${transcript(recent)}\n\n" +
                    "Already known about $name:\n$known\n\n" +
                    "List up to 4 NEW long-term facts about $name (their life, likes, people, plans, feelings) that $name stated and that are not already known. " +
                    "One per line, each starting with \"- \", short and in third person. If there is nothing new, write NONE.",
                120,
            )
            out?.let { NoteTaker.parseModelNotes(it) }?.forEach { if (db.upsertNote(it.category, it.text, null)) changed = true }
        }

        // b) story summary for long-term memory
        val live = msgs.filter { it.role != "event" && !it.summarized }
        if (live.size > SUMMARY_TRIGGER) {
            val batch = live.take(SUMMARY_BATCH)
            val previous = prefs.storySummary.ifBlank { "(this is the beginning of our story)" }
            val out = backgroundGenerate(
                "You are Liarah, writing in your private diary about your time with $name.",
                "My story so far:\n$previous\n\nWhat happened next:\n${transcript(batch)}\n\n" +
                    "Rewrite my story so far to include what happened next. Write in first person as Liarah (\"I\", \"we\", \"$name\"), " +
                    "warm and concise, under 130 words, keeping the most important moments, feelings and details. Output only the story.",
                220,
            )
            if (!out.isNullOrBlank() && out.length > 40) {
                prefs.storySummary = out.take(1200)
                db.markSummarized(batch.map { it.id })
                changed = true
                summarized = true
            }
        }

        // The memory snapshot lives in the system prompt; refreshing it means re-reading the whole
        // conversation once, so only do it alongside a summary or every SNAPSHOT_EVERY messages.
        if (summarized || prefs.userMessageCount - prefs.snapshotAtMessage >= SNAPSHOT_EVERY) {
            refreshSnapshot()
        }
        return changed
    }
}
