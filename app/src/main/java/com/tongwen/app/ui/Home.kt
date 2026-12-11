package com.tongwen.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tongwen.app.AppViewModel
import com.tongwen.app.data.Dates
import com.tongwen.app.data.Notice

@Composable
fun HomeScreen(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        HomeHeader(vm)
        BucketTabs(vm)

        val list = remember(vm.feed, vm.cfg, vm.tab, vm.bucket) { vm.feedFor(vm.bucket) }

        if (list.isEmpty()) {
            when {
                vm.feed.isEmpty() && (vm.syncing || vm.loadingPages) -> Box(
                    Modifier.fillMaxSize(), contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                vm.feed.isEmpty() -> Empty("还没拉到通知", vm.syncMsg.ifBlank { "下拉刷新或点右上角重试" })

                vm.bucket == 1 -> Empty(
                    "「我的学院」还是空的",
                    "点右上角头像去设置里选一下学院（可以多选）",
                )

                else -> Empty("这个分类暂时没有通知", "换个页签看看")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(list, key = { it.id }) { n ->
                    NoticeRow(vm, n, onClick = { vm.openDetail(n) })
                }
                item { LoadMoreBar(vm) }
            }
        }
    }
}

@Composable
private fun HomeHeader(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    val cfg = vm.cfg
    Surface(color = cs.surface) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("深技大公文通", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
                    Text(
                        text = when {
                            vm.syncing -> "正在检查更新…"
                            vm.lastSync > 0 -> "更新于 " + Dates.stamp(vm.lastSync) + " · " + vm.syncMsg
                            else -> vm.syncMsg.ifBlank { "本地缓存 " + vm.feed.size + " 条" }
                        },
                        fontSize = 11.5.sp,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { vm.sync() }, enabled = !vm.syncing) {
                    if (vm.syncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.width(18.dp).height(18.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = cs.onSurfaceVariant)
                    }
                }
                val label = buildString {
                    append(if (cfg.picked.isEmpty()) "未选学院" else cfg.primary.ifBlank { cfg.picked.first() })
                    append(" · ")
                    append(cfg.identity)
                }
                Chip(label, false, onClick = { vm.openSettings() })
            }
            HLine()
        }
    }
}

@Composable
private fun BucketTabs(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    val names = listOf("校级通知", "我的学院", "其他学院")
    val counts = remember(vm.feed, vm.cfg) {
        listOf(vm.countFor(0), vm.countFor(1), vm.countFor(2))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(cs.surface)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (i in names.indices) {
            val text = if (i == 1 && vm.cfg.picked.isNotEmpty()) {
                names[i] + "(" + vm.cfg.picked.size + ")"
            } else names[i]
            Chip(
                text = text + " " + counts[i],
                selected = vm.bucket == i,
                onClick = { vm.bucket = i },
                modifier = Modifier.weight(1f),
            )
        }
    }
    HLine()
}

@Composable
fun NoticeRow(vm: AppViewModel, n: Notice, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val hit = vm.hitFor(n.id)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (n.colName.isNotBlank()) {
                    SmallTag(n.colName, Brand)
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = n.dept.ifBlank { "未知单位" },
                    fontSize = 11.5.sp,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = n.date.takeLast(5),
                    fontSize = 11.5.sp,
                    color = cs.outline,
                )
            }
            Text(
                text = n.title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
                lineHeight = 21.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (hit != null) {
                Row(
                    modifier = Modifier.padding(top = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SmallTag("相关 " + hit.score, scoreColor(hit.score))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = hit.reason,
                        fontSize = 11.5.sp,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

fun scoreColor(score: Int): Color = when {
    score >= 80 -> Color(0xFFC0392B)
    score >= 60 -> Color(0xFFB9770E)
    else -> Color(0xFF5A6068)
}

/** 列表底部：往前翻历史的入口 */
@Composable
private fun LoadMoreBar(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    val busy = vm.loadingPages
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = if (busy) vm.pageMsg.ifBlank { "正在往前翻…" }
            else "已翻到 ${vm.pagesDone} / ${vm.pagesTotal} 页 · 共 ${vm.feed.size} 条",
            fontSize = 11.5.sp,
            color = cs.onSurfaceVariant,
        )
        if (vm.pagesDone < vm.pagesTotal) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (busy) {
                    Chip(
                        text = "停下来",
                        selected = false,
                        onClick = { vm.loadMore(20) },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Chip(
                        text = "再往前翻 20 页",
                        selected = false,
                        onClick = { vm.loadMore(20) },
                        modifier = Modifier.weight(1f),
                    )
                    Chip(
                        text = "一直翻到底",
                        selected = false,
                        onClick = { vm.loadMoreAll() },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Text(
                text = "全部约 ${vm.pagesTotal} 页、1.5 万条；翻到底大约要几分钟，慢慢攒到本地，以后都秒开",
                fontSize = 10.5.sp,
                color = cs.outline,
                modifier = Modifier.padding(top = 8.dp),
            )
        } else {
            Text(
                text = "已经是全部历史了",
                fontSize = 11.sp,
                color = cs.outline,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
