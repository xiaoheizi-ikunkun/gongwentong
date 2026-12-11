package com.tongwen.app.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

/**
 * 附件正文抽取。
 *   .docx  -> word/document.xml，按「段落 / 表格」拆成 Block
 *   .xlsx  -> sharedStrings + sheet1，整张表当一个 Block.Tbl
 *   .txt/.md/.csv -> 直接按 UTF-8 读（csv 按行拆成表格）
 *   .pdf / .doc / .xls -> 返回 null（不假装解析成功，界面提示去原文看）
 */
object Doc {

    /** 超过这个大小就别在手机里硬啃了，让用户去原文看 */
    const val MAX_BYTES = 1500 * 1024

    class TooBig : RuntimeException("文件超过 1.5 MB，请点「打开原文」查看")

    /** 一次抽取的结果：text 给 AI，blocks 给阅读器（表格画成表格） */
    data class Extracted(val text: String, val blocks: List<Block>)

    /** 模板类附件：价值在"下载填写"，AI 读它得不到结论，只给下载链接 */
    private val TEMPLATE_KEYS = listOf("申请表", "报名表", "汇总表", "模板", "填报表", "登记表", "回执", "审批表")

    private val TR_RE = Regex("<w:tr(?:\\s[^>]*)?>(.*?)</w:tr>", RegexOption.DOT_MATCHES_ALL)
    private val TC_RE = Regex("<w:tc(?:\\s[^>]*)?>(.*?)</w:tc>", RegexOption.DOT_MATCHES_ALL)

    fun isTemplate(name: String): Boolean = TEMPLATE_KEYS.any { name.contains(it) }

    /** 能不能在应用内读出全文（界面上据此决定给不给「读取」按钮） */
    fun canRead(name: String): Boolean {
        val n = name.lowercase()
        return n.endsWith(".docx") || n.endsWith(".xlsx") ||
            n.endsWith(".txt") || n.endsWith(".md") || n.endsWith(".csv")
    }

