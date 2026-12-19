package com.tongwen.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tongwen.app.ai.Check
import com.tongwen.app.ai.Llm
import com.tongwen.app.ai.Prompts
import com.tongwen.app.data.AttachView
import com.tongwen.app.data.Config
import com.tongwen.app.data.Dates
import com.tongwen.app.data.Depts
import com.tongwen.app.data.Detail
import com.tongwen.app.data.Doc
import com.tongwen.app.data.Hit
import com.tongwen.app.data.Msg
import com.tongwen.app.data.Net
import com.tongwen.app.data.Notice
import com.tongwen.app.data.Parser
import com.tongwen.app.data.Preset
import com.tongwen.app.data.Session
import com.tongwen.app.data.TimeWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.UUID

sealed interface ScanState {
    data object Idle : ScanState
    data class Running(val done: Int, val total: Int) : ScanState
    data class Done(val at: Long, val hits: Int, val scanned: Int) : ScanState
    data class Error(val msg: String) : ScanState
}

sealed interface Overlay {
    data class Detail(val n: Notice) : Overlay
    data class Chat(val s: Session) : Overlay
}

class AppViewModel : ViewModel() {

    // ---------------- 配置 ----------------
    var cfg by mutableStateOf(App.prefs.loadConfig())
        private set

    var presetsOne by mutableStateOf(App.prefs.loadPresets("one"))
        private set
    var presetsBatch by mutableStateOf(App.prefs.loadPresets("batch"))
        private set

    fun saveConfig(c: Config) {
        cfg = c
        App.prefs.saveConfig(c)
    }

    // ---------------- 导航 ----------------
    /** 底部导航：0 首页 / 1 AI 速览 / 2 设置 */
    var tab by mutableStateOf(0)
    /** 首页内部的页签：0 校级通知 / 1 我的学院 / 2 其他学院（跟底部导航是两个独立状态） */
    var bucket by mutableStateOf(0)
    var overlay by mutableStateOf<Overlay?>(null)

    fun openDetail(n: Notice) {
        fromDetail = null
        // 每次进详情都从正文开始（上一次的附件阅读状态不遗留）
        attachView = null
        attachMsg = null
        overlay = Overlay.Detail(n)
        loadDetailInto(n)
    }

    fun openSettings() {
        tab = 2
        overlay = null
    }

    fun back() {
        val fd = fromDetail
        if (overlay is Overlay.Chat && fd != null) {
            fromDetail = null
            overlay = Overlay.Detail(fd)
            loadDetailInto(fd)
        } else {
            overlay = null
            attachView = null
        }
    }

    /** 从详情页进入对话时记住来源，返回键能回到原文 */
    private var fromDetail: Notice? = null

    // ---------------- 列表 ----------------
    var feed by mutableStateOf<List<Notice>>(emptyList())
        private set
    var syncing by mutableStateOf(false)
        private set
    var syncMsg by mutableStateOf("")
    var lastSync by mutableStateOf(0L)
        private set

    private var booted = false

    /** 首页一次调多少页、库里最多留多少条 */
    private val firstRunPages = 20
    private val incrPages = 5

    /** 已经翻到第几页 / 全站共几页（存进 DB，重启不回退） */
    var pagesDone by mutableStateOf(0)
        private set
    var pagesTotal by mutableStateOf(788)
        private set

    /** 正在往前翻历史 */
    var loadingPages by mutableStateOf(false)
        private set
    var pageMsg by mutableStateOf("")
    /** 设置页执行清空后的提示文案 */
    var cacheNotice by mutableStateOf("")
    private var stopFlag = false

    fun boot() {
        if (booted) return
        booted = true
        feed = App.db.loadNotices()
        pagesDone = App.db.getMetaInt("pages_done", 0)
        pagesTotal = App.db.getMetaInt("total_pages", 788)
        lastSync = App.prefs.lastSync()
        App.db.purgeEmptyBatchSessions()   // 顺手清掉历史遗留的空白会话
        sessions.addAll(App.db.listSessions())
        sync()
    }

