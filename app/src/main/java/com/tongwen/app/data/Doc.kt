package com.tongwen.app.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

/**
 * 附件正文抽取。第一款版本支持的格式：
 *   .docx  -> word/document.xml 去标签
 *   .xlsx  -> sharedStrings + sheet1 单元格
 *   .txt/.md/.csv -> 直接按 UTF-8 读
 *   .pdf / .doc / .xls -> 返回 null（不假装解析成功，界面提示去原文看）
 */
object Doc {

    const val MAX_BYTES = 400 * 1024

    /** 模板类附件：价值在"下载填写"，AI 读它得不到结论，只给下载链接 */
    private val TEMPLATE_KEYS = listOf("申请表", "报名表", "汇总表", "模板", "填报表", "登记表", "回执", "审批表")

    fun isTemplate(name: String): Boolean = TEMPLATE_KEYS.any { name.contains(it) }

    fun extract(bytes: ByteArray, fileName: String): String? {
        if (bytes.size > MAX_BYTES) return null
        val n = fileName.lowercase()
        return try {
            when {
                n.endsWith(".docx") -> docx(bytes)
                n.endsWith(".xlsx") -> xlsx(bytes)
                n.endsWith(".txt") || n.endsWith(".md") || n.endsWith(".csv") ->
                    bytes.toString(Charsets.UTF_8)
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun docx(bytes: ByteArray): String? {
        val xml = entry(bytes, "word/document.xml")?.toString(Charsets.UTF_8) ?: return null

        // 表格必须单独还原：直接把 <w:tc> 的标签删掉，一排单元格会粘成一行天书。
        // 这里先把所有 <w:tbl> 抠出来按「行 / 单元格」拼，剩下的按段落走原逻辑。
        val sb = StringBuilder(xml.length / 3)
        var idx = 0
        for (tbl in Regex("<w:tbl(?:\\s[^>]*)?>.*?</w:tbl>", RegexOption.DOT_MATCHES_ALL).findAll(xml)) {
            sb.append(paragraphs(xml.substring(idx, tbl.range.first)))
            sb.append(table(tbl.value))
            idx = tbl.range.last + 1
        }
        sb.append(paragraphs(xml.substring(idx)))

        return sb.toString()
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex(" *\\n *"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    /** 表格之外的部分：段末换行、制表符与换行符还原，然后去标签 */
    private fun paragraphs(xml: String): String {
        val s = xml
            .replace("</w:p>", "</w:p>\n")
            .replace("<w:br/>", "\n")
            .replace("<w:tab/>", "\t")
        return unescape(s.replace(Regex("<[^>]+>"), ""))
    }

    /** 一个 <w:tbl>：每行一条，单元格之间用 " | " 隔开 */
    private fun table(tbl: String): String {
        val sb = StringBuilder()
        for (tr in Regex("<w:tr(?:\\s[^>]*)?>(.*?)</w:tr>", RegexOption.DOT_MATCHES_ALL).findAll(tbl)) {
            val cells = Regex("<w:tc(?:\\s[^>]*)?>(.*?)</w:tc>", RegexOption.DOT_MATCHES_ALL)
                .findAll(tr.groupValues[1])
                .map { tc ->
                    val inner = tc.groupValues[1]
                        .replace("<w:br/>", " ")
                        .replace("</w:p>", " ")
                    unescape(inner.replace(Regex("<[^>]+>"), ""))
                        .replace(Regex("\\s+"), " ")
                        .trim()
                }
                .toList()
            if (cells.any { it.isNotBlank() }) {
                sb.append(cells.joinToString(" | ")).append('\n')
            }
        }
        return sb.toString()
    }

    private fun xlsx(bytes: ByteArray): String? {
        val shared = ArrayList<String>()
        entry(bytes, "xl/sharedStrings.xml")?.let { b ->
            val s = b.toString(Charsets.UTF_8)
            for (si in Regex("<si>(.*?)</si>", RegexOption.DOT_MATCHES_ALL).findAll(s)) {
                val t = Regex("<t(?:\\s[^>]*)?>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
                    .findAll(si.groupValues[1])
                    .joinToString("") { it.groupValues[1] }
                shared.add(unescape(t))
            }
        }

        val sheet = entry(bytes, "xl/worksheets/sheet1.xml") ?: return null
        val s = sheet.toString(Charsets.UTF_8)
        val sb = StringBuilder()

        for (row in Regex("<row[^>]*>(.*?)</row>", RegexOption.DOT_MATCHES_ALL).findAll(s)) {
            val cells = ArrayList<String>()
            for (c in Regex("<c(?:\\s[^>]*)?>(.*?)</c>", RegexOption.DOT_MATCHES_ALL).findAll(row.groupValues[1])) {
                val head = c.groupValues[0].substringBefore('>')
                val inner = c.groupValues[1]
                val v = Regex("<v>(.*?)</v>", RegexOption.DOT_MATCHES_ALL)
                    .find(inner)?.groupValues?.get(1)
                val inline = Regex("<t(?:\\s[^>]*)?>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
                    .find(inner)?.groupValues?.get(1)
                val cell = when {
                    head.contains("t=\"s\"") && v != null ->
                        shared.getOrNull(v.toIntOrNull() ?: -1).orEmpty()
                    inline != null -> unescape(inline)
                    v != null -> v
                    else -> ""
                }
                cells.add(cell)
            }
            if (cells.any { it.isNotBlank() }) sb.append(cells.joinToString(" | ")).append('\n')
        }
        return sb.toString().trim()
    }

    private fun entry(bytes: ByteArray, name: String): ByteArray? {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val e = zis.nextEntry ?: break
                if (!e.isDirectory && e.name == name) {
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = zis.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                    }
                    return out.toByteArray()
                }
                zis.closeEntry()
            }
        }
        return null
    }

    private fun unescape(s: String): String = s
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
}
