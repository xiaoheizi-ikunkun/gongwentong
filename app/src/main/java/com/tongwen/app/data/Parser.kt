package com.tongwen.app.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * 公文通页面解析。选择器来自对 nbw.sztu.edu.cn 的实测：
 *  列表 ul.news-ul > li
 *    类别   div.width02 a          （学工 / 教务 / 科研 …，href 带 wbtreeid）
 *    单位   div.width03 a          （发文单位，href 带 scourname）
 *    标题   div.width04 a[href*=info/]（title 属性即标题）
 *    日期   div.width06
 *  详情 h1.article-title / div.article-sm / div.v_news_content / a[href*=download.jsp]
 */
object Parser {

    private val INFO_RE = Regex("""info/(\d+)/(\d+)\.htm""")
    private val TOTAL_RE = Regex("""共(\d+)条""")
    private val PAGES_RE = Regex("""totalpage=(\d+)""")
    private val BLOCK_TAGS = setOf(
        "p", "div", "li", "tr", "table", "section", "article",
        "h1", "h2", "h3", "h4", "h5", "h6",
    )

    fun totalCount(html: String): Int =
        TOTAL_RE.find(html)?.groupValues?.get(1)?.toIntOrNull() ?: 0

    fun totalPages(html: String): Int =
        PAGES_RE.find(html)?.groupValues?.get(1)?.toIntOrNull() ?: 0

    fun parseList(html: String): List<Notice> {
        val doc = Jsoup.parse(html, Net.BASE)
        val out = ArrayList<Notice>(24)
        for (li in doc.select("ul.news-ul > li")) {
            val a = li.selectFirst("div.width04 a[href*=info/]") ?: continue
            val m = INFO_RE.find(a.attr("href")) ?: continue
            val colId = m.groupValues[1]
            val id = m.groupValues[2].toIntOrNull() ?: continue

            val title = a.attr("title").trim().ifBlank {
                a.select("span").lastOrNull()?.text()?.trim().orEmpty()
            }
            if (title.isBlank()) continue

            val dept = li.selectFirst("div.width03 a")?.text()?.trim().orEmpty()
            val colName = li.selectFirst("div.width02 a")?.text()?.trim().orEmpty()
            val date = li.selectFirst("div.width06")?.text()?.trim().orEmpty()

            out.add(
                Notice(
                    id = id,
                    colId = colId,
                    colName = colName,
                    dept = dept,
                    title = title,
                    date = date,
                    url = "${Net.BASE}/info/$colId/$id.htm",
                )
            )
        }
        return out
    }

    fun parseDetail(html: String, pageUrl: String): Detail {
        val doc = Jsoup.parse(html, pageUrl)
        doc.select("script,style").remove()

        val title = doc.selectFirst("h1.article-title")?.text()?.trim().orEmpty()
        val meta = doc.selectFirst("div.article-sm")?.text()?.trim().orEmpty()

        val body = doc.selectFirst("div.v_news_content")
            ?: doc.selectFirst("#vsb_content")
            ?: doc.selectFirst("div.neirong")

        val blocks = if (body != null) toBlocks(body) else emptyList()
        val content = Blocks.toPlain(blocks)

        val attaches = ArrayList<Attach>()
        val seen = HashSet<String>()
        for (a in doc.select("a[href*=download.jsp]")) {
            val abs = a.absUrl("href").ifBlank { a.attr("href") }
            if (abs.isBlank() || !seen.add(abs)) continue
            val name = a.text().trim().ifBlank { "附件" }
            attaches.add(Attach(name, abs))
        }

        return Detail(
            title = title,
            meta = meta,
            content = content,
            attaches = attaches,
            blocks = blocks,
        )
    }

    /** 纯文本版正文（给 AI） */
    fun toText(root: Element): String = Blocks.toPlain(toBlocks(root))

    /**
     * 正文拆成「段落 / 表格」两种片段。
     *
     * 表格不再拍扁成一行：一行的 9 个 <td> 首尾相接，手机上折行后表头和数据完全对不上。
     */
    fun toBlocks(root: Element): List<Block> {
        val out = ArrayList<Block>()
        val buf = StringBuilder()

        fun flush() {
            val t = tidy(buf.toString())
            if (t.isNotBlank()) out.add(Block.Para(t))
            buf.setLength(0)
        }

        fun walk(n: Node) {
            if (n is TextNode) {
                buf.append(n.text())
                return
            }
            if (n !is Element) return
            val tag = n.tagName().lowercase()
            if (tag == "script" || tag == "style") return
            if (tag == "br") {
                buf.append('\n')
                return
            }
            if (tag == "img") {
                // 公文正文里红头、公章都是图片，直接跳过会让正文突然缺一段，留个记号
                buf.append("[图片]")
                return
            }
            if (tag == "table") {
                flush()
                val rows = rowsOf(n)
                if (rows.isNotEmpty()) out.add(Block.Tbl(rows))
                return
            }
            // th/td 不应该单独出现在这里，交给 table 分支统一处理
            if (tag == "td" || tag == "th" || tag == "tr" || tag == "tbody" || tag == "thead") return
            val block = tag in BLOCK_TAGS
            if (block) flush()
            for (c in n.childNodes()) walk(c)
            if (block) flush()
        }

        walk(root)
        flush()
        return out
    }

    /** 取一个 <table> 的行列，colspan 用空格补齐保证列对齐；嵌套表里的行不算在内 */
    private fun rowsOf(t: Element): List<List<String>> {
        val rows = ArrayList<List<String>>()
        for (tr in t.select("tr")) {
            // 网页正文里也常见「表格套表格」做合并单元格，内层的 <tr> 不能被重复算进来，
            // 否则一张 5 行的表会被读成几十行、列数全乱。
            val owner = tr.parents().firstOrNull { it.tagName().equals("table", true) }
            if (owner != null && owner !== t) continue

            val cells = ArrayList<String>()
            for (cell in tr.children()) {
                val tag = cell.tagName().lowercase()
                if (tag != "td" && tag != "th") continue
                cells.add(tidy(cell.text().replace('\n', ' ')))
                val span = cell.attr("colspan").toIntOrNull() ?: 1
                for (i in 1 until span.coerceAtMost(12)) cells.add("")
            }
            if (cells.any { it.isNotBlank() }) rows.add(cells)
        }
        return rows
    }

    /** 收掉多余空白，但保留 <br> 造成的换行 */
    private fun tidy(s: String): String {
        val flat = Blocks.scrub(s)
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex(" *\\n *"), "\n")
            .replace(Regex("\\n{2,}"), "\n")
        return flat.trim()
    }
}