    fun sync() {
        if (syncing || loadingPages) return
        syncing = true
        val firstRun = App.db.maxId() == 0
        syncMsg = if (firstRun) "首次加载，正在拉取 $firstRunPages 页…" else "正在检查更新…"
        viewModelScope.launch {
            try {
                val pair = withContext(Dispatchers.IO) {
                    fetchIncremental(firstRun) { p, m, n ->
                        if (firstRun) syncMsg = "首次加载 第 $p/$m 页 · 已抓 $n 条"
                    }
                }
                feed = pair.second
                pagesDone = App.db.getMetaInt("pages_done", pagesDone)
                pagesTotal = App.db.getMetaInt("total_pages", pagesTotal)
                lastSync = System.currentTimeMillis()
                App.prefs.setLastSync(lastSync)
                syncMsg = if (pair.first > 0) "新增 ${pair.first} 条 · 共 ${feed.size} 条" else "已是最新"
            } catch (e: Exception) {
                syncMsg = "更新失败：" + (e.message ?: "网络异常")
                if (feed.isEmpty()) feed = App.db.loadNotices()
            } finally {
                syncing = false
            }
        }
    }

    /** 接着上一页继续往前翻，pages 页；all=true 时一直翻到底 */
    fun loadMore(pages: Int = 20) {
        if (loadingPages) {
            stopFlag = true
            return
        }
        deepLoad(pages, false)
    }

    fun loadMoreAll() {
        if (loadingPages) {
            stopFlag = true
            return
        }
        deepLoad(0, true)
    }

    private fun deepLoad(pages: Int, all: Boolean) {
        if (syncing) return
        loadingPages = true
        stopFlag = false
        viewModelScope.launch {
            var added = 0
            try {
                var p = (if (pagesDone < 1) 1 else pagesDone + 1)
                val end = if (all) pagesTotal else minOf(pagesDone + pages, pagesTotal)
                var sinceReload = 0
                while (p <= end && !stopFlag) {
                    val html = withContext(Dispatchers.IO) { Net.getText(Net.listUrl(p, pagesTotal)) }
                    val tp = withContext(Dispatchers.IO) { Parser.totalPages(html) }
                    if (tp > 0) pagesTotal = tp
                    val items = withContext(Dispatchers.IO) { Parser.parseList(html) }
                    if (items.isEmpty()) break
                    added += withContext(Dispatchers.IO) { App.db.saveNotices(items) }
                    pagesDone = p
                    withContext(Dispatchers.IO) { App.db.setMeta("pages_done", p.toString()) }
                    pageMsg = "第 $p / $pagesTotal 页 · 本次新增 $added 条"
                    sinceReload++
                    if (sinceReload >= 5) {
                        sinceReload = 0
                        feed = withContext(Dispatchers.IO) { App.db.loadNotices() }
                    }
                    p++
                    if (p <= end && !stopFlag) delay(400)
                }
                feed = withContext(Dispatchers.IO) { App.db.loadNotices() }
                pageMsg = if (stopFlag) "已停在 $pagesDone / $pagesTotal 页" else "已加载到 $pagesDone / $pagesTotal 页"
            } catch (e: Exception) {
                pageMsg = "加载失败：" + (e.message ?: "网络异常")
            } finally {
                loadingPages = false
                stopFlag = false
            }
        }
    }

    private fun fetchIncremental(firstRun: Boolean, onPage: (Int, Int, Int) -> Unit): Pair<Int, List<Notice>> {
        val cachedMax = App.db.maxId()
        var totalPages = App.db.getMetaInt("total_pages", 788)
        if (totalPages < 2) totalPages = 788
        var page = 1
        val maxPages = if (firstRun) firstRunPages else incrPages
        val cap = if (firstRun) firstRunPages * 20 else 140
        val buf = ArrayList<Notice>()
        var stop = false
        var deepest = App.db.getMetaInt("pages_done", 0)

        while (page <= maxPages && !stop) {
            val html = Net.getText(Net.listUrl(page, totalPages))
            val tp = Parser.totalPages(html)
            if (tp > 0) totalPages = tp
            val items = Parser.parseList(html)
            if (items.isEmpty()) break
            buf.addAll(items)
            deepest = maxOf(deepest, page)
            onPage(page, maxPages, buf.size)
            if (!firstRun && cachedMax > 0 && items.any { it.id <= cachedMax }) stop = true
            if (buf.size >= cap) stop = true
            page++
            if (!stop) Thread.sleep(if (firstRun) 240 else 450)
        }
        val added = App.db.saveNotices(buf)
        if (deepest < 1) deepest = maxOf(1, page - 1)
        App.db.setMeta("pages_done", deepest.toString())
        App.db.setMeta("total_pages", totalPages.toString())
        return added to App.db.loadNotices()
    }

