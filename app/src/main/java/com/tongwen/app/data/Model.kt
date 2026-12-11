package com.tongwen.app.data

import org.json.JSONArray
import org.json.JSONObject

data class Notice(
    val id: Int,
    val colId: String,
    val colName: String,
    val dept: String,
    val title: String,
    val date: String,
    val url: String,
) {
    val fromCollege: Boolean get() = Depts.isCollege(dept)
}

data class Attach(val name: String, val url: String)

/**
 * 用户手动读取出来的附件：text 给 AI 当上下文，blocks 给阅读器渲染（表格画成表格）
 */
data class AttachView(
    val name: String,
    val text: String,
    val blocks: List<Block> = emptyList(),
)

data class Detail(
    val title: String,
    val meta: String,
    /** 纯文本版正文，喂给 AI */
    val content: String,
    val attaches: List<Attach>,
    /** 结构化版正文，界面上渲染用 */
    val blocks: List<Block> = emptyList(),
)

data class Config(
    val colleges: List<String> = emptyList(),
    val primary: String = "",
    val identity: String = "本科生",
    val baseUrl: String = DEFAULT_BASE,
    val apiKey: String = "",
    val model: String = DEFAULT_MODEL,
    val onboarded: Boolean = false,
) {
    val hasAi: Boolean
        get() = apiKey.isNotBlank() && baseUrl.isNotBlank() && model.isNotBlank()

    /** 已选学院，主学院排在最前 */
    val picked: List<String>
        get() {
            val out = ArrayList<String>(colleges.size + 1)
            if (primary.isNotBlank()) out.add(primary)
            for (c in colleges) if (c != primary) out.add(c)
            return out
        }

    fun toJson(): JSONObject = JSONObject()
        .put("colleges", JSONArray(colleges))
        .put("primary", primary)
        .put("identity", identity)
        .put("baseUrl", baseUrl)
        .put("apiKey", apiKey)
        .put("model", model)
        .put("onboarded", onboarded)

    companion object {
        const val DEFAULT_MODEL = "deepseek-flash"
        const val DEFAULT_BASE = "https://api.deepseek.com/v1"

        /**
         * 已经退役的模型 ID → 现行 ID。
         *
         * 老版本把 `deepseek-chat` 当成默认值写进了手机本地，改默认常量救不了存量数据，
         * 所以读配置时统一过一遍这张表；用户在设置里重新保存后就落成新名字。
         */
        private val LEGACY: Map<String, String> = mapOf(
            "deepseek-chat" to "deepseek-flash",
            "deepseek-reasoner" to "deepseek-v4-pro",
            "deepseek-r1" to "deepseek-v4-pro",
            "gpt-4o" to "gpt-6.2-sol",
            "gpt-4o-mini" to "gpt-6.2-sol",
            "gpt-4.1" to "gpt-6.2-sol",
            "gpt-4.1-mini" to "gpt-6.2-sol",
            "glm-4-flash" to "glm-5.3-flash",
            "glm-4-plus" to "glm-5.4",
            "glm-4" to "glm-5.4",
            "moonshot-v1-8k" to "kimi-k3.1-pro",
            "moonshot-v1-32k" to "kimi-k3.1-pro",
            "qwen-plus" to "qwen3.8-flash",
            "qwen-turbo" to "qwen3.8-flash",
            "claude-3-5-sonnet-20241022" to "claude-sonnet-5-5",
            "claude-3-5-haiku-20241022" to "claude-haiku-5-5",
            "gemini-1.5-flash" to "gemini-3.8-flash",
            "gemini-2.0-flash" to "gemini-3.8-flash",
        )

        fun upgradeModel(id: String): String {
            val t = id.trim()
            if (t.isEmpty()) return DEFAULT_MODEL
            return LEGACY[t] ?: t
        }

        fun from(o: JSONObject?): Config {
            if (o == null) return Config()
            val arr = o.optJSONArray("colleges")
            val cs = ArrayList<String>()
            if (arr != null) for (i in 0 until arr.length()) cs.add(arr.optString(i))
            return Config(
                colleges = cs,
                primary = o.optString("primary", ""),
                identity = o.optString("identity", "本科生"),
                baseUrl = o.optString("baseUrl", "").ifBlank { DEFAULT_BASE },
                apiKey = o.optString("apiKey", ""),
                model = upgradeModel(o.optString("model", "")),
                onboarded = o.optBoolean("onboarded", false),
            )
        }
    }
}

/** 常用提示词。builtin 的条目"删除"只做隐藏，可一键恢复。 */
data class Preset(
    val id: String,
    val text: String,
    val builtin: Boolean = false,
    val hidden: Boolean = false,
)

data class Msg(val role: String, val text: String) {
    val fromUser: Boolean get() = role == "user"
}

/** 相关度扫描的单条结果 */
data class Hit(
    val id: Int,
    val score: Int,
    val reason: String,
    val audience: List<String> = emptyList(),
)

/** 时间窗：近 N 天或自定义起止 */
data class TimeWindow(val days: Int = 7, val from: String = "", val to: String = "") {
    val label: String
        get() = if (days > 0) "近 $days 天" else "$from 至 $to"

    fun contains(date: String): Boolean {
        if (date.length < 10) return false
        if (days > 0) {
            val daysAgo = Dates.daysAgo(date)
            return daysAgo >= 0 && daysAgo < days
        }
        return date >= from && date <= to
    }

    companion object {
        val PRESETS = listOf(
            TimeWindow(1), TimeWindow(3), TimeWindow(7), TimeWindow(15), TimeWindow(30),
        )
    }
}
