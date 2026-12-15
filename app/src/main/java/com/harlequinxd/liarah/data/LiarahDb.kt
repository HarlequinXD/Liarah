package com.harlequinxd.liarah.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Message(
    val id: Long,
    val role: String, // "user", "liarah" or "event"
    val content: String,
    val ts: Long,
    val summarized: Boolean = false,
    /** Private context that was shown to the model with this user turn (kept so prompts stay identical). */
    val hint: String? = null,
    /** For user messages: has Liarah seen it yet? */
    val read: Boolean = true,
)

data class Note(
    val id: Long,
    val category: String, // about, likes, dislikes, people, life, custom
    val text: String,
    val key: String?,
    val ts: Long,
)

data class Moment(val id: Long, val title: String, val detail: String, val ts: Long)

/** Plain SQLite storage for messages, Liarah's notes about the user, and relationship moments. */
class LiarahDb(context: Context) : SQLiteOpenHelper(context, "liarah.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE messages(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                role TEXT NOT NULL,
                content TEXT NOT NULL,
                ts INTEGER NOT NULL,
                summarized INTEGER NOT NULL DEFAULT 0,
                hint TEXT,
                read INTEGER NOT NULL DEFAULT 1)"""
        )
        db.execSQL(
            """CREATE TABLE notes(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                category TEXT NOT NULL,
                text TEXT NOT NULL,
                nkey TEXT,
                ts INTEGER NOT NULL)"""
        )
        db.execSQL("CREATE UNIQUE INDEX notes_key ON notes(nkey) WHERE nkey IS NOT NULL")
        db.execSQL(
            """CREATE TABLE moments(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                detail TEXT NOT NULL,
                ts INTEGER NOT NULL)"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE messages ADD COLUMN read INTEGER NOT NULL DEFAULT 1")
    }

    // ---------- messages ----------

    fun addMessage(role: String, content: String, hint: String? = null, ts: Long = System.currentTimeMillis(), read: Boolean = true): Message {
        val id = writableDatabase.insert("messages", null, ContentValues().apply {
            put("role", role); put("content", content); put("ts", ts); put("hint", hint); put("read", if (read) 1 else 0)
        })
        return Message(id, role, content, ts, false, hint, read)
    }

    fun setHint(id: Long, hint: String?) {
        writableDatabase.update("messages", ContentValues().apply { put("hint", hint) }, "id=?", arrayOf(id.toString()))
    }

    fun markAllRead() {
        writableDatabase.execSQL("UPDATE messages SET read=1 WHERE read=0")
    }

    fun unread(): List<Message> = messages().filter { it.role == "user" && !it.read }

    fun updateMessage(id: Long, content: String) {
        writableDatabase.update("messages", ContentValues().apply { put("content", content) }, "id=?", arrayOf(id.toString()))
    }

    fun deleteMessage(id: Long) {
        writableDatabase.delete("messages", "id=?", arrayOf(id.toString()))
    }

    fun messages(): List<Message> = readableDatabase.rawQuery(
        "SELECT id, role, content, ts, summarized, hint, read FROM messages ORDER BY id", null
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(
                Message(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3), c.getInt(4) != 0,
                    if (c.isNull(5)) null else c.getString(5), c.getInt(6) != 0)
            )
        }
    }

    fun markSummarized(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            ids.forEach { db.execSQL("UPDATE messages SET summarized=1 WHERE id=?", arrayOf(it)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ---------- notes ----------

    /** Adds or replaces a note. Notes with the same key (e.g. "name") overwrite each other. */
    fun upsertNote(category: String, text: String, key: String?): Boolean {
        val db = writableDatabase
        val norm = text.trim().lowercase()
        // skip near-duplicates
        val exists = db.rawQuery("SELECT 1 FROM notes WHERE lower(text)=?", arrayOf(norm)).use { it.moveToFirst() }
        if (exists) return false
        val cv = ContentValues().apply {
            put("category", category); put("text", text.trim()); put("nkey", key); put("ts", System.currentTimeMillis())
        }
        if (key != null) {
            db.delete("notes", "nkey=?", arrayOf(key))
        }
        db.insert("notes", null, cv)
        return true
    }

    fun updateNote(id: Long, text: String) {
        writableDatabase.update("notes", ContentValues().apply { put("text", text.trim()) }, "id=?", arrayOf(id.toString()))
    }

    fun deleteNote(id: Long) {
        writableDatabase.delete("notes", "id=?", arrayOf(id.toString()))
    }

    fun notes(): List<Note> = readableDatabase.rawQuery(
        "SELECT id, category, text, nkey, ts FROM notes ORDER BY ts DESC", null
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(Note(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4)))
        }
    }

    // ---------- moments ----------

    fun addMoment(title: String, detail: String) {
        writableDatabase.insert("moments", null, ContentValues().apply {
            put("title", title); put("detail", detail); put("ts", System.currentTimeMillis())
        })
    }

    fun moments(): List<Moment> = readableDatabase.rawQuery(
        "SELECT id, title, detail, ts FROM moments ORDER BY ts DESC", null
    ).use { c ->
        buildList { while (c.moveToNext()) add(Moment(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3))) }
    }

    fun wipe() {
        val db = writableDatabase
        db.delete("messages", null, null)
        db.delete("notes", null, null)
        db.delete("moments", null, null)
    }
}
