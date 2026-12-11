package com.tongwen.app.data

import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object Net {

    const val BASE = "https://nbw.sztu.edu.cn"

    private const val UA =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/120.0.0.0 Mobile Safari/537.36"

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    /** AI 接口单独一个更宽松的超时 */
    val aiClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(150, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    fun listUrl(page: Int, totalPages: Int = 788): String =
        if (page <= 1) {
            "$BASE/list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1029"
        } else {
            "$BASE/list.jsp?totalpage=$totalPages&PAGENUM=$page&urltype=tree.TreeTempUrl&wbtreeid=1029"
        }

    fun getText(url: String, referer: String? = null): String {
        val b = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Accept-Language", "zh-CN,zh;q=0.9")
            .header("Accept", "text/html,application/xhtml+xml,*/*;q=0.8")
        if (referer != null) b.header("Referer", referer)
        client.newCall(b.build()).execute().use { r ->
            if (!r.isSuccessful) throw RuntimeException("HTTP ${r.code}")
            val body = r.body ?: throw RuntimeException("空响应")
            return body.bytes().toString(Charsets.UTF_8)
        }
    }

    /** 下载附件；limit 为字节上限，防止把几百 MB 的东西读进内存 */
    fun download(url: String, referer: String?, limit: Long = 4_000_000L): ByteArray {
        val b = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Accept-Language", "zh-CN,zh;q=0.9")
        if (referer != null) b.header("Referer", referer)
        client.newCall(b.build()).execute().use { r ->
            if (!r.isSuccessful) throw RuntimeException("HTTP ${r.code}")
            val body = r.body ?: throw RuntimeException("空响应")
            val declared = body.contentLength()
            if (declared > limit) throw RuntimeException("附件过大（${declared / 1024} KB），已跳过")
            val stream = body.byteStream()
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val n = stream.read(buf)
                if (n < 0) break
                total += n
                if (total > limit) throw RuntimeException("附件超过 $limit 字节，已跳过")
                out.write(buf, 0, n)
            }
            return out.toByteArray()
        }
    }
}
