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

        val content = if (body != null) toText(body) else ""

        val attaches = ArrayList<Attach>()
        val seen = HashSet<String>()
        for (a in doc.select("a[href*=download.jsp]")) {
            val abs = a.absUrl("href").ifBlank { a.attr("href") }
            if (abs.isBlank() || !seen.add(abs)) continue
            val name = a.text().trim().ifBlank { "附件" }
            attaches.add(Attach(name, abs))
        }

        return Detail(title = title, meta = meta, content = content, attaches = attaches)
    }

    /** 把 HTML 正文转成保留段落结构的纯文本 */
    fun toText(root: Element): String {
        val sb = StringBuilder(4096)

        fun newline() {
            if (sb.isEmpty()) return
            if (sb[sb.length - 1] != '\n') sb.append('\n')
        }

        fun walk(n: Node) {
            if (n is TextNode) {
                sb.append(n.text())
                return
            }
            if (n !is Element) return
            val tag = n.tagName().lowercase()
            if (tag == "script" || tag == "style") return
            if (tag == "br") {
                newline()
                return
            }
            // 表格单独还原：按行拼、单元格用 " | " 分开。
            // 交给下面的通用遍历的话，一行的每个 <td> 会首尾相接连成一串，完全没法读。
            if (tag == "table") {
                newline()
                for (tr in n.select("tr")) {
                    val cells = tr.select("th, td").map {
                        it.text().replace(Regex("\\s+"), " ").trim()
                    }
                    if (cells.any { it.isNotBlank() }) {
                        sb.append(cells.joinToString(" | ")).append('\n')
                    }
                }
                newline()
                return
            }
            val block = tag in BLOCK_TAGS
            if (block) newline()
            for (c in n.childNodes()) walk(c)
            if (block) newline()
        }

        walk(root)

        return sb.toString()
            .replace('\u00a0', ' ')
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex(" *\\n *"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }
}
