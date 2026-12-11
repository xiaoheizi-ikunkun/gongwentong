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

/** 用户手动读取出来的附件全文（给阅读器用，也给 AI 的上下文用） */
data class AttachView(val name: String, val text: String)

data class Detail(
    val title: String,
    val meta: String,
    val content: String,
    val attaches: List<Attach>,
)

data class Config(
    val colleges: List<String> = emptyList(),
    val primary: String = "",
    val identity: String = "本科生",
    val baseUrl: String = "https://api.deepseek.com/v1",
    val apiKey: String = "",
    val model: String = "deepseek-chat",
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
        fun from(o: JSONObject?): Config {
            if (o == null) return Config()
            val arr = o.optJSONArray("colleges")
            val cs = ArrayList<String>()
            if (arr != null) for (i in 0 until arr.length()) cs.add(arr.optString(i))
            return Config(
                colleges = cs,
                primary = o.optString("primary", ""),
                identity = o.optString("identity", "本科生"),
                baseUrl = o.optString("baseUrl", "https://api.deepseek.com/v1"),
                apiKey = o.optString("apiKey", ""),
                model = o.optString("model", "deepseek-chat"),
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
