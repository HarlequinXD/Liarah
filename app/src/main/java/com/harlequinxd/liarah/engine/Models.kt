package com.harlequinxd.liarah.engine

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import java.io.File

/** Free, open-source models that run well fully offline on a modern phone. */
data class ModelOption(
    val id: String,
    val name: String,
    val blurb: String,
    val approxGb: Double,
    val fileName: String,
    val url: String,
    val recommended: Boolean = false,
)

object ModelCatalog {
    val options = listOf(
        ModelOption(
            id = "qwen35-4b",
            name = "Qwen 3.5 4B",
            blurb = "Smartest — holds long conversations, remembers details, rarely repeats. Recommended.",
            approxGb = 2.8,
            fileName = "Qwen3.5-4B-Q4_K_M.gguf",
            url = "https://huggingface.co/unsloth/Qwen3.5-4B-GGUF/resolve/main/Qwen3.5-4B-Q4_K_M.gguf",
            recommended = true,
        ),
        ModelOption(
            id = "qwen35-2b",
            name = "Qwen 3.5 2B",
            blurb = "Light and quick. Great if you want the fastest replies.",
            approxGb = 1.3,
            fileName = "Qwen3.5-2B-Q4_K_M.gguf",
            url = "https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/resolve/main/Qwen3.5-2B-Q4_K_M.gguf",
        ),
        ModelOption(
            id = "llama32-3b",
            name = "Llama 3.2 3B",
            blurb = "Classic, very warm conversational style.",
            approxGb = 2.0,
            fileName = "Llama-3.2-3B-Instruct-Q4_K_M.gguf",
            url = "https://huggingface.co/bartowski/Llama-3.2-3B-Instruct-GGUF/resolve/main/Llama-3.2-3B-Instruct-Q4_K_M.gguf",
        ),
    )

    fun byId(id: String?) = options.firstOrNull { it.id == id }

    fun modelsDir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "models").apply { mkdirs() }

    fun fileFor(context: Context, option: ModelOption) = File(modelsDir(context), option.fileName)

    /** All GGUF files currently on the device (downloaded or imported). */
    fun installed(context: Context): List<File> =
        modelsDir(context).listFiles { f -> f.isFile && f.name.endsWith(".gguf", true) && f.length() > 1_000_000 }
            ?.sortedBy { it.name } ?: emptyList()
}

data class DownloadStatus(
    val running: Boolean,
    val bytes: Long,
    val total: Long,
    val failed: Boolean = false,
    val done: Boolean = false,
) {
    val fraction: Float get() = if (total > 0) (bytes.toFloat() / total).coerceIn(0f, 1f) else 0f
}

/** Downloads models with the system DownloadManager (survives backgrounding, resumes, shows a notification). */
class ModelDownloader(private val context: Context) {
    private val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    fun start(option: ModelOption): Long {
        val target = ModelCatalog.fileFor(context, option)
        if (target.exists()) target.delete()
        val req = DownloadManager.Request(Uri.parse(option.url))
            .setTitle("Liarah • ${option.name}")
            .setDescription("Downloading Liarah's mind (${option.approxGb} GB)")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)
            .setDestinationInExternalFilesDir(context, null, "models/${option.fileName}")
        return dm.enqueue(req)
    }

    fun cancel(id: Long) {
        dm.remove(id)
    }

    fun status(id: Long): DownloadStatus? {
        dm.query(DownloadManager.Query().setFilterById(id)).use { c ->
            if (c == null || !c.moveToFirst()) return null
            val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val bytes = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            return when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus(false, bytes, total, done = true)
                DownloadManager.STATUS_FAILED -> DownloadStatus(false, bytes, total, failed = true)
                else -> DownloadStatus(true, bytes, total)
            }
        }
    }
}
