package com.harlequinxd.liarah

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.harlequinxd.liarah.brain.LiarahBrain
import com.harlequinxd.liarah.brain.Mood
import com.harlequinxd.liarah.brain.Persona
import com.harlequinxd.liarah.brain.Stage
import com.harlequinxd.liarah.data.LiarahDb
import com.harlequinxd.liarah.data.Moment
import com.harlequinxd.liarah.data.Note
import com.harlequinxd.liarah.data.Prefs
import com.harlequinxd.liarah.engine.DownloadStatus
import com.harlequinxd.liarah.engine.LlamaEngine
import com.harlequinxd.liarah.engine.ModelCatalog
import com.harlequinxd.liarah.engine.ModelDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ChatItem(val id: Long, val role: String, val text: String)

enum class EngineState { NO_MODEL, DOWNLOADING, IMPORTING, LOADING, READY, ERROR }

enum class Phase { IDLE, READING, TYPING }

data class UiState(
    val onboarded: Boolean = false,
    val userName: String = "",
    val isAdult: Boolean = false,
    val tab: Int = 0,
    val messages: List<ChatItem> = emptyList(),
    val streaming: String? = null,
    val phase: Phase = Phase.IDLE,
    val engine: EngineState = EngineState.NO_MODEL,
    val engineMessage: String = "",
    val download: DownloadStatus? = null,
    val downloadingModelId: String = "",
    val importProgress: Float = 0f,
    val installed: List<File> = emptyList(),
    val modelPath: String = "",
    val modelName: String = "",
    val affection: Int = 0,
    val stage: Stage = Stage.STRANGER,
    val mood: Mood = Mood.HAPPY,
    val foundLikes: Set<String> = emptySet(),
    val foundDislikes: Set<String> = emptySet(),
    val notes: List<Note> = emptyList(),
    val moments: List<Moment> = emptyList(),
    val summary: String = "",
    val temperature: Float = 0.85f,
    val maxTokens: Int = 320,
    val threads: Int = 4,
    val contextSize: Int = 4096,
    val llmNotes: Boolean = true,
    val romanceEnabled: Boolean = false,
    val scene: String = "",
    val extraPersona: String = "",
    val toast: String? = null,
)

class LiarahViewModel(app: Application) : AndroidViewModel(app) {

    private val db = LiarahDb(app)
    private val prefs = Prefs(app)
    private val engine = LlamaEngine(app)
    private val brain = LiarahBrain(db, prefs, engine)
    private val downloader = ModelDownloader(app)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    /** Floating "+3" hearts in the chat. */
    private val _pops = MutableSharedFlow<Int>(extraBufferCapacity = 8)
    val pops: SharedFlow<Int> = _pops

    private var genJob: Job? = null
    private var bgJob: Job? = null
    private var dlJob: Job? = null

    init {
        refreshAll()
        if (prefs.downloadId >= 0) pollDownload()
        else if (prefs.modelPath.isNotBlank() && File(prefs.modelPath).exists()) loadModel(prefs.modelPath)
        maybeWelcomeBack()
    }

    // ------------------------------------------------------------------ state sync

    private fun refreshAll() {
        val stage = brain.stage()
        _state.update {
            it.copy(
                onboarded = prefs.onboarded,
                userName = prefs.userName,
                isAdult = prefs.isAdult,
                messages = db.messages().map { m -> ChatItem(m.id, m.role, m.content) },
                installed = ModelCatalog.installed(getApplication()),
                modelPath = prefs.modelPath,
                modelName = prefs.modelPath.substringAfterLast('/').removeSuffix(".gguf"),
                affection = prefs.affection,
                stage = stage,
                mood = Mood.of(prefs.mood),
                foundLikes = prefs.discoveredLikes,
                foundDislikes = prefs.discoveredDislikes,
                notes = db.notes(),
                moments = db.moments(),
                summary = prefs.storySummary,
                temperature = prefs.temperature,
                maxTokens = prefs.maxReplyTokens,
                threads = prefs.threads,
                contextSize = prefs.contextSize,
                llmNotes = prefs.llmNotes,
                romanceEnabled = prefs.romanceEnabled,
                scene = prefs.scene,
                extraPersona = prefs.extraPersona,
            )
        }
    }

    fun selectTab(i: Int) = _state.update { it.copy(tab = i) }
    fun consumeToast() = _state.update { it.copy(toast = null) }
    private fun toast(s: String) = _state.update { it.copy(toast = s) }

    // ------------------------------------------------------------------ onboarding

    fun completeOnboarding(name: String, adult: Boolean) {
        prefs.userName = name.trim()
        prefs.isAdult = adult
        prefs.romanceEnabled = adult
        prefs.onboarded = true
        if (name.isNotBlank()) db.upsertNote("about", "Name is ${name.trim()}", "name")
        if (db.messages().isEmpty()) db.addMessage("liarah", Persona.firstGreeting(prefs.userName))
        brain.refreshSnapshot()
        prefs.lastSeen = System.currentTimeMillis()
        refreshAll()
    }