    /** 0 校级 / 1 我的学院 / 2 其他学院 */
    fun bucketOf(n: Notice): Int {
        if (n.dept.isNotEmpty() && n.dept in cfg.picked) return 1
        return if (n.fromCollege) 2 else 0
    }

    fun feedFor(bucket: Int): List<Notice> = feed.filter { n ->
        Depts.visibleTo(n.dept, cfg.identity) && bucketOf(n) == bucket
    }

    fun countFor(bucket: Int): Int = feedFor(bucket).size

    // ---------------- 详情 ----------------
    var detailData by mutableStateOf<Detail?>(null)
        private set
    var detailLoading by mutableStateOf(false)
        private set
    var detailError by mutableStateOf<String?>(null)
        private set
    var attachMsg by mutableStateOf<String?>(null)
    /** 当前正在看的附件全文，非空时详情页切成阅读器 */
    var attachView by mutableStateOf<AttachView?>(null)
        private set
    /** 正在读取的附件（按 url 记，附件重名也不会串） */
    var attachLoading by mutableStateOf<Set<String>>(emptySet())
        private set
    /** 已经读出来的附件全文缓存：退出详情再进来，按钮变「再看」，点开不重新下载 */
    val attachCache = mutableStateMapOf<String, AttachView>()

    private val detailCache = HashMap<Int, Detail>()
    private val sourceCache = HashMap<Int, String>()
    private val batchCache = HashMap<String, String>()
    private var currentDetail: Notice? = null

    fun loadDetailInto(n: Notice) {
        currentDetail = n
        if (detailCache.containsKey(n.id)) {
            detailData = detailCache[n.id]
            detailError = null
            detailLoading = false
            return
        }
        detailData = null
        detailError = null
        detailLoading = true
        viewModelScope.launch {
            try {
                val d = withContext(Dispatchers.IO) { loadDetail(n) }
                if (currentDetail?.id == n.id) detailData = d
            } catch (e: Exception) {
                if (currentDetail?.id == n.id) detailError = e.message ?: "读取失败"
            } finally {
                if (currentDetail?.id == n.id) detailLoading = false
            }
        }
    }

    private fun loadDetail(n: Notice): Detail {
        detailCache[n.id]?.let { return it }
        val html = Net.getText(n.url)
        val d = Parser.parseDetail(html, n.url)
        if (d.content.isBlank() && d.attaches.isEmpty()) {
            throw RuntimeException("正文没解析出来，页面结构可能变了，请打开原文查看")
        }
        detailCache[n.id] = d
        return d
    }

    /** 「读取 / 再看」统一入口：已经读过的直接从缓存打开，不再走一遍网络 */
    fun openAttach(a: com.tongwen.app.data.Attach) {
        val cached = attachCache[a.url]
        if (cached != null) {
            attachView = cached
            return
        }
        readAttach(a)
    }

