package com.harlequinxd.liarah.life

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.harlequinxd.liarah.MainActivity
import com.harlequinxd.liarah.R
import com.harlequinxd.liarah.data.LiarahDb
import com.harlequinxd.liarah.data.Prefs
import com.harlequinxd.liarah.world.Choice
import com.harlequinxd.liarah.world.LifeSim
import com.harlequinxd.liarah.world.LifeState
import com.harlequinxd.liarah.world.LifeStore
import com.harlequinxd.liarah.world.Need
import java.io.File

/**
 * Owns Liarah's simulated life on Android: loads/saves it, advances it in real time,
 * delivers the messages she decides to send and posts notifications.
 * Shared by the app and the background worker (same process), guarded by a lock.
 */
object LifeRepository {

    private val lock = Any()
    private var state: LifeState? = null
    private lateinit var file: File

    private const val CHANNEL = "liarah_messages"

    fun init(context: Context) {
        if (::file.isInitialized) return
        file = File(context.filesDir, "life.json")
    }

    private fun load(): LifeState {
        state?.let { return it }
        val s = LifeStore.fromJson(runCatching { file.readText() }.getOrNull())
        state = s
        return s
    }

    private fun save(s: LifeState) {
        val tmp = File(file.path + ".tmp")
        tmp.writeText(LifeStore.toJson(s))
        tmp.renameTo(file)
    }

    /** Runs [block] on the live simulation and saves it afterwards. */
    fun <T> edit(block: (LifeSim, LifeState) -> T): T = synchronized(lock) {
        val s = load()
        val r = block(LifeSim(s), s)
        save(s)
        r
    }

    /** Reads without saving. */
    fun <T> read(block: (LifeSim, LifeState) -> T): T = synchronized(lock) { val s = load(); block(LifeSim(s), s) }

    /**
     * Advances to now. With [live], returns choices so the language model can decide;
     * the caller must then call [choose] (or the sim decides by itself next tick).
     */
    fun tick(context: Context, live: Boolean, deliver: Boolean = true): Pending? {
        val prefs = Prefs(context)
        val result = edit { sim, s ->
            s.userName = prefs.userName
            s.messagingEnabled = prefs.lifeMessages
            val now = System.currentTimeMillis()
            val choices = sim.advance(now, live)
            choices?.let { Pending(s.simTime, it, sim.chatContext(now)) }
        }
        if (deliver) deliverOutbox(context, notify = !AppVisibility.visible)
        return result
    }

    /** Starts the chosen activity if nothing changed in the meantime. */
    fun choose(p: Pending, index: Int, thought: String) {
        edit { sim, s ->
            if (s.current == null && s.simTime == p.decisionTime) {
                sim.begin(p.choices.getOrElse(index) { sim.autoPick(p.choices) }, thought)
            }
        }
    }

    fun autoChoose(p: Pending) {
        edit { sim, s -> if (s.current == null && s.simTime == p.decisionTime) sim.begin(sim.autoPick(p.choices), "") }
    }

    /** Called whenever the user sends Liarah a message. */
    fun onUserChat() {
        edit { _, s ->
            s.lastUserChat = System.currentTimeMillis()
            s.needs[Need.SOCIAL.ordinal] = (s.needs[Need.SOCIAL.ordinal] + 6).coerceAtMost(100.0)
            s.needs[Need.FUN.ordinal] = (s.needs[Need.FUN.ordinal] + 2).coerceAtMost(100.0)
        }
    }

    fun chatContext(): String = read { sim, _ -> sim.chatContext(System.currentTimeMillis()) }

    /** Takes her pending outgoing messages (newest last). */
    fun takeOutbox(): List<String> = edit { _, s -> s.outbox.toList().also { s.outbox.clear() } }

    /** Moves her outgoing messages into the chat; posts a notification if the app is in the background. */
    fun deliverOutbox(context: Context, notify: Boolean, rewrite: ((String) -> String)? = null): Int {
        val msgs = edit { _, s -> s.outbox.toList().also { s.outbox.clear() } }
        if (msgs.isEmpty()) return 0
        val db = LiarahDb(context)
        // only the newest one matters if several piled up while the phone was asleep
        val text = (rewrite?.invoke(msgs.last()) ?: msgs.last())
        db.addMessage("liarah", text)
        if (notify) notify(context, text)
        return 1
    }

    fun notify(context: Context, text: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Messages from Liarah", NotificationManager.IMPORTANCE_DEFAULT))
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Liarah 💗")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(1001, n) }
    }

    fun reset() {
        synchronized(lock) {
            state = LifeState()
            save(state!!)
        }
    }

    data class Pending(val decisionTime: Long, val choices: List<Choice>, val context: String)
}

/** Tracks whether the app is on screen (to decide between in-app delivery and a notification). */
object AppVisibility {
    @Volatile var visible: Boolean = false
}
