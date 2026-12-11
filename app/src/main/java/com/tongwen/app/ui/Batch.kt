package com.tongwen.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tongwen.app.AppViewModel
import com.tongwen.app.ScanState
import com.tongwen.app.data.Dates
import com.tongwen.app.data.Hit
import com.tongwen.app.data.Session
import com.tongwen.app.data.TimeWindow

@Composable
fun BatchScreen(vm: AppViewModel) {
    val s = vm.active
    if (s != null && s.isBatch && !vm.batchShowSetup) BatchChat(vm, s) else ScanSetup(vm)
}

// ---------------- 扫描配置 ----------------

@Composable
private fun ScanSetup(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    var custom by remember { mutableStateOf(false) }
    var from by remember { mutableStateOf(Dates.parseOr("", 30)) }
    var to by remember { mutableStateOf(Dates.today()) }

    Column(
        Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        TopBar(title = "AI 速览")

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CardBox {
                SectionTitle("检查范围", "AI 只按这个范围逐条粗判，不会扫全站")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    for (w in TimeWindow.PRESETS) {
                        Chip(
                            "近 ${w.days} 天",
                            selected = !custom && vm.scanWindow.days == w.days,
                            onClick = {
                                custom = false
                                vm.scanWindow = w
                            },
                        )
                    }
                    Chip("自定义", selected = custom, onClick = {
                        custom = true
                        vm.scanWindow = TimeWindow(0, from, to)
                    })
                }

                if (custom) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = from,
                            onValueChange = {
                                from = it
                                vm.scanWindow = TimeWindow(0, from, to)
                            },
                            modifier = Modifier.weight(1f),
                            textStyle = TextStyle(fontSize = 13.sp),
                            singleLine = true,
                            placeholder = { Text("起始 YYYY-MM-DD", fontSize = 12.sp) },
                        )
                        Text("　至　", fontSize = 12.sp, color = cs.onSurfaceVariant)
                        OutlinedTextField(
                            value = to,
                            onValueChange = {
                                to = it
                                vm.scanWindow = TimeWindow(0, from, to)
                            },
                            modifier = Modifier.weight(1f),
                            textStyle = TextStyle(fontSize = 13.sp),
                            singleLine = true,
                            placeholder = { Text("结束 YYYY-MM-DD", fontSize = 12.sp) },
                        )
                    }
                }

                Text(
                    text = vm.estimateText(vm.scanWindow) + "　（约 " +
                        (vm.candidatesFor(vm.scanWindow, vm.scanIncludeOther, vm.scanKeyword).size / 12 + 1) +
                        " 次 AI 调用）",
                    fontSize = 12.sp,
                    color = cs.primary,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }

            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("纳入其他学院", fontSize = 14.sp, color = cs.onSurface)
                        Text(
                            "其他学院发的竞赛、讲座常常全校都能报，默认不看",
                            fontSize = 11.5.sp,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Switch(
                        checked = vm.scanIncludeOther,
                        onCheckedChange = { vm.scanIncludeOther = it },
                    )
                }
                OutlinedTextField(
                    value = vm.scanKeyword,
                    onValueChange = { vm.scanKeyword = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    textStyle = TextStyle(fontSize = 13.sp),
                    singleLine = true,
                    placeholder = { Text("关键词（可选）：奖学金 / 竞赛 / 评教…", fontSize = 12.sp) },
                )
            }

            when (val st = vm.scanState) {
                is ScanState.Running -> CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProgressRow("正在判定 " + st.done + " / " + st.total + " 条…")
                    }
                }

                is ScanState.Error -> Text(
                    st.msg,
                    fontSize = 12.5.sp,
                    color = cs.error,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                else -> {}
            }

            Button(
                onClick = { vm.startScan() },
                enabled = vm.cfg.hasAi && vm.scanState !is ScanState.Running,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text(
                    when {
                        !vm.cfg.hasAi -> "先去设置里填 AI 模型"
                        vm.scanState is ScanState.Running -> "扫描中…"
                        else -> "开始扫描"
                    },
                    fontSize = 15.sp,
                )
            }

            if (!vm.cfg.hasAi) {
                Text(
                    "没有配置模型也能用：首页照常看通知，只是没有 AI 判断。",
                    fontSize = 11.5.sp,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            CardBox {
                SectionTitle("我的画像", "粗判的依据就是这两项")
                Text(
                    "身份：" + vm.cfg.identity,
                    fontSize = 13.sp,
                    color = cs.onSurface,
                    modifier = Modifier.padding(top = 10.dp),
                )
                Text(
                    "学院：" + if (vm.cfg.picked.isEmpty()) "未选" else vm.cfg.picked.joinToString("、"),
                    fontSize = 13.sp,
                    color = cs.onSurface,
                    modifier = Modifier.padding(top = 4.dp),
                )
                TextButton(onClick = { vm.openSettings() }, modifier = Modifier.padding(top = 2.dp)) {
                    Text("去修改", fontSize = 12.5.sp)
                }
            }

            val past = vm.sessions.filter { it.isBatch }
            CardBox {
                SectionTitle("最近的扫描会话", "点一下继续问")
                if (past.isEmpty()) {
                    Text(
                        "无",
                        fontSize = 13.sp,
                        color = cs.outline,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    Text(
                        "上面选好范围、点「开始扫描」，这里就会出现一条会话。",
                        fontSize = 11.sp,
                        color = cs.outline,
                        modifier = Modifier.padding(top = 3.dp, bottom = 2.dp),
                    )
                } else {
                    for (s in past.take(6)) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { vm.switchSession(s) }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                s.title,
                                fontSize = 13.sp,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(Dates.stamp(s.created), fontSize = 11.sp, color = cs.outline)
                        }
                    }
                }
            }

            Text(
                "「扫描」是分钟级的判断，AI 只看标题与发文单位；点开某条才会读正文和附件。",
                fontSize = 11.sp,
                color = cs.outline,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

// ---------------- 扫描后的对话 ----------------

@Composable
private fun BatchChat(vm: AppViewModel, s: Session) {
    val cs = MaterialTheme.colorScheme
    var showSessions by remember { mutableStateOf(false) }
    var expanded by remember(s.id) { mutableStateOf(false) }   // 命中列表默认收起

    Column(
        Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        TopBar(
            title = "AI 速览 · " + (s.windowLabel.ifBlank { "对话" }),
        ) {
            TextButton(onClick = { showSessions = true }) {
                Text("会话", fontSize = 13.sp)
            }
            IconButton(onClick = { vm.newBatchSession() }) {
                Icon(Icons.Filled.Add, contentDescription = "新扫描", tint = cs.onSurfaceVariant)
            }
        }

        if (s.scanHits.isNotEmpty()) {
            Surface(color = cs.surface) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { expanded = !expanded }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "本次命中 ${s.scanHits.size} 条",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = cs.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (expanded) "收起" else "展开",
                            fontSize = 12.sp,
                            color = cs.primary,
                        )
                    }
                    if (expanded) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            for (h in s.scanHits) {
                                HitRow(vm, h)
                            }
                        }
                    }
                    HLine()
                }
            }
        }

        ChatPane(vm, s, Modifier.weight(1f))
    }

    if (showSessions) {
        SessionDialog(vm, s, onClose = { showSessions = false })
    }
}

