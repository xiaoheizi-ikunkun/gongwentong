package com.tongwen.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tongwen.app.data.Block

/**
 * 正文 / 附件正文的统一渲染：段落走文字，表格画成真表格。
 *
 * 之前表格被拍成一行 "a | b | c"，手机上折行之后表头和数据完全对不上，
 * 满屏竖线看着像乱码。这里按行按列画格子，超宽就横向滑。
 */
@Composable
fun BlockList(
    blocks: List<Block>,
    fallback: String = "",
    fontSize: TextUnit = 15.sp,
    lineHeight: TextUnit = 26.sp,
) {
    val cs = MaterialTheme.colorScheme
    if (blocks.isEmpty()) {
        if (fallback.isNotBlank()) {
            SelectionContainer {
                Text(
                    text = fallback,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    color = cs.onSurface,
                )
            }
        }
        return
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        for (b in blocks) {
            when (b) {
                is Block.Para -> Text(
                    text = b.text,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    color = cs.onSurface,
                )

                is Block.Tbl -> BlockTable(b.rows)
            }
        }
    }
}

/** 一个表格：第一行当表头，列宽按该列最长内容估，整表超宽可横向滑动 */
@Composable
fun BlockTable(rows: List<List<String>>) {
    val cs = MaterialTheme.colorScheme
    val cols = remember(rows) { rows.maxOfOrNull { it.size } ?: 0 }
    if (cols == 0) return

    // 一百多行的长表全画出来会卡，截断并说明，完整内容让用户点「下载」
    val shown = remember(rows) { if (rows.size > MAX_ROWS) rows.take(MAX_ROWS) else rows }
    val cut = rows.size - shown.size

    // 列宽估算：全角算 2、半角算 1，乘每字宽度再加内边距；夹在 54–176dp 之间
    val widths = remember(shown, cols) {
        val w = FloatArray(cols)
        for (r in shown) {
            for (i in r.indices) {
                val e = visualLen(r[i]).toFloat()
                if (e > w[i]) w[i] = e
            }
        }
        List(cols) { i -> (w[i] * 6.6f + 14f).coerceIn(54f, 176f).dp }
    }

    val line = cs.outline.copy(alpha = 0.5f)
    val headBg = cs.primary.copy(alpha = 0.07f)

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .border(0.7.dp, line),
        ) {
            for ((ri, r) in shown.withIndex()) {
                val isHead = ri == 0
                Row(Modifier.height(IntrinsicSize.Min)) {
                    for (ci in 0 until cols) {
                        val txt = r.getOrNull(ci).orEmpty()
                        Box(
                            modifier = Modifier
                                .width(widths[ci])
                                .fillMaxHeight()
                                .background(if (isHead) headBg else Color.Transparent)
                                .drawBehind {
                                    val st = 0.7.dp.toPx()
                                    // 每格只画右线和底线，避免和外层边框叠成双线
                                    drawLine(
                                        color = line,
                                        start = Offset(size.width - st / 2f, 0f),
                                        end = Offset(size.width - st / 2f, size.height),
                                        strokeWidth = st,
                                    )
                                    drawLine(
                                        color = line,
                                        start = Offset(0f, size.height - st / 2f),
                                        end = Offset(size.width, size.height - st / 2f),
                                        strokeWidth = st,
                                    )
                                }
                                .padding(horizontal = 5.dp, vertical = 5.dp),
                            contentAlignment = if (isHead) Alignment.Center else Alignment.CenterStart,
                        ) {
                            Text(
                                text = txt,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                fontWeight = if (isHead) FontWeight.Medium else FontWeight.Normal,
                                color = cs.onSurface,
                                textAlign = if (isHead) TextAlign.Center else TextAlign.Start,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
        if (cut > 0) {
            Text(
                "表格共 ${rows.size} 行，这里只显示前 $MAX_ROWS 行；完整内容请点「下载」",
                fontSize = 11.sp,
                color = cs.outline,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

private const val MAX_ROWS = 80

/** 估算显示宽度：CJK / 全角算 2，其余算 1；换行按最长一行算 */
private fun visualLen(s: String): Int {
    var max = 0
    for (line in s.split('\n')) {
        var n = 0
        for (ch in line) n += if (ch.code < 128) 1 else 2
        if (n > max) max = n
    }
    return max
}
