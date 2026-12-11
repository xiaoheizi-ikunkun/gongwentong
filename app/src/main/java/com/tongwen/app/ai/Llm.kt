package com.tongwen.app.ai

import com.tongwen.app.data.Config
import com.tongwen.app.data.Net
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * OpenAI 兼容的 chat/completions 客户端。
 * 兼容 DeepSeek / Kimi / 通义 / 智谱 / OpenAI / Gemini / Claude（OpenAI 兼容层）/ OpenRouter 等，
 * 用户自己填 baseUrl + key + model。
 */
object Llm {

    data class Turn(val role: String, val content: String)

    private val JSON = "application/json".toMediaType()

    fun chat(cfg: Config, turns: List<Turn>, temperature: Double = 0.2): String {
        if (!cfg.hasAi) throw RuntimeException("还没配置 AI 模型")

        val arr = JSONArray()
        for (t in turns) {
            arr.put(JSONObject().put("role", t.role).put("content", t.content))
        }
        val body = JSONObject()
            .put("model", cfg.model)
            .put("messages", arr)
            .put("temperature", temperature)
            .put("stream", false)

        val url = cfg.baseUrl.trim().trimEnd('/') + "/chat/completions"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer " + cfg.apiKey.trim())
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(JSON))
            .build()

        Net.aiClient.newCall(req).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) {
                throw RuntimeException("接口返回 ${r.code}：" + text.take(220))
            }
            val obj = try {
                JSONObject(text)
            } catch (e: Exception) {
                throw RuntimeException("返回内容不是 JSON：" + text.take(160))
            }
            val choices = obj.optJSONArray("choices") ?: throw RuntimeException("返回缺少 choices")
            if (choices.length() == 0) throw RuntimeException("返回空结果")
            val msg = choices.optJSONObject(0)?.optJSONObject("message")
                ?: throw RuntimeException("返回缺少 message")
            return msg.optString("content").trim()
        }
    }

    /** 连通性测试。只关心能不能拿到一句正常回复。 */
    fun ping(cfg: Config): String = chat(
        cfg,
        listOf(
            Turn("system", "你是一个连通性测试。只回复两个字：正常。"),
            Turn("user", "ping"),
        ),
        0.0,
    )
}
