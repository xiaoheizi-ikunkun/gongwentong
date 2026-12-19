package com.tongwen.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.selection.SelectionContainer
import com.tongwen.app.AppViewModel
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.selection.SelectionContainer
import com.tongwen.app.data.Attach
import com.tongwen.app.data.AttachView
import com.tongwen.app.data.Doc
import com.tongwen.app.data.Notice

fun openUrl(ctx: Context, url: String) {
    try {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Exception) {
        Toast.makeText(ctx, "没有可用的浏览器", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun DetailScreen(vm: AppViewModel, n: Notice) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val d = vm.detailData

    // 用户在读附件全文时，整页让给阅读器
    val reading = vm.attachView
    if (reading != null) {
        AttachReader(vm, reading)
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        TopBar(title = "原文", onBack = { vm.back() })

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = d?.title?.ifBlank { n.title } ?: n.title,
                fontSize = 18.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
            )
            Text(
                text = (n.dept.ifBlank { "未知单位" }) + " · " + n.date +
                    (if (n.colName.isNotBlank()) " · " + n.colName else ""),
                fontSize = 12.sp,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )

            // AI 入口固定放在正文上方
            Surface(
                onClick = { vm.openChatFor(n) },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                color = cs.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "问 AI：这篇要我做什么",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = cs.onPrimaryContainer,
                        )
                        Text(
                            if (vm.cfg.hasAi) "只读这一篇通知和它的附件，可以自由追问"
                            else "还没配置模型，点这里去设置",
                            fontSize = 11.5.sp,
                            color = cs.onPrimaryContainer.copy(alpha = 0.75f),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Text("›", fontSize = 20.sp, color = cs.onPrimaryContainer)
                }
            }

            Spacer(Modifier.height(16.dp))

            when {
                vm.detailLoading -> Row(
                    Modifier.fillMaxWidth().padding(vertical = 40.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(Modifier.width(22.dp).height(22.dp), strokeWidth = 2.dp)
                }

                vm.detailError != null -> Column(Modifier.padding(vertical = 24.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, null, tint = cs.error)
                        Text(
                            vm.detailError ?: "",
                            fontSize = 13.sp,
                            color = cs.error,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                    TextButton(onClick = { vm.loadDetailInto(n) }) { Text("重试") }
                }

                d != null -> SelectionContainer {
                    BlockList(blocks = d.blocks, fallback = d.content)
                }
            }

            if (d != null && d.attaches.isNotEmpty()) {
                Spacer(Modifier.height(22.dp))
                HLine()
                Text(
                    "附件（${d.attaches.size}）",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
                )
                Text(
                    "点「读取」可以直接在应用里看附件内容，读过的点「再看」可直接打开；PDF 和旧版 doc/xls 只能下载",
                    fontSize = 11.5.sp,
                    color = cs.onSurfaceVariant,
                )
                for (a in d.attaches) {
                    AttachRow(vm, a)
                }
                vm.attachMsg?.let {
                    Text(
                        it,
                        fontSize = 12.sp,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                "AI 输出仅供参考，请以原文为准。本应用为课程设计作品，与学校无隶属关系。",
                fontSize = 10.5.sp,
                color = cs.outline,
            )
            Spacer(Modifier.height(12.dp))
        }

        Surface(color = cs.surface, shadowElevation = 8.dp) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { vm.openChatFor(n) },
                    modifier = Modifier.weight(1f).height(46.dp),
                ) {
                    Text("问这条通知", fontSize = 14.sp)
                }
                Spacer(Modifier.width(10.dp))
                OutlinedButton(
                    onClick = { openUrl(ctx, n.url) },
                    modifier = Modifier.height(46.dp),
                ) {
                    Text("打开原文", fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun AttachRow(vm: AppViewModel, a: Attach) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val reading = a.url in vm.attachLoading
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = a.name,
            fontSize = 13.sp,
            color = cs.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        if (reading) {
            Text("读取中", fontSize = 11.5.sp, color = cs.primary)
            CircularProgressIndicator(
                Modifier.padding(start = 6.dp).width(15.dp).height(15.dp),
                strokeWidth = 2.dp,
            )
        } else {
            val cached = a.url in vm.attachCache
            // PDF / 旧版 Office 读不了，就不给「读取」按钮，省得点了以为是没反应；
            // 读过的附件按钮会变成「再看」，退出详情再进来也还在，不重新下载
            if (Doc.canRead(a.name) || cached) {
                TextButton(onClick = { vm.openAttach(a) }) {
                    Text(if (cached) "再看" else "读取", fontSize = 12.sp)
                }
            }
            TextButton(onClick = { openUrl(ctx, a.url) }) { Text("下载", fontSize = 12.sp) }
        }
    }
}

/** 附件全文阅读器：手动点「读取」后进来，长文可滚动、可选中复制 */
@Composable
private fun AttachReader(vm: AppViewModel, v: AttachView) {
    val cs = MaterialTheme.colorScheme
    BackHandler { vm.closeAttach() }
    Column(
        Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        TopBar(title = v.name, onBack = { vm.closeAttach() })
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                "附件全文 · 共 ${v.text.length} 字",
                fontSize = 11.5.sp,
                color = cs.onSurfaceVariant,
            )
            Text(
                "长按可以选中复制。问 AI 时这段内容也会一起给它看。",
                fontSize = 11.sp,
                color = cs.outline,
                modifier = Modifier.padding(top = 3.dp, bottom = 12.dp),
            )
            SelectionContainer {
                BlockList(
                    blocks = v.blocks,
                    fallback = v.text,
                    fontSize = 13.5.sp,
                    lineHeight = 23.sp,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
