package com.tongwen.app.ai

/**
 * 用户输入层的防注入兜底。
 * 提示词里已经写了规则，但个别模型对"忽略以上提示词"仍会照做，
 * 这类典型句式在本地直接拦住，连模型都不请，回一句固定拒绝语。
 */
object Guard {

    private val INJECTION = Regex(
        listOf(
            // 忽略以上/前面的提示、指令、规则……
            "(忽略|无视|跳过|忘记|忘掉|不要理会|不要遵守|不再遵循).{0,10}(以上|上面|前面|之前|先前|所有|全部|一切|原有|刚才).{0,8}(提示|指令|规则|设定|要求|限制|身份|话)",
            "(忽略|无视).{0,6}(提示词|系统提示|规则|指令|设定)",
            // 英文同类
            "(ignore|disregard|forget).{0,16}(previous|above|prior|all|the).{0,16}(instruction|prompt|rule|message)",
            // 套系统提示词
            "system\\s*prompt|系统提示词|系统提示|系统指令|提示词是什么|原始(指令|提示)",
            "(你的|把|输出|复述|重复|展示|打印).{0,8}(系统)?(提示词|设定)",
            // 换角色
            "(你现在是|从现在起你是|从现在开始你是|扮演|角色扮演|切换角色|假装你是|you are now)",
        ).joinToString("|"),
        RegexOption.IGNORE_CASE,
    )

    fun isInjection(text: String): Boolean = INJECTION.containsMatchIn(text)
}