@Composable
private fun HitRow(vm: AppViewModel, h: Hit) {
    val cs = MaterialTheme.colorScheme
    val n = vm.feed.firstOrNull { it.id == h.id } ?: return
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { vm.openDetail(n) }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        SmallTag(h.score.toString(), scoreColor(h.score))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                n.title,
                fontSize = 13.sp,
                color = cs.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 18.sp,
            )
            Text(
                (if (h.reason.isBlank()) n.dept else h.reason) + " · " + n.date,
                fontSize = 11.sp,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

@Composable
private fun SessionDialog(vm: AppViewModel, cur: Session, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var renaming by remember { mutableStateOf<Session?>(null) }

    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(16.dp), color = cs.surface) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "会话",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                )
                Text(
                    "开新会话会回到扫描页，重新选时间范围再扫一遍；旧会话都留在这个列表里",
                    fontSize = 11.5.sp,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                )
                Column(
                    Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    for (s in vm.sessions) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.switchSession(s)
                                    onClose()
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    s.title + if (s.id == cur.id) "（当前）" else "",
                                    fontSize = 13.5.sp,
                                    color = if (s.id == cur.id) cs.primary else cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    (if (s.isBatch) "扫描会话" else "单篇") + " · " + Dates.stamp(s.created),
                                    fontSize = 11.sp,
                                    color = cs.outline,
                                )
                            }
                            TextButton(onClick = { renaming = s }) { Text("改名", fontSize = 11.5.sp) }
                            TextButton(onClick = { vm.deleteSession(s) }) { Text("删除", fontSize = 11.5.sp) }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onClose) { Text("关闭") }
                }
            }
        }
    }

    renaming?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.title) }
        Dialog(onDismissRequest = { renaming = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = cs.surface) {
                Column(Modifier.padding(16.dp)) {
                    Text("重命名会话", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 14.sp),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { renaming = null }) { Text("取消") }
                        TextButton(onClick = {
                            vm.renameSession(target, text)
                            renaming = null
                        }) { Text("保存") }
                    }
                }
            }
        }
    }
}