    fun readAttach(a: com.tongwen.app.data.Attach, forAi: Boolean = true) {
        val n = currentDetail
        if (n == null) {
            toast("页面还没加载完，稍等一下再点")
            return
        }
        // 已知读不了的格式就别下载了：附件动辄几 MB，等半分钟再报错最像"没反应"
        val lower = a.name.lowercase()
        when {
            lower.endsWith(".pdf") -> {
                toast("PDF 不能在应用内解析，点旁边的「下载」用系统应用打开")
                return
            }

            lower.endsWith(".doc") || lower.endsWith(".xls") || lower.endsWith(".wps") -> {
                toast("旧版 Office 格式读不了，点「下载」后用 WPS 打开")
                return
            }

            lower.endsWith(".zip") || lower.endsWith(".rar") || lower.endsWith(".7z") -> {
                toast("这是压缩包，点「下载」再说")
                return
            }
        }
        if (a.url in attachLoading) {
            toast("《${a.name}》正在读，稍等")
            return
        }
        attachLoading = attachLoading + a.url
        attachMsg = "正在读取《${a.name}》…"
        viewModelScope.launch {
            try {
                val ex = withContext(Dispatchers.IO) {
                    Doc.extract(Net.download(a.url, n.url), a.name)
                        ?: throw RuntimeException(unsupported(a.name))
                }
                val view = AttachView(a.name, ex.text, ex.blocks)
                attachCache[a.url] = view
                attachMsg = "《${a.name}》已读取，共 ${ex.text.length} 字"
                sourceCache.remove(n.id)  // 正文缓存作废，下次提问会带上这份附件
                // 读完还停在这篇详情上才自动打开阅读器；人已经退出去了就把结果留在缓存里
                if ((overlay as? Overlay.Detail)?.n?.id == n.id && currentDetail?.id == n.id) {
                    attachView = view
                } else {
                    toast("《${a.name}》已读取，回到原文可见")
                }
            } catch (e: Exception) {
                // 多个附件时提示会落在列表最下面，屏幕上根本看不到，所以再弹一次
                val msg = "《${a.name}》读取失败：" + (e.message ?: "网络异常")
                attachMsg = msg
                toast(msg)
            } finally {
                attachLoading = attachLoading - a.url
            }
        }
    }

