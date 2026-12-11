package com.tongwen.app.data

/**
 * 正文的结构化片段。
 *
 * 之前是把整篇正文拼成一个 String，表格只能用 "a | b | c" 硬凑——手机屏幕窄，
 * 一行 9 列折成三四行，表头和数据行完全对不上，看着像一堆莫名其妙的竖线。
 * 现在正文和附件都按「段落 / 表格」拆开存，界面上表格用真表格渲染。
 */
sealed class Block {
    data class Para(val text: String) : Block()

    /** 行 × 列，单元格已 trim；合并单元格用空串占位保持列对齐 */
    data class Tbl(val rows: List<List<String>>) : Block()
}

object Blocks {

    /** 一行一列地拼回纯文本，给 AI 当上下文用（带表头，行列关系靠 " | " 保留） */
    fun toPlain(blocks: List<Block>): String {
        val sb = StringBuilder()
        for (b in blocks) {
            when (b) {
                is Block.Para -> if (b.text.isNotBlank()) sb.append(b.text).append("\n\n")
                is Block.Tbl -> {
                    for (r in b.rows) {
                        if (r.any { it.isNotBlank() }) sb.append(r.joinToString(" | ")).append('\n')
                    }
                    sb.append('\n')
                }
            }
        }
        return sb.toString().trim()
    }

    /**
     * 零宽字符、软换行、全角空格之类，屏幕上看着像乱码，统一清掉。
     * `_x000D_` 是 Word 把回车转义后存进 <w:t> 的字面量，删标签后会原样露出来，
     * 满篇这个最像"莫名符号"，一并去掉。
     */
    fun scrub(s: String): String = s
        .replace('\u00a0', ' ')
        .replace('\u3000', ' ')
        .replace("\u200b", "")
        .replace("\u200c", "")
        .replace("\u200d", "")
        .replace("\u200e", "")
        .replace("\u200f", "")
        .replace("\ufeff", "")
        .replace("\r", "")
        .replace(Regex("_x[0-9A-Fa-f]{4}_"), "")
}
