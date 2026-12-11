package com.tongwen.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class Db private constructor(ctx: Context) : SQLiteOpenHelper(ctx, "tongwen.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE notice(" +
                "id INTEGER PRIMARY KEY, col_id TEXT, col_name TEXT, dept TEXT, " +
                "title TEXT, date TEXT, url TEXT)"
        )
        db.execSQL("CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT)")
        db.execSQL(
            "CREATE TABLE session(" +
                "id TEXT PRIMARY KEY, title TEXT, kind TEXT, notice_id INTEGER, created INTEGER)"
        )
        db.execSQL(
            "CREATE TABLE msg(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, sid TEXT, role TEXT, content TEXT, ts INTEGER)"
        )
        db.execSQL("CREATE INDEX idx_notice_date ON notice(date)")
        db.execSQL("CREATE INDEX idx_msg_sid ON msg(sid)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 1.0 版内不做迁移
    }

    // ---------- 通知 ----------

    fun saveNotices(list: List<Notice>): Int {
        if (list.isEmpty()) return 0
        val db = writableDatabase
        var added = 0
        db.beginTransaction()
        try {
            for (n in list) {
                val exists = db.rawQuery("SELECT 1 FROM notice WHERE id=?", arrayOf(n.id.toString()))
                    .use { it.moveToFirst() }
                val cv = ContentValues().apply {
                    put("id", n.id)
                    put("col_id", n.colId)
                    put("col_name", n.colName)
                    put("dept", n.dept)
                    put("title", n.title)
                    put("date", n.date)
                    put("url", n.url)
                }
                db.insertWithOnConflict("notice", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                if (!exists) added++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return added
    }

    fun maxId(): Int {
        return readableDatabase.rawQuery("SELECT IFNULL(MAX(id),0) FROM notice", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    fun count(): Int {
        return readableDatabase.rawQuery("SELECT COUNT(*) FROM notice", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    // ---------- 进度标记（已翻到第几页 / 总页数） ----------

    fun getMetaInt(key: String, def: Int): Int = getMeta(key)?.toIntOrNull() ?: def

    fun getMeta(key: String): String? {
        return readableDatabase.rawQuery("SELECT v FROM meta WHERE k=?", arrayOf(key)).use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }

    fun setMeta(key: String, value: String) {
        val cv = ContentValues().apply {
            put("k", key)
            put("v", value)
        }
        writableDatabase.insertWithOnConflict("meta", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadNotices(limit: Int = 8000): List<Notice> {
        val out = ArrayList<Notice>()
        readableDatabase.rawQuery(
            "SELECT id,col_id,col_name,dept,title,date,url FROM notice " +
                "ORDER BY date DESC, id DESC LIMIT ?",
            arrayOf(limit.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    Notice(
                        id = c.getInt(0),
                        colId = c.getString(1) ?: "",
                        colName = c.getString(2) ?: "",
                        dept = c.getString(3) ?: "",
                        title = c.getString(4) ?: "",
                        date = c.getString(5) ?: "",
                        url = c.getString(6) ?: "",
                    )
                )
            }
        }
        return out
    }

    // ---------- 会话与消息 ----------

    fun saveSession(s: Session) {
        val cv = ContentValues().apply {
            put("id", s.id)
            put("title", s.title)
            put("kind", s.kind)
            put("notice_id", s.noticeId)
            put("created", s.created)
        }
        writableDatabase.insertWithOnConflict("session", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun renameSession(id: String, title: String) {
        writableDatabase.execSQL("UPDATE session SET title=? WHERE id=?", arrayOf(title, id))
    }

    fun deleteSession(id: String) {
        val db = writableDatabase
        db.delete("msg", "sid=?", arrayOf(id))
        db.delete("session", "id=?", arrayOf(id))
    }

    /**
     * 清掉一句都没说过的批量会话。
     * 老版本允许在空白会话上继续点「新会话」，攒出一堆同名空壳；这里在启动时收拾干净。
     * 单篇会话不动——它绑定着某条通知，重复进入会复用同一个。
     */
    fun purgeEmptyBatchSessions(): Int {
        val db = writableDatabase
        val n = db.rawQuery(
            "SELECT COUNT(*) FROM session WHERE kind='batch' " +
                "AND id NOT IN (SELECT DISTINCT sid FROM msg)",
            null,
        ).use { if (it.moveToFirst()) it.getInt(0) else 0 }
        if (n > 0) {
            db.execSQL(
                "DELETE FROM session WHERE kind='batch' " +
                    "AND id NOT IN (SELECT DISTINCT sid FROM msg)"
            )
        }
        return n
    }

    fun listSessions(limit: Int = 30): List<Session> {
        val out = ArrayList<Session>()
        readableDatabase.rawQuery(
            "SELECT id,title,kind,notice_id,created FROM session ORDER BY created DESC LIMIT ?",
            arrayOf(limit.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    Session(
                        id = c.getString(0) ?: "",
                        title = c.getString(1) ?: "",
                        kind = c.getString(2) ?: "one",
                        noticeId = c.getInt(3),
                        created = c.getLong(4),
                    )
                )
            }
        }
        return out
    }

    fun loadMessages(sid: String): List<Msg> {
        val out = ArrayList<Msg>()
        readableDatabase.rawQuery(
            "SELECT role,content FROM msg WHERE sid=? ORDER BY id ASC", arrayOf(sid),
        ).use { c ->
            while (c.moveToNext()) out.add(Msg(c.getString(0) ?: "assistant", c.getString(1) ?: ""))
        }
        return out
    }

    fun addMessage(sid: String, role: String, content: String) {
        val cv = ContentValues().apply {
            put("sid", sid)
            put("role", role)
            put("content", content)
            put("ts", System.currentTimeMillis())
        }
        writableDatabase.insert("msg", null, cv)
    }

    fun clearAll() {
        clearNotices()
        clearSessions()
    }

    /** 只清通知缓存：列表、已翻页进度都归零，会话保留 */
    fun clearNotices() {
        val db = writableDatabase
        db.execSQL("DELETE FROM notice")
        db.execSQL("DELETE FROM meta WHERE k IN ('pages_done','total_pages')")
    }

    /** 只清会话：聊天记录全删，通知缓存保留 */
    fun clearSessions() {
        val db = writableDatabase
        db.execSQL("DELETE FROM msg")
        db.execSQL("DELETE FROM session")
    }

    /** 会话与消息条数，设置页展示用 */
    fun countSessions(): Int {
        return readableDatabase.rawQuery("SELECT COUNT(*) FROM session", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    companion object {
        @Volatile
        private var inst: Db? = null

        fun get(ctx: Context): Db = inst ?: synchronized(this) {
            inst ?: Db(ctx.applicationContext).also { inst = it }
        }
    }
}