    private fun toast(msg: String) {
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            android.widget.Toast.makeText(App.ctx, msg, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    fun closeAttach() {
        attachView = null
    }

    private fun unsupported(name: String): String {
        val lower = name.lowercase()
        return when {
            lower.endsWith(".pdf") -> "PDF 暂不支持在应用内解析，请点「打开原文」查看"
            lower.endsWith(".doc") || lower.endsWith(".xls") -> "旧版 Word/Excel 格式暂不支持，请打开原文查看"
            else -> "该格式暂不支持解析"
        }
    }

    // ---------------- 会话 ----------------
    val sessions = mutableStateListOf<Session>()
    var active by mutableStateOf<Session?>(null)
    var chatBusy by mutableStateOf(false)
        private set
    var chatError by mutableStateOf<String?>(null)

    fun openChatFor(n: Notice) {
        val s = sessions.firstOrNull { it.kind == "one" && it.noticeId == n.id }
            ?: Session(
                id = UUID.randomUUID().toString(),
                title = n.title.take(20),
                kind = "one",
                noticeId = n.id,
            ).also {
                App.db.saveSession(it)
                sessions.add(0, it)
            }
        if (s.messages.isEmpty()) s.messages.addAll(App.db.loadMessages(s.id))
        active = s
        chatError = null
        fromDetail = n
        overlay = Overlay.Chat(s)
    }

    fun switchSession(s: Session) {
        if (s.messages.isEmpty()) s.messages.addAll(App.db.loadMessages(s.id))
        active = s
        chatError = null
        fromDetail = null
        overlay = Overlay.Chat(s)
        if (s.isBatch) {
            tab = 1
            batchShowSetup = false
        }
    }

    fun renameSession(s: Session, title: String) {
        if (title.isBlank()) return
        s.title = title.take(30)
        App.db.renameSession(s.id, s.title)
    }

    fun deleteSession(s: Session) {
        App.db.deleteSession(s.id)
        sessions.remove(s)
        if (active?.id == s.id) {
            active = null
            overlay = null
        }
    }

    /**
     * 开新会话 = 回到扫描页重新选时间范围。
     *
     * 每次扫描本来就会新建一个会话（见 [startScan]），所以这里不复制旧的命中结果，
     * 只把当前会话收进历史、把界面退回扫描配置页。
     * 如果当前会话一句都没说过，顺手删掉，免得会话列表里留一堆空壳。
     */
    fun newBatchSession() {
        val old = active ?: return
        if (!old.isBatch) return
        if (old.messages.isEmpty()) {
            App.db.deleteSession(old.id)
            sessions.remove(old)
        }
        active = null
        hits = emptyList()
        hitMap.clear()
        scanState = ScanState.Idle
        chatError = null
        overlay = null
        batchShowSetup = true
    }

    fun send(text: String) {
        val s = active ?: return
        if (text.isBlank() || chatBusy) return
        chatBusy = true
        chatError = null
        s.messages.add(Msg("user", text))
        App.db.addMessage(s.id, "user", text)
        viewModelScope.launch {
            try {
                val answer = withContext(Dispatchers.IO) { ask(s, text) }
                s.messages.add(Msg("assistant", answer))
                App.db.addMessage(s.id, "assistant", answer)
            } catch (e: Exception) {
                val m = e.message ?: "请求失败"
                chatError = m
                s.messages.add(Msg("assistant", "（出错了：$m）"))
            } finally {
                chatBusy = false
            }
        }
    }

    private fun ask(s: Session, question: String): String {
        if (!cfg.hasAi) throw RuntimeException("还没配置 AI 模型，去「设置 → 模型接入」填一下")
        // 防注入兜底：明显在套规则/换角色的话，本地直接拒绝，不发给模型
        if (com.tongwen.app.ai.Guard.isInjection(question)) {
            return if (s.isBatch) "我只回答与本次扫描通知有关的问题。"
            else "我只回答与这篇通知有关的问题。"
        }
        val system: String
        val base: String
        val peers = cfg.picked.joinToString("、").ifBlank { "未设置" }

        if (s.isBatch) {
            base = batchSource(s)
            system = Prompts.batchSystem(cfg.identity, peers, s.scanIds.size, base)
        } else {
            val n = feed.firstOrNull { it.id == s.noticeId }
                ?: throw RuntimeException("这篇通知不在本地缓存里了，请回首页重新打开")
            base = singleSource(n)
            system = Prompts.singleSystem(cfg.identity, peers, n.title, base)
        }

        val turns = ArrayList<Llm.Turn>()
        turns.add(Llm.Turn("system", system))
        // 历史只带最近 8 条，且每轮都重新注入原文（不依赖上一轮的记忆压缩）
        for (m in s.messages.dropLast(1).takeLast(8)) {
            turns.add(Llm.Turn(if (m.fromUser) "user" else "assistant", m.text))
        }
        turns.add(Llm.Turn("user", question))

        var answer = Llm.chat(cfg, turns, 0.2)
        val bad = Check.badQuotes(answer, base)
        if (bad.isNotEmpty()) {
            answer += "\n\n〔引用校验〕有 ${bad.size} 处引号内文字没能在原文里逐字找到，可能是改写，请以原文为准。"
        }
        return answer
    }

    /** 单篇：正文 + 最多两个非模板附件 */
    private fun singleSource(n: Notice): String {
        sourceCache[n.id]?.let { return it }
        val d = loadDetail(n)
        val sb = StringBuilder()
        sb.append(Prompts.clamp(d.content, Prompts.BODY_BUDGET))

        var budget = Prompts.ATTACH_BUDGET
        val picks = d.attaches.filter { !Doc.isTemplate(it.name) }.take(2)
        for (a in picks) {
            if (budget <= 800) break
            val text = runCatching {
                Doc.extract(Net.download(a.url, n.url), a.name)?.text
            }.getOrNull()
            if (text.isNullOrBlank()) continue
            val piece = Prompts.clamp(text, minOf(budget, 12_000))
            sb.append("\n\n【附件：").append(a.name).append("】\n").append(piece)
            budget -= piece.length
        }
        val out = sb.toString()
        sourceCache[n.id] = out
        return out
    }

    /** 跨篇：命中的前 20 条，每条正文只取前 1200 字 */
    private fun batchSource(s: Session): String {
        batchCache[s.id]?.let { return it }
        val sb = StringBuilder()
        var budget = 18_000
        for (id in s.scanIds.take(20)) {
            if (budget <= 0) break
            val n = feed.firstOrNull { it.id == id } ?: continue
            val d = runCatching { loadDetail(n) }.getOrNull()
            val body = Prompts.clamp(d?.content.orEmpty(), minOf(1_200, budget))
            val hit = s.scanHits.firstOrNull { it.id == id }
            sb.append("\n■ ").append(n.title).append('\n')
                .append("发文单位：").append(n.dept).append("　日期：").append(n.date).append('\n')
            if (hit != null && hit.reason.isNotBlank()) {
                sb.append("初判相关理由：").append(hit.reason).append('\n')
            }
            sb.append(body).append('\n')
            budget -= (body.length + 90)
        }
        val out = sb.toString()
        batchCache[s.id] = out
        return out
    }

    // ---------------- 相关度扫描 ----------------
    var scanState by mutableStateOf<ScanState>(ScanState.Idle)

    /**
     * AI 速览这一页当前显示"扫描配置"还是"上次的对话"。
     * 与 active 分开：从底部导航进来永远先看到扫描页，点会话列表才进对话。
     */
    var batchShowSetup by mutableStateOf(true)
    var hits by mutableStateOf<List<Hit>>(emptyList())
        private set
    var scanWindow by mutableStateOf(TimeWindow(7))
    var scanIncludeOther by mutableStateOf(false)
    var scanKeyword by mutableStateOf("")

    fun candidatesFor(w: TimeWindow, includeOther: Boolean, kw: String): List<Notice> =
        feed.filter { n ->
            Depts.visibleTo(n.dept, cfg.identity) &&
                w.contains(n.date) &&
                (includeOther || bucketOf(n) != 2) &&
                (kw.isBlank() || n.title.contains(kw))
        }

    fun startScan() {
        if (!cfg.hasAi) {
            scanState = ScanState.Error("还没配置 AI 模型，去「设置 → 模型接入」填一下")
            return
        }
        if (scanState is ScanState.Running) return
        val w = scanWindow
        val cands = candidatesFor(w, scanIncludeOther, scanKeyword)
        if (cands.isEmpty()) {
            scanState = ScanState.Error("这个范围里没有通知，换个时间窗或关键词试试")
            return
        }

        viewModelScope.launch {
            scanState = ScanState.Running(0, cands.size)
            hitMap.clear()
            try {
                val acc = ArrayList<Hit>()
                var done = 0
                for (ch in cands.chunked(12)) {
                    val got = withContext(Dispatchers.IO) {
                        runCatching { scanChunk(ch) }.getOrDefault(emptyList())
                    }
                    acc.addAll(got)
                    done += ch.size
                    scanState = ScanState.Running(minOf(done, cands.size), cands.size)
                    if (done < cands.size) delay(350)
                }
                val usable = acc.filter { it.score >= 45 }.sortedByDescending { it.score }
                hits = usable
                for (h in usable) hitMap[h.id] = h
                scanState = ScanState.Done(System.currentTimeMillis(), usable.size, cands.size)

                val s = Session(
                    id = UUID.randomUUID().toString(),
                    title = w.label + " · " + usable.size + " 条命中",
                    kind = "batch",
                )
                s.scanIds = usable.map { it.id }
                s.scanHits = usable
                s.windowLabel = w.label
                App.db.saveSession(s)
                sessions.add(0, s)
                val greeting = "本次扫描：" + w.label + "，共检查 " + cands.size +
                    " 条，命中 " + usable.size + " 条。命中列表在上方，点开可以看原文；" +
                    "也可以直接问我，比如「哪些有截止日期」「跟我学院直接相关的有哪些」。"
                s.messages.add(Msg("assistant", greeting))
                App.db.addMessage(s.id, "assistant", greeting)
                active = s
                batchShowSetup = false
            } catch (e: Exception) {
                scanState = ScanState.Error(e.message ?: "扫描失败")
            }
        }
    }

    private fun scanChunk(chunk: List<Notice>): List<Hit> {
        val lines = chunk.joinToString("\n") { "${it.id} | ${it.date} | ${it.dept} | ${it.title}" }
        val sys = Prompts.scanSystem(cfg.identity, cfg.picked.joinToString("、").ifBlank { "未设置" })
        val ans = Llm.chat(cfg, listOf(Llm.Turn("system", sys), Llm.Turn("user", lines)), 0.1)
        val arr = JSONArray(Prompts.pickArray(ans))
        val out = ArrayList<Hit>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optInt("id", -1)
            if (id < 0) continue
            val aud = ArrayList<String>()
            o.optJSONArray("audience")?.let { a ->
                for (j in 0 until a.length()) aud.add(a.optString(j))
            }
            out.add(
                Hit(
                    id = id,
                    score = o.optInt("score", 0).coerceIn(0, 100),
                    reason = o.optString("reason", "").take(40),
                    audience = aud,
                )
            )
        }
        return out
    }

    private val hitMap = HashMap<Int, Hit>()

    fun hitFor(id: Int): Hit? = hitMap[id]

    // ---------------- 提示词管理 ----------------
    fun savePresets(kind: String, list: List<Preset>) {
        if (kind == "batch") {
            presetsBatch = list
            App.prefs.savePresets("batch", list)
        } else {
            presetsOne = list
            App.prefs.savePresets("one", list)
        }
    }

    fun addPreset(kind: String, text: String) {
        if (text.isBlank()) return
        val cur = if (kind == "batch") presetsBatch else presetsOne
        savePresets(kind, cur + Preset("u" + System.currentTimeMillis(), text.trim()))
    }

    fun hidePreset(kind: String, p: Preset) {
        val cur = if (kind == "batch") presetsBatch else presetsOne
        savePresets(kind, cur.map { if (it.id == p.id) it.copy(hidden = true) else it })
    }

    fun deletePreset(kind: String, p: Preset) {
        val cur = if (kind == "batch") presetsBatch else presetsOne
        // 内置条目只隐藏，可恢复；自建条目才真删
        if (p.builtin) hidePreset(kind, p) else savePresets(kind, cur.filter { it.id != p.id })
    }

    fun restorePresets(kind: String) {
        App.prefs.resetPresets(kind)
        val d = App.prefs.loadPresets(kind)
        if (kind == "batch") presetsBatch = d else presetsOne = d
    }

    // ---------------- 杂项 ----------------
    var pingMsg by mutableStateOf<String?>(null)
    var pinging by mutableStateOf(false)
        private set

    fun ping(c: Config) {
        if (pinging) return
        pinging = true
        pingMsg = null
        viewModelScope.launch {
            try {
                val r = withContext(Dispatchers.IO) { Llm.ping(c) }
                pingMsg = "连接成功：" + r.take(40)
            } catch (e: Exception) {
                pingMsg = "连接失败：" + (e.message ?: "未知错误")
            } finally {
                pinging = false
            }
        }
    }

    /** 只清会话：聊天记录全清，通知和扫描结果保留 */
    fun clearSessions() {
        App.db.clearSessions()
        sessions.clear()
        active = null
        chatError = null
        if (overlay is Overlay.Chat) overlay = null
        cacheNotice = "会话已清空"
    }

    /** 只清通知：列表与翻页进度归零，会话保留；清完立刻重新同步一次 */
    fun clearNotices() {
        App.db.clearNotices()
        detailCache.clear()
        sourceCache.clear()
        batchCache.clear()
        hitMap.clear()
        feed = emptyList()
        pagesDone = 0
        pagesTotal = 788
        scanState = ScanState.Idle
        hits = emptyList()
        cacheNotice = "通知缓存已清空"
        sync()
    }

    fun clearCache() {
        App.db.clearAll()
        detailCache.clear()
        sourceCache.clear()
        batchCache.clear()
        hitMap.clear()
        feed = emptyList()
        pagesDone = 0
        pagesTotal = 788
        sessions.clear()
        active = null
        overlay = null
        scanState = ScanState.Idle
        hits = emptyList()
        cacheNotice = "缓存已清空"
        sync()
    }

    fun estimateText(w: TimeWindow): String {
        val n = candidatesFor(w, scanIncludeOther, scanKeyword).size
        return "将检查约 $n 条"
    }

    fun todayHint(): String {
        val t = Dates.today()
        return t
    }
}
