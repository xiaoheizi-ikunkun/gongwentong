package com.tongwen.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject

class Prefs private constructor(ctx: Context) {

    /**
     * 加密存储：AI 的 baseUrl / key / model 都落在这一份里。
     *
     * 密钥本身由 Android Keystore 保管（硬件支持的 TEE/StrongBox，取不出来），
     * 所以 shared_prefs 里的值即使被拷走也是一串密文，换台机器解不开。
     * 加密初始化失败（极少数机型 / 系统异常）时才退回普通 SharedPreferences，
     * 保证应用还能用，不至于因为读不到配置就崩。
     */
    private val sp: SharedPreferences = openSecure(ctx)

    fun loadConfig(): Config = try {
        val raw = sp.getString("config", "{}") ?: "{}"
        val o = JSONObject(raw)
        val c = Config.from(o)
        // 旧版本把退役的模型 ID 写进了本地：读的时候顺手换成现行名字并回写，
        // 免得设置页一直显示 deepseek-chat 这种已经调不通的模型。
        val saved = o.optString("model", "")
        if (saved.isNotEmpty() && saved != c.model) saveConfig(c)
        c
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
        private const val LEGACY_FILE = "tongwen"
        private const val SECURE_FILE = "tongwen_secure"

        @Volatile
        private var inst: Prefs? = null

        fun get(ctx: Context): Prefs = inst ?: synchronized(this) {
            inst ?: Prefs(ctx.applicationContext).also { inst = it }
        }

        private fun openSecure(ctx: Context): SharedPreferences {
            val legacy = ctx.getSharedPreferences(LEGACY_FILE, Context.MODE_PRIVATE)
            val secure = try {
                val mk = MasterKey.Builder(ctx, MasterKey.DEFAULT_MASTER_KEY_ALIAS)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                EncryptedSharedPreferences.create(
                    ctx,
                    SECURE_FILE,
                    mk,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                )
            } catch (e: Exception) {
                return legacy
            }

            // 从旧版本升上来：把明文配置搬进加密库，再把明文那份清空
            if (secure.all.isEmpty()) {
                val old = legacy.all
                if (old.isNotEmpty()) {
                    val ed = secure.edit()
                    for ((k, v) in old) {
                        when (v) {
                            is String -> ed.putString(k, v)
                            is Long -> ed.putLong(k, v)
                            is Int -> ed.putInt(k, v)
                            is Boolean -> ed.putBoolean(k, v)
                            is Float -> ed.putFloat(k, v)
                        }
                    }
                    ed.apply()
                    legacy.edit().clear().apply()
                }
            }
            return secure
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