    private fun maybeWelcomeBack() {
        if (!prefs.onboarded || prefs.lastSeen == 0L) return
        val away = System.currentTimeMillis() - prefs.lastSeen
        val last = db.messages().lastOrNull()
        if (away > 8 * 3_600_000L && last != null && last.role == "user") return
        if (away > 8 * 3_600_000L && last?.role != "event") {
            db.addMessage("event", "Liarah missed you")
            refreshAll()
        }
    }

    // ------------------------------------------------------------------ model management

    fun startDownload(modelId: String) {
        val opt = ModelCatalog.byId(modelId) ?: return
        val existing = ModelCatalog.fileFor(getApplication(), opt)
        if (existing.exists() && existing.length() > 100_000_000L && prefs.downloadId < 0) {
            selectModel(existing.absolutePath); return
        }
        prefs.downloadId = downloader.start(opt)
        prefs.downloadModelId = opt.id
        pollDownload()
    }

    fun cancelDownload() {
        dlJob?.cancel()
        if (prefs.downloadId >= 0) downloader.cancel(prefs.downloadId)
        prefs.downloadId = -1
        _state.update { it.copy(engine = if (engine.isLoaded) EngineState.READY else EngineState.NO_MODEL, download = null) }
    }

    private fun pollDownload() {
        dlJob?.cancel()
        dlJob = viewModelScope.launch {
            _state.update { it.copy(engine = EngineState.DOWNLOADING, downloadingModelId = prefs.downloadModelId) }
            while (true) {
                val st = withContext(Dispatchers.IO) { downloader.status(prefs.downloadId) }
                if (st == null) {
                    prefs.downloadId = -1
                    _state.update { it.copy(engine = EngineState.ERROR, engineMessage = "The download was cancelled.", download = null) }
                    return@launch
                }
                _state.update { it.copy(download = st) }
                if (st.done) {
                    val opt = ModelCatalog.byId(prefs.downloadModelId)
                    prefs.downloadId = -1
                    if (opt != null) selectModel(ModelCatalog.fileFor(getApplication(), opt).absolutePath)
                    return@launch
                }
                if (st.failed) {
                    prefs.downloadId = -1
                    _state.update {
                        it.copy(engine = EngineState.ERROR, engineMessage = "Download failed. Check your connection and try again.", download = null)
                    }
                    return@launch
                }
                delay(600)
            }
        }
    }

