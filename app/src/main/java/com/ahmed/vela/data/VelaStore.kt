package com.ahmed.vela.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Bookmark(val id: Long, val url: String, val title: String, val createdAt: Long)

data class HistoryEntry(val id: Long, val url: String, val title: String, val visitedAt: Long)

data class SavedTab(val id: String, val url: String, val title: String, val position: Int)

/**
 * Local-only storage for bookmarks, history and open tabs.
 *
 * Deliberately plain SQLite (no Room/KSP): zero annotation processing,
 * smaller APK, and no Kotlin/KSP version coupling in CI. All calls are
 * short; the ViewModel runs them on Dispatchers.IO.
 */
class VelaStore(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "vela.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE bookmarks (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "url TEXT NOT NULL UNIQUE, title TEXT NOT NULL, created_at INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE history (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "url TEXT NOT NULL, title TEXT NOT NULL, visited_at INTEGER NOT NULL)"
        )
        db.execSQL("CREATE INDEX idx_history_time ON history(visited_at DESC)")
        db.execSQL(
            "CREATE TABLE tabs (" +
                "id TEXT PRIMARY KEY, url TEXT NOT NULL, title TEXT NOT NULL, " +
                "position INTEGER NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // v1: nothing to migrate yet.
    }

    // ---- Bookmarks ----------------------------------------------------

    fun addBookmark(url: String, title: String) {
        val values = ContentValues().apply {
            put("url", url)
            put("title", title.ifBlank { url })
            put("created_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict(
            "bookmarks", null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun removeBookmark(url: String) {
        writableDatabase.delete("bookmarks", "url = ?", arrayOf(url))
    }

    fun isBookmarked(url: String): Boolean {
        readableDatabase.query(
            "bookmarks", arrayOf("id"), "url = ?", arrayOf(url), null, null, null
        ).use { return it.moveToFirst() }
    }

    fun bookmarks(): List<Bookmark> {
        val result = ArrayList<Bookmark>()
        readableDatabase.query(
            "bookmarks", arrayOf("id", "url", "title", "created_at"),
            null, null, null, null, "created_at DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    Bookmark(
                        id = cursor.getLong(0),
                        url = cursor.getString(1),
                        title = cursor.getString(2),
                        createdAt = cursor.getLong(3)
                    )
                )
            }
        }
        return result
    }

    // ---- History ------------------------------------------------------

    fun addHistory(url: String, title: String) {
        // Collapse consecutive duplicates (reloads, redirects).
        readableDatabase.query(
            "history", arrayOf("url"), null, null, null, null, "visited_at DESC", "1"
        ).use { cursor ->
            if (cursor.moveToFirst() && cursor.getString(0) == url) return
        }
        val values = ContentValues().apply {
            put("url", url)
            put("title", title.ifBlank { url })
            put("visited_at", System.currentTimeMillis())
        }
        writableDatabase.insert("history", null, values)
        // Keep the table bounded.
        writableDatabase.execSQL(
            "DELETE FROM history WHERE id NOT IN " +
                "(SELECT id FROM history ORDER BY visited_at DESC LIMIT 2000)"
        )
    }

    fun history(limit: Int = 300): List<HistoryEntry> {
        val result = ArrayList<HistoryEntry>()
        readableDatabase.query(
            "history", arrayOf("id", "url", "title", "visited_at"),
            null, null, null, null, "visited_at DESC", limit.toString()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    HistoryEntry(
                        id = cursor.getLong(0),
                        url = cursor.getString(1),
                        title = cursor.getString(2),
                        visitedAt = cursor.getLong(3)
                    )
                )
            }
        }
        return result
    }

    fun deleteHistory(id: Long) {
        writableDatabase.delete("history", "id = ?", arrayOf(id.toString()))
    }

    fun clearHistory() {
        writableDatabase.delete("history", null, null)
    }

    // ---- Tabs ---------------------------------------------------------

    fun saveTabs(tabs: List<SavedTab>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("tabs", null, null)
            for (tab in tabs) {
                val values = ContentValues().apply {
                    put("id", tab.id)
                    put("url", tab.url)
                    put("title", tab.title)
                    put("position", tab.position)
                }
                db.insert("tabs", null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun savedTabs(): List<SavedTab> {
        val result = ArrayList<SavedTab>()
        readableDatabase.query(
            "tabs", arrayOf("id", "url", "title", "position"),
            null, null, null, null, "position ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    SavedTab(
                        id = cursor.getString(0),
                        url = cursor.getString(1),
                        title = cursor.getString(2),
                        position = cursor.getInt(3)
                    )
                )
            }
        }
        return result
    }
}
