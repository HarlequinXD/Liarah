package com.harlequinxd.liarah.engine

import android.content.Context
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

data class ChatTurn(val role: String, val content: String)

data class SamplingParams(
    val maxTokens: Int = 320,
    val temperature: Float = 0.85f,
    val topP: Float = 0.95f,
    val minP: Float = 0.05f,
    val topK: Int = 40,
    val repeatPenalty: Float = 1.05f,
    val presencePenalty: Float = 0.15f,
    val dryMultiplier: Float = 0.8f,
) {
    companion object {
        /** Tuned per model family. [creativity] is the user's 0.3..1.3 slider. */
        fun forModel(family: ModelFamily, creativity: Float, maxTokens: Int) = when (family) {
            ModelFamily.QWEN -> SamplingParams(maxTokens, creativity * 0.88f, 0.8f, 0.0f, 20, 1.0f, 1.0f, 0.8f)
            else -> SamplingParams(maxTokens, creativity, 0.95f, 0.05f, 40, 1.05f, 0.15f, 0.8f)
        }
        fun background(maxTokens: Int) = SamplingParams(maxTokens, 0.3f, 0.9f, 0.05f, 20, 1.05f, 0.0f, 0.0f)
    }
}

enum class ModelFamily { QWEN, LLAMA, OTHER;
    companion object {
        fun detect(path: String?, description: String): ModelFamily {
            val s = ((path ?: "") + " " + description).lowercase()
            return when {
                "qwen" in s -> QWEN
                "llama" in s -> LLAMA
                else -> OTHER
            }
        }
    }
}

/**
 * Owns the on-device language model. All native work runs on one dedicated
 * high-priority thread, and a mutex keeps chat and background tasks from
 * overlapping. Sequence 0 = conversation, sequence 1 = background thinking.
 */
class LlamaEngine(private val appContext: Context) {

    companion object {
        const val SEQ_CHAT = 0
        const val SEQ_BACKGROUND = 1
    }

    private val dispatcher = Executors.newSingleThreadExecutor { r ->
        Thread(r, "liarah-llm").apply { priority = Thread.MAX_PRIORITY }
    }.asCoroutineDispatcher()
    private val mutex = Mutex()
    private var initialized = false

    @Volatile var loadedPath: String? = null
        private set
    @Volatile var contextSize: Int = 0
        private set
    @Volatile var description: String = ""
        private set
    @Volatile var busySeq: Int = -1
        private set

    val isLoaded: Boolean get() = loadedPath != null
    val family: ModelFamily get() = ModelFamily.detect(loadedPath, description)

    suspend fun load(path: String, nCtx: Int, threads: Int): Boolean = mutex.withLock {
        withContext(dispatcher) {
            if (!initialized) {
                LlamaNative.init(appContext.applicationInfo.nativeLibraryDir)
                initialized = true
            }
            loadedPath = null
            val ok = LlamaNative.load(path, nCtx, threads)
            if (ok) {
                loadedPath = path
                contextSize = LlamaNative.contextSize()
                description = String(LlamaNative.modelDescription(), Charsets.UTF_8)
            }
            ok
        }
    }

    suspend fun unload() = mutex.withLock {
        withContext(dispatcher) {
            LlamaNative.unload()
            loadedPath = null
            contextSize = 0
        }
    }

    /** Formats turns with the model's own chat template (falls back to ChatML). */
    suspend fun format(turns: List<ChatTurn>, addAssistant: Boolean = true): String =
        withContext(dispatcher) {
            val roles = turns.map { it.role.toByteArray(Charsets.UTF_8) }.toTypedArray()
            val contents = turns.map { it.content.toByteArray(Charsets.UTF_8) }.toTypedArray()
            val out = if (isLoaded) LlamaNative.formatChat(roles, contents, addAssistant) else null
            out?.let { String(it, Charsets.UTF_8) } ?: chatMl(turns, addAssistant)
        }

    suspend fun countTokens(text: String): Int = withContext(dispatcher) {
        if (!isLoaded) text.length / 3 else LlamaNative.countTokens(text.toByteArray(Charsets.UTF_8))
    }

    /** Stops whatever is generating right now (safe from any thread). */
    fun stop() = LlamaNative.stop()

    /** Interrupts background thinking so a chat reply can start immediately. */
    fun preemptBackground() {
        if (busySeq == SEQ_BACKGROUND) LlamaNative.stop()
    }

    /**
     * Generates a completion. [onPiece] receives streamed text; return false to stop.
     * Returns the number of tokens generated, or a negative error code.
     */
    suspend fun generate(
        seq: Int,
        prompt: String,
        params: SamplingParams,
        onPiece: (String) -> Boolean,
    ): Int = mutex.withLock {
        withContext(dispatcher) {
            if (!isLoaded) return@withContext -1
            busySeq = seq
            try {
                LlamaNative.generate(
                    seq, prompt.toByteArray(Charsets.UTF_8), params.maxTokens,
                    params.temperature, params.topP, params.minP, params.topK,
                    params.repeatPenalty, params.presencePenalty, params.dryMultiplier,
                    TokenCallback { bytes -> onPiece(String(bytes, Charsets.UTF_8)) },
                )
            } finally {
                busySeq = -1
            }
        }
    }

    suspend fun clear(seq: Int) = mutex.withLock {
        withContext(dispatcher) { if (isLoaded) LlamaNative.clearSeq(seq) }
    }

    private fun chatMl(turns: List<ChatTurn>, addAssistant: Boolean): String = buildString {
        for (t in turns) append("<|im_start|>").append(t.role).append('\n').append(t.content).append("<|im_end|>\n")
        if (addAssistant) append("<|im_start|>assistant\n")
    }
}