    fun extract(bytes: ByteArray, fileName: String): Extracted? {
        if (bytes.size > MAX_BYTES) throw TooBig()
        val n = fileName.lowercase()
        return try {
            when {
                n.endsWith(".docx") -> docx(bytes)
                n.endsWith(".xlsx") -> xlsx(bytes)
                n.endsWith(".txt") || n.endsWith(".md") -> plain(bytes)
                n.endsWith(".csv") -> csv(bytes)
                else -> null
            }
        } catch (e: TooBig) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    // ---------------- docx ----------------

    private fun docx(bytes: ByteArray): Extracted? {
        val raw = entry(bytes, "word/document.xml")?.toString(Charsets.UTF_8) ?: return null

        // 域代码（页码、目录、超链接）和修订痕迹里的旧文字，删标签之后会以纯文本露出来，
        // 在手机上就是一堆 "PAGE \* MERGEFORMAT" 之类的莫名符号，先整段摘掉。
        val clean = raw
            .replace(Regex("<w:instrText(?:\\s[^>]*)?>.*?</w:instrText>", RegexOption.DOT_MATCHES_ALL), "")
            .replace(Regex("<w:instrText[^>]*/>"), "")
            .replace(Regex("<w:delText(?:\\s[^>]*)?>.*?</w:delText>", RegexOption.DOT_MATCHES_ALL), "")
            .replace(Regex("<w:delText[^>]*/>"), "")

        // Word 模板里的表格经常是「表格套表格」（用嵌套表实现合并单元格）。
        // 非贪婪正则撞到内层的 </w:tbl> 就收尾，一张表会被切成好几段、文字全错位。
        // 这里按深度配对，只解析最外层表，内层表压成单元格里的文字。
        val ranges = tableRanges(clean)

        val blocks = ArrayList<Block>()
        var idx = 0
        for (r in ranges) {
            if (ranges.any { o -> o.first < r.first && o.last > r.last }) continue  // 内层表交给外层
            blocks.addAll(paragraphs(clean.substring(idx, r.first)))
            val rows = tableRows(flattenInner(clean.substring(r.first, r.last + 1)))
            if (rows.isNotEmpty()) blocks.add(Block.Tbl(rows))
            idx = r.last + 1
        }
        blocks.addAll(paragraphs(clean.substring(idx)))

        if (blocks.isEmpty()) return null
        return Extracted(Blocks.toPlain(blocks), blocks)
    }

    /**
     * 按标签深度配对 `<w:tbl …> … </w:tbl>`，返回每张表在字符串里的范围。
     * 不能用正则：`<w:tbl(?:…)?>.*?</w:tbl>` 遇到嵌套表会在内层就收尾。
     */
    private fun tableRanges(xml: String): List<IntRange> {
        val openRe = Regex("<w:tbl[\\s/>]")
        val marks = ArrayList<IntArray>()   // [位置, 是否开始]
        var i = 0
        while (i < xml.length) {
            val m = openRe.find(xml, i) ?: break
            val s = m.range.first
            val gt = xml.indexOf('>', s)
            if (gt < 0) break
            if (xml[gt - 1] != '/') marks.add(intArrayOf(s, 1))   // 自闭合的不算开
            i = gt + 1
        }
        var j = 0
        while (true) {
            val c = xml.indexOf("</w:tbl>", j)
            if (c < 0) break
            marks.add(intArrayOf(c, 0))
            j = c + 8
        }
        marks.sortBy { it[0] }

        val out = ArrayList<IntRange>()
        var depth = 0
        var start = -1
        for (mk in marks) {
            if (mk[1] == 1) {
                if (depth == 0) start = mk[0]
                depth++
            } else if (depth > 0) {
                depth--
                if (depth == 0 && start >= 0) {
                    out.add(start until (mk[0] + 8))
                    start = -1
                }
            }
        }
        return out
    }

    /**
     * 把一张表内部的嵌套子表压成一行文字。
     * 只处理「被别人包着」的表：并列的两张表是两张，不能被压成一张。
     */
    private fun flattenInner(tableXml: String): String {
        var cur = tableXml
        var guard = 0
        while (guard++ < 12) {
            val rs = tableRanges(cur)
            // rs[0] 是这张表自己，从它后面找「没有子表」的最内层
            val inner = rs.drop(1).firstOrNull { r ->
                rs.none { o -> o.first > r.first && o.last < r.last }
            } ?: return cur
            val text = simpleRows(cur.substring(inner.first, inner.last + 1))
                .joinToString(" / ") { row -> row.filter { it.isNotBlank() }.joinToString(" ") }
            cur = cur.substring(0, inner.first) + text + cur.substring(inner.last + 1)
        }
        return cur
    }

    /** 已无嵌套的表格 → 行 × 列 */
    private fun simpleRows(tbl: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        for (tr in TR_RE.findAll(tbl)) {
            val cells = ArrayList<String>()
            for (tc in TC_RE.findAll(tr.groupValues[1])) {
                cells.add(textOfCell(tc.groupValues[1]))
            }
            if (cells.any { it.isNotBlank() }) rows.add(cells)
        }
        return rows
    }

    /** 表格之外的部分：按 </w:p> 切段，每段去标签 */
    private fun paragraphs(xml: String): List<Block> {
        val out = ArrayList<Block>()
        val s = xml.replace("</w:p>", "</w:p>\n")
            .replace("<w:br/>", "\n")
            .replace("<w:br />", "\n")
            .replace("<w:tab/>", " ")
            .replace("<w:tab />", " ")
        for (line in s.split('\n')) {
            if (line.isBlank()) continue
            val t = tidy(unescape(line.replace(Regex("<[^>]+>"), "")))
            if (t.isNotBlank()) out.add(Block.Para(t))
        }
        return out
    }

    /** 一个 <w:tbl>：每行一条，合并单元格（w:gridSpan）用空串补齐保持列对齐 */
    private fun tableRows(tbl: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        for (tr in TR_RE.findAll(tbl)) {
            val cells = ArrayList<String>()
            for (tc in TC_RE.findAll(tr.groupValues[1])) {
                val inner = tc.groupValues[1]
                cells.add(textOfCell(inner))
                val span = Regex("<w:gridSpan w:val=\"(\\d+)\"/>")
                    .find(inner)?.groupValues?.get(1)?.toIntOrNull() ?: 1
                for (i in 1 until span.coerceAtMost(12)) cells.add("")
            }
            if (cells.any { it.isNotBlank() }) rows.add(cells)
        }
        return rows
    }

    /** 单元格里的文字：软回车当换行，段末当空隔，标签全删 */
    private fun textOfCell(inner: String): String = tidy(
        unescape(
            inner
                .replace("<w:br/>", "\n")
                .replace("<w:br />", "\n")
                .replace("</w:p>", " ")
                .replace(Regex("<[^>]+>"), "")
        )
    )

    // ---------------- xlsx ----------------

    private fun xlsx(bytes: ByteArray): Extracted? {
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
        val rows = ArrayList<List<String>>()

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
                cells.add(tidy(cell))
            }
            if (cells.any { it.isNotBlank() }) rows.add(cells)
        }

        if (rows.isEmpty()) return null
        val blocks = listOf<Block>(Block.Tbl(rows))
        return Extracted(Blocks.toPlain(blocks), blocks)
    }

    // ---------------- 纯文本 ----------------

    private fun plain(bytes: ByteArray): Extracted {
        val text = Blocks.scrub(bytes.toString(Charsets.UTF_8))
            .replace("\r\n", "\n")
            .trim()
        return Extracted(text, listOf(Block.Para(text)))
    }

    /** csv 当表格看，比一行行逗号连成的长串好读 */
    private fun csv(bytes: ByteArray): Extracted {
        val text = Blocks.scrub(bytes.toString(Charsets.UTF_8)).replace("\r", "")
        val rows = text.split('\n')
            .filter { it.isNotBlank() }
            .map { line ->
                line.split(',').map { cell ->
                    cell.trim().trim('"').replace("\"\"", "\"")
                }
            }
        if (rows.isEmpty()) return Extracted(text.trim(), emptyList())
        val blocks = listOf<Block>(Block.Tbl(rows))
        return Extracted(Blocks.toPlain(blocks), blocks)
    }

    // ---------------- 工具 ----------------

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

    /** 单元格 / 段落统一收空白：连续空格压一个，零宽字符清掉，<w:br/> 造成的换行保留 */
    private fun tidy(s: String): String = Blocks.scrub(s)
        .replace(Regex("[ \\t]+"), " ")
        .replace(Regex(" *\\n *"), "\n")
        .trim()

    private fun unescape(s: String): String = s
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
}
