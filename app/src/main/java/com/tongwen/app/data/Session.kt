package com.tongwen.app.data

import androidx.compose.runtime.mutableStateListOf

/**
 * 一个对话会话。
 * kind = "one"   绑定单篇通知
 * kind = "batch" 绑定一批扫描结果
 *
 * 注意语义：开新会话清空的是"对话记忆"，不是"数据"。
 * 单篇会话仍然带着那篇原文，批量会话仍然带着那批扫描结果，
 * 只是不再有上一轮的问答上下文。
 */
class Session(
    val id: String,
    var title: String,
    val kind: String,
    val noticeId: Int = 0,
    val created: Long = System.currentTimeMillis(),
) {
    val messages = mutableStateListOf<Msg>()

    /** 总 AI 会话：本次扫描命中的通知 ID（不持久化，重启后仍可从消息里读到结论） */
    var scanIds: List<Int> = emptyList()
    var scanHits: List<Hit> = emptyList()
    var windowLabel: String = ""

    val isBatch: Boolean get() = kind == "batch"
}
