package com.tongwen.app.data

/**
 * 常见的大模型服务商预置（模型名核对于 2026-12）。
 *
 * 全部走 OpenAI 兼容的 /chat/completions 协议，所以换厂商只需要换 baseUrl + model：
 * DeepSeek、Kimi、智谱、通义、OpenAI、Gemini 都是原生支持；
 * Claude 用的是 Anthropic 官方的 OpenAI 兼容层（https://api.anthropic.com/v1/）。
 */
data class Provider(
    val name: String,
    val baseUrl: String,
    val models: List<String>,
    val note: String = "",
)

object Providers {

    val all: List<Provider> = listOf(
        Provider(
            name = "深度求索 DeepSeek",
            baseUrl = "https://api.deepseek.com/v1",
            models = listOf("deepseek-flash", "deepseek-v4-pro"),
            note = "便宜、中文稳；deepseek-flash 日常够用",
        ),
        Provider(
            name = "月之暗面 Kimi",
            baseUrl = "https://api.moonshot.cn/v1",
            models = listOf("kimi-k3.1-pro", "kimi-k2.7-code", "kimi-k2.6", "kimi-k2.5"),
            note = "上下文长，附件多时合适",
        ),
        Provider(
            name = "智谱 GLM",
            baseUrl = "https://open.bigmodel.cn/api/paas/v4",
            models = listOf("glm-5.3-flash", "glm-5.4", "glm-5.3"),
            note = "flash 便宜，有免费额度",
        ),
        Provider(
            name = "阿里通义千问",
            baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
            models = listOf("qwen3.8-flash", "qwen3.8-max", "qwen4-max"),
            note = "国内直连稳定",
        ),
        Provider(
            name = "Claude（Anthropic）",
            baseUrl = "https://api.anthropic.com/v1",
            models = listOf(
                "claude-sonnet-5-5",
                "claude-opus-5-5",
                "claude-haiku-5-5",
                "claude-fable-5-2",
            ),
            note = "走官方 OpenAI 兼容层，需要能连外网",
        ),
        Provider(
            name = "OpenAI",
            baseUrl = "https://api.openai.com/v1",
            models = listOf("gpt-6.2-sol", "gpt-6.2-astra", "gpt-6-luna"),
            note = "需要能连外网",
        ),
        Provider(
            name = "Gemini（Google）",
            baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai/",
            models = listOf("gemini-3.8-flash", "gemini-3.1-pro"),
            note = "需要能连外网",
        ),
    )

    /** 从已保存的 baseUrl 反查是哪家，查不到就算自定义 */
    fun match(baseUrl: String): Provider? {
        val v = baseUrl.trim().trimEnd('/')
        if (v.isEmpty()) return null
        return all.firstOrNull { it.baseUrl.trim().trimEnd('/') == v }
    }
}