    fun importModel(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(engine = EngineState.IMPORTING, importProgress = 0f) }
            val ctx = getApplication<Application>()
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    var name = "imported.gguf"
                    var total = -1L
                    ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val si = c.getColumnIndex(OpenableColumns.SIZE)
                            if (ni >= 0) name = c.getString(ni) ?: name
                            if (si >= 0) total = c.getLong(si)
                        }
                    }
                    if (!name.endsWith(".gguf", true)) error("That isn't a .gguf model file.")
                    val target = File(ModelCatalog.modelsDir(ctx), name.replace(Regex("[^A-Za-z0-9._-]"), "_"))
                    val tmp = File(target.path + ".part")
                    ctx.contentResolver.openInputStream(uri)!!.use { input ->
                        tmp.outputStream().use { out ->
                            val buf = ByteArray(1 shl 20)
                            var copied = 0L
                            var lastUi = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                copied += n
                                if (total > 0 && copied - lastUi > 32L shl 20) {
                                    lastUi = copied
                                    val f = copied.toFloat() / total
                                    _state.update { it.copy(importProgress = f) }
                                }
                            }
                        }
                    }
                    if (!tmp.renameTo(target)) error("Couldn't save the model.")
                    target.absolutePath
                }
            }
            result.onSuccess { selectModel(it) }.onFailure { e ->
                _state.update { it.copy(engine = EngineState.ERROR, engineMessage = e.message ?: "Import failed.") }
            }
        }
    }

    fun selectModel(path: String) {
        prefs.modelPath = path
        refreshAll()
        loadModel(path)
    }

    fun deleteModel(path: String) {
        viewModelScope.launch {
            if (path == prefs.modelPath) {
                engine.unload()
                prefs.modelPath = ""
                _state.update { it.copy(engine = EngineState.NO_MODEL) }
            }
            withContext(Dispatchers.IO) { File(path).delete() }
            refreshAll()
        }
    }

    private fun loadModel(path: String) {
        viewModelScope.launch {
            _state.update { it.copy(engine = EngineState.LOADING, engineMessage = "Liarah is waking up…") }
            val ok = runCatching { engine.load(path, prefs.contextSize, prefs.threads) }.getOrDefault(false)
            _state.update {
                if (ok) it.copy(engine = EngineState.READY, engineMessage = engine.description)
                else it.copy(engine = EngineState.ERROR, engineMessage = "Couldn't load this model. It may be damaged or too big for this phone's memory.")
            }
            refreshAll()
        }
    }

    // ------------------------------------------------------------------ chat

    fun send(text: String) {
        val msg = text.trim()
        if (msg.isEmpty() || genJob?.isActive == true) return
        bgJob?.let { engine.preemptBackground() }
        val before = prefs.affection
        genJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    messages = it.messages + ChatItem(-1, "user", msg),
                    phase = Phase.READING, streaming = null,
                )
            }
            val result = brain.reply(msg) { partial ->
                _state.update { s -> s.copy(streaming = partial, phase = if (partial.isBlank()) Phase.READING else Phase.TYPING) }
            }
            val delta = prefs.affection - before
            if (delta != 0) _pops.tryEmit(delta)
            if (result.newStage != result.oldStage) {
                db.addMessage("event", if (result.newStage.ordinal > result.oldStage.ordinal)
                    "${result.newStage.emoji} Liarah now sees you as: ${result.newStage.title}"
                else "Liarah feels a little distant…")
            }
            result.reaction.newlyFoundLikes.firstOrNull()?.let { toast("You discovered something Liarah loves: ${it.label}") }
            result.error?.let { toast(it) }
            _state.update { it.copy(streaming = null, phase = Phase.IDLE) }
            refreshAll()
            startBackgroundThinking()
        }
    }

    fun stop() = engine.stop()

    fun regenerate() {
        if (genJob?.isActive == true || !engine.isLoaded) return
        genJob = viewModelScope.launch {
            _state.update { s -> s.copy(messages = s.messages.dropLastWhile { it.role == "liarah" }, phase = Phase.READING) }
            brain.regenerate { partial -> _state.update { s -> s.copy(streaming = partial, phase = Phase.TYPING) } }
            _state.update { it.copy(streaming = null, phase = Phase.IDLE) }
            refreshAll()
        }
    }

    fun deleteMessage(id: Long) {
        if (genJob?.isActive == true) return
        db.deleteMessage(id)
        refreshAll()
    }

    private fun startBackgroundThinking() {
        if (bgJob?.isActive == true) return
        bgJob = viewModelScope.launch {
            delay(1500) // let her reply settle first
            if (genJob?.isActive == true) return@launch
            val changed = runCatching { brain.thinkInBackground() }.getOrDefault(false)
            if (changed) refreshAll()
        }
    }

    // ------------------------------------------------------------------ memories

    fun addNote(text: String) {
        if (text.isBlank()) return
        db.upsertNote("custom", text.trim(), null); refreshAll()
    }

    fun editNote(id: Long, text: String) {
        if (text.isBlank()) db.deleteNote(id) else db.updateNote(id, text)
        refreshAll()
    }

    fun deleteNote(id: Long) { db.deleteNote(id); refreshAll() }

    fun applyMemoriesNow() { brain.refreshSnapshot(); toast("Liarah will keep these in mind") }

    // ------------------------------------------------------------------ settings

    fun setScene(scene: String) {
        prefs.scene = scene
        if (scene.isNotBlank()) db.addMessage("event", "Scene: ${scene.substringBefore('.').take(60)}")
        refreshAll()
    }

    fun setTemperature(v: Float) { prefs.temperature = v; refreshAll() }
    fun setMaxTokens(v: Int) { prefs.maxReplyTokens = v; refreshAll() }
    fun setLlmNotes(v: Boolean) { prefs.llmNotes = v; refreshAll() }
    fun setRomance(v: Boolean) { prefs.romanceEnabled = v; brain.refreshSnapshot(); refreshAll() }
    fun setExtraPersona(v: String) { prefs.extraPersona = v.take(300); refreshAll() }
    fun setUserName(v: String) { prefs.userName = v.trim(); refreshAll() }

    fun setPerformance(threads: Int, ctx: Int) {
        val changed = threads != prefs.threads || ctx != prefs.contextSize
        prefs.threads = threads
        prefs.contextSize = ctx
        refreshAll()
        if (changed && prefs.modelPath.isNotBlank()) loadModel(prefs.modelPath)
    }

    fun confirmAdult() { prefs.isAdult = true; prefs.romanceEnabled = true; refreshAll() }

    fun resetEverything() {
        viewModelScope.launch {
            genJob?.cancel(); bgJob?.cancel()
            engine.clear(LlamaEngine.SEQ_CHAT)
            engine.clear(LlamaEngine.SEQ_BACKGROUND)
            db.wipe()
            prefs.resetRelationship()
            db.addMessage("liarah", Persona.firstGreeting(prefs.userName))
            if (prefs.userName.isNotBlank()) db.upsertNote("about", "Name is ${prefs.userName}", "name")
            brain.refreshSnapshot()
            prefs.lastSeen = System.currentTimeMillis()
            refreshAll()
            toast("A fresh start with Liarah")
        }
    }

    override fun onCleared() {
        prefs.lastSeen = System.currentTimeMillis()
        super.onCleared()
    }
}
