package com.harlequinxd.liarah.life

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Keeps Liarah's life moving while the app is closed: every ~15 minutes the world is
 * caught up to the real time (cheap — no language model), and if she decided to text
 * you, the message lands in the chat and as a notification.
 */
class LifeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        LifeRepository.init(applicationContext)
        runCatching { LifeRepository.tick(applicationContext, live = false) }
        runCatching { notifyIfSheSawYourTexts() }
        return Result.success()
    }

    /** She was busy when you texted; now she's free — let you know she's seen it. */
    private fun notifyIfSheSawYourTexts() {
        val prefs = com.harlequinxd.liarah.data.Prefs(applicationContext)
        if (prefs.roleplayMode || AppVisibility.visible) return
        val unread = com.harlequinxd.liarah.data.LiarahDb(applicationContext).unread()
        if (unread.isEmpty() || prefs.notifiedUnreadId == unread.last().id) return
        val free = LifeRepository.read { sim, _ -> sim.availability(System.currentTimeMillis()).free }
        if (!free) return
        prefs.notifiedUnreadId = unread.last().id
        LifeRepository.notify(applicationContext, "Liarah saw your message 💗 Open the app to read her reply.")
    }

    companion object {
        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<LifeWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("liarah-life", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
