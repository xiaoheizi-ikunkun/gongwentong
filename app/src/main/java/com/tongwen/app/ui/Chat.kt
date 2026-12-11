package com.tongwen.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tongwen.app.AppViewModel
import com.tongwen.app.data.Msg
import com.tongwen.app.data.Preset
import com.tongwen.app.data.Session

@Composable
fun ChatScreen(vm: AppViewModel, s: Session) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        TopBar(title = s.title, onBack = { vm.back() }) {
            if (s.isBatch) {
                IconButton(onClick = { vm.newBatchSession() }) {
                    Icon(Icons.Filled.Add, contentDescription = "新扫描", tint = cs.onSurfaceVariant)
                }
            }
        }
        ChatPane(vm, s, Modifier.weight(1f))
    }
}

@Composable
fun ChatPane(vm: AppViewModel, s: Session, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    var input by remember(s.id) { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(s.messages.size) {
        if (s.messages.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(s.messages.size - 1) }
        }
    }

    val presets = remember(s.id, vm.presetsOne, vm.presetsBatch) {
        (if (s.isBatch) vm.presetsBatch else vm.presetsOne).filter { !it.hidden }
    }

    Column(modifier.fillMaxWidth().imePadding()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            state = listState,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (s.messages.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(top = 40.dp, start = 16.dp, end = 16.dp)) {
                        Text(
                            if (s.isBatch) "可以开始问了" else "这一篇的 AI 解读",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = cs.onSurface,
                        )
                        Text(
                            if (s.isBatch)
                                "它只读本次扫描到的那几条通知，回答里会标明出自哪一篇。想换个时间范围，点右上角「+」重新扫一遍。"
                            else
                                "它只读这一篇通知和它的附件。原文没写的，它会直接说没有提到。",
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
            items(count = s.messages.size) { i ->
                Bubble(s.messages[i])
            }
            if (vm.chatBusy) {
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 4.dp, top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.width(14.dp).height(14.dp), strokeWidth = 2.dp)
                        Text(
                            "正在读原文…",
                            fontSize = 12.sp,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        }

        vm.chatError?.let { err ->
            Text(
                text = err,
                fontSize = 11.5.sp,
                color = cs.error,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
            )
        }

        if (presets.isNotEmpty() && !vm.chatBusy) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                for (p in presets) {
                    Chip(p.text, false, onClick = { vm.send(p.text) })
                }
            }
        }

        Surface(color = cs.surface, shadowElevation = 8.dp) {
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text("问点什么…", fontSize = 13.sp, color = cs.outline)
                        },
                        textStyle = TextStyle(fontSize = 14.sp, color = cs.onSurface),
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            val t = input.trim()
                            if (t.isNotEmpty()) {
                                input = ""
                                vm.send(t)
                            }
                        },
                        enabled = input.isNotBlank() && !vm.chatBusy,
                    ) {
                        Icon(
                            Icons.Filled.Send,
                            contentDescription = "发送",
                            tint = if (input.isNotBlank() && !vm.chatBusy) cs.primary else cs.outline,
                        )
                    }
                }
                Text(
                    "AI 只读你给它的这一份内容，可能出错，请核对原文",
                    fontSize = 10.sp,
                    color = cs.outline,
                    modifier = Modifier.padding(start = 14.dp, bottom = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun Bubble(m: Msg) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (m.fromUser) cs.primary else cs.surface,
            border = if (m.fromUser) null else BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            Text(
                text = m.text,
                fontSize = 14.sp,
                lineHeight = 22.sp,
                color = if (m.fromUser) cs.onPrimary else cs.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            )
        }
    }
}

@Composable
fun PresetListRow(presets: List<Preset>, onClick: (Preset) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        for (p in presets) {
            Chip(p.text, false, onClick = { onClick(p) })
        }
    }
}

@Composable
fun ProgressRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.width(14.dp).height(14.dp), strokeWidth = 2.dp)
        Text(
            text,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
fun BoxCenter(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { content() }
}
