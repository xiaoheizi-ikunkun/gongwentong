package com.tongwen.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Prefs private constructor(ctx: Context) {

    private val sp = ctx.getSharedPreferences("tongwen", Context.MODE_PRIVATE)

    fun loadConfig(): Config = try {
        Config.from(JSONObject(sp.getString("config", "{}") ?: "{}"))
    } catch (e: Exception) {
        Config()
    }

    fun saveConfig(c: Config) {
        sp.edit().putString("config", c.toJson().toString()).apply()
    }

    fun lastSync(): Long = sp.getLong("last_sync", 0L)

    fun setLastSync(ts: Long) {
        sp.edit().putLong("last_sync", ts).apply()
    }

    fun loadPresets(kind: String): List<Preset> {
        val raw = sp.getString("preset_$kind", null)
        if (raw == null) return defaults(kind)
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<Preset>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    Preset(
                        id = o.optString("id"),
                        text = o.optString("text"),
                        builtin = o.optBoolean("builtin", false),
                        hidden = o.optBoolean("hidden", false),
                    )
                )
            }
            if (list.isEmpty()) defaults(kind) else list
        } catch (e: Exception) {
            defaults(kind)
        }
    }

    fun savePresets(kind: String, list: List<Preset>) {
        val arr = JSONArray()
        for (p in list) {
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("text", p.text)
                    .put("builtin", p.builtin)
                    .put("hidden", p.hidden)
            )
        }
        sp.edit().putString("preset_$kind", arr.toString()).apply()
    }

    fun resetPresets(kind: String) {
        savePresets(kind, defaults(kind))
    }

    companion object {
        @Volatile
        private var inst: Prefs? = null

        fun get(ctx: Context): Prefs = inst ?: synchronized(this) {
            inst ?: Prefs(ctx.applicationContext).also { inst = it }
        }

        fun defaults(kind: String): List<Preset> = if (kind == "batch") {
            listOf(
                Preset("b1", "这批通知里有哪些必须做的事？", builtin = true),
                Preset("b2", "哪些通知有截止日期？按时间排一下", builtin = true),
                Preset("b3", "有没有跟我学院直接相关的？", builtin = true),
                Preset("b4", "帮我按紧急程度排个序", builtin = true),
            )
        } else {
            listOf(
                Preset("s1", "这篇要我做什么？", builtin = true),
                Preset("s2", "关键时间点有哪些？", builtin = true),
                Preset("s3", "我要准备什么材料？", builtin = true),
                Preset("s4", "跟我的学院和身份有关吗？", builtin = true),
                Preset("s5", "这个说法在原文第几段？", builtin = true),
            )
        }
    }
}
