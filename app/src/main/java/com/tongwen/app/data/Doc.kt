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
        val xml = entry(bytes, "word/document.xml") ?: return null
        val s = xml.toString(Charsets.UTF_8)
            .replace("</w:p>", "</w:p>\n")
            .replace("<w:br/>", "\n")
            .replace("<w:tab/>", "\t")
        return unescape(s.replace(Regex("<[^>]+>"), ""))
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex(" *\\n *"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun xlsx(bytes: ByteArray): String? {
        val shared = ArrayList<String>()
        entry(bytes, "xl/sharedStrings.xml")?.let { b ->
            val s = b.toString(Charsets.UTF_8)
            for (si in Regex("<si>(.*?)</si>", RegexOption.DOT_MATCHES_ALL).findAll(s)) {
                val t = Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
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
            for (c in Regex("<c[^>]*>(.*?)</c>", RegexOption.DOT_MATCHES_ALL).findAll(row.groupValues[1])) {
                val head = c.groupValues[0].substringBefore('>')
                val inner = c.groupValues[1]
                val v = Regex("<v>(.*?)</v>", RegexOption.DOT_MATCHES_ALL)
                    .find(inner)?.groupValues?.get(1)
                val inline = Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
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
            if (cells.any { it.isNotBlank() }) sb.append(cells.joinToString("\t")).append('\n')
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
