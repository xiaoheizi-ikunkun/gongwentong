package com.tongwen.app.data

/**
 * 常见的大模型服务商预置。
 *
 * 全部走 OpenAI 兼容的 /chat/completions 协议，所以换厂商只需要换 baseUrl + model。
 * 下拉里选一个，地址和模型名自动填好，用户只要贴 key。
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
            models = listOf("deepseek-chat", "deepseek-reasoner"),
            note = "便宜、中文稳，日常够用",
        ),
        Provider(
            name = "月之暗面 Kimi",
            baseUrl = "https://api.moonshot.cn/v1",
            models = listOf("moonshot-v1-8k", "moonshot-v1-32k", "moonshot-v1-128k"),
            note = "上下文长，附件多时合适",
        ),
        Provider(
            name = "智谱 GLM",
            baseUrl = "https://open.bigmodel.cn/api/paas/v4",
            models = listOf("glm-4-flash", "glm-4-air", "glm-4-plus"),
            note = "flash 有免费额度",
        ),
        Provider(
            name = "阿里通义千问",
            baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
            models = listOf("qwen-turbo", "qwen-plus", "qwen-max", "qwen-long"),
            note = "国内直连稳定",
        ),
        Provider(
            name = "OpenAI",
            baseUrl = "https://api.openai.com/v1",
            models = listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini"),
            note = "需要能连外网",
        ),
        Provider(
            name = "硅基流动 SiliconFlow",
            baseUrl = "https://api.siliconflow.cn/v1",
            models = listOf("deepseek-ai/DeepSeek-V3", "Qwen/Qwen2.5-72B-Instruct"),
            note = "一个 key 用多家模型",
        ),
    )

    /** 从已保存的 baseUrl 反查是哪家，查不到就算自定义 */
    fun match(baseUrl: String): Provider? {
        val v = baseUrl.trim().trimEnd('/')
        if (v.isEmpty()) return null
        return all.firstOrNull { it.baseUrl.trimEnd('/') == v }
    }
}
