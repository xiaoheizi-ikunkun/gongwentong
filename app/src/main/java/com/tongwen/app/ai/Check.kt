package com.tongwen.app.ai

/**
 * 引用校验：把 AI 回答里「」包裹的片段拿去原文做子串匹配。
 * 匹配不上就说明是改写或臆测，界面上给一条明示警告。
 * 这是把"防幻觉"从提示词的软约束变成代码里的硬校验。
 */
object Check {

    private val QUOTE = Regex("「([^」]{8,90})」")

    fun badQuotes(answer: String, source: String): List<String> {
        val src = source.replace(Regex("\\s+"), "")
        if (src.isEmpty()) return emptyList()
        return QUOTE.findAll(answer)
            .map { it.groupValues[1].replace(Regex("\\s+"), "") }
            .filter { it.length >= 8 && !src.contains(it) }
            .distinct()
            .take(3)
            .toList()
    }
}
