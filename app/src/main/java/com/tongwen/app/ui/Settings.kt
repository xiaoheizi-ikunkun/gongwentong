package com.tongwen.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tongwen.app.AppViewModel
import com.tongwen.app.BuildConfig
import com.tongwen.app.data.Depts
import com.tongwen.app.data.Preset
import com.tongwen.app.data.Providers

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    val cfg = vm.cfg

    var base by remember(cfg.baseUrl) { mutableStateOf(cfg.baseUrl) }
    var key by remember(cfg.apiKey) { mutableStateOf(cfg.apiKey) }
    var model by remember(cfg.model) { mutableStateOf(cfg.model) }
    var picker by remember { mutableStateOf(false) }
    var clearWhat by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        TopBar(title = "设置")
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {

            // ---------- 档案 ----------
            CardBox {
                SectionTitle("我的档案", "决定列表过滤和相关度判断")
                Text(
                    "身份",
                    fontSize = 12.sp,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (id in Depts.identities) {
                        Chip(id, cfg.identity == id, onClick = {
                            vm.saveConfig(cfg.copy(identity = id))
                        })
                    }
                }

                Row(
                    Modifier.fillMaxWidth().padding(top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("学院", fontSize = 12.sp, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onClick = { picker = true }) { Text("修改", fontSize = 12.5.sp) }
                }
                Text(
                    if (cfg.picked.isEmpty()) "还没选，首页「我的学院」会是空的"
                    else cfg.picked.joinToString("、"),
                    fontSize = 13.sp,
                    color = cs.onSurface,
                )

                if (cfg.picked.size > 1) {
                    Text(
                        "主学院（影响排序和默认页签，不隐藏其他学院）",
                        fontSize = 11.5.sp,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        for (c in cfg.picked) {
                            Chip(c.removeSuffix("学院"), cfg.primary == c, onClick = {
                                vm.saveConfig(cfg.copy(primary = c))
                            })
                        }
                    }
                }
            }

            // ---------- 模型 ----------
            CardBox {
                SectionTitle("模型接入", "选一家服务商，贴个 Key 就能用；Key 加密存在这台手机上")
                var providerOpen by remember { mutableStateOf(false) }
                val cur = Providers.match(base)
                PickerRow(
                    label = "服务商",
                    value = cur?.name ?: "自定义 / 其他",
                    hint = cur?.note ?: "自己填接口地址",
                    onClick = { providerOpen = true },
                    modifier = Modifier.padding(top = 10.dp),
                )
                DropdownMenu(expanded = providerOpen, onDismissRequest = { providerOpen = false }) {
                    for (p in Providers.all) {
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(p.name, fontSize = 13.sp)
                                    Text(p.note, fontSize = 11.sp, color = cs.onSurfaceVariant)
                                }
                            },
                            onClick = {
                                providerOpen = false
                                base = p.baseUrl
                                if (p.models.isNotEmpty()) model = p.models.first()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("自定义 / 其他（手填地址和模型）", fontSize = 13.sp) },
                        onClick = {
                            providerOpen = false
                            base = ""
                        },
                    )
                }

                OutlinedTextField(
                    value = base,
                    onValueChange = { base = it },
                    label = { Text("接口地址", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 13.sp),
                    placeholder = { Text("选上面的服务商会自动填", fontSize = 12.sp) },
                )
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("API Key", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 13.sp),
                    visualTransformation = PasswordVisualTransformation(),
                )

                var modelOpen by remember { mutableStateOf(false) }
                Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("模型名", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 13.sp),
                        placeholder = { Text("deepseek-flash", fontSize = 12.sp) },
                        trailingIcon = {
                            if (cur != null && cur.models.isNotEmpty()) {
                                IconButton(onClick = { modelOpen = true }) {
                                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "选择模型")
                                }
                            }
                        },
                    )
                    DropdownMenu(expanded = modelOpen, onDismissRequest = { modelOpen = false }) {
                        for (m in cur?.models.orEmpty()) {
                            DropdownMenuItem(
                                text = { Text(m, fontSize = 13.sp) },
                                onClick = {
                                    modelOpen = false
                                    model = m
                                },
                            )
                        }
                    }
                }
                Text(
                    text = "下拉里没有的模型名也能直接手敲；各家的模型迭代很快，拿不准就去控制台复制当前 ID",
                    fontSize = 10.5.sp,
                    color = cs.outline,
                    modifier = Modifier.padding(top = 6.dp),
                )

                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            vm.saveConfig(
                                cfg.copy(
                                    baseUrl = base.trim(),
                                    apiKey = key.trim(),
                                    model = model.trim(),
                                )
                            )
                            vm.pingMsg = "已保存"
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("保存", fontSize = 13.sp) }
                    OutlinedButton(
                        onClick = {
                            vm.saveConfig(
                                cfg.copy(
                                    baseUrl = base.trim(),
                                    apiKey = key.trim(),
                                    model = model.trim(),
                                )
                            )
                            vm.ping(vm.cfg)
                        },
                        enabled = !vm.pinging,
                        modifier = Modifier.weight(1f),
                    ) { Text(if (vm.pinging) "测试中…" else "测试连接", fontSize = 13.sp) }
                }

                vm.pingMsg?.let {
                    Text(
                        it,
                        fontSize = 12.sp,
                        color = if (it.startsWith("连接失败") || it.contains("失败")) cs.error else cs.primary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }

                Text(
                    "常用平台：DeepSeek (api.deepseek.com/v1)、月之暗面 (api.moonshot.cn/v1)、" +
                        "智谱 (open.bigmodel.cn/api/paas/v4)、通义 (dashscope.aliyuncs.com/compatible-mode/v1)",
                    fontSize = 10.5.sp,
                    lineHeight = 16.sp,
                    color = cs.outline,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            // ---------- 常用提示词 ----------
            PresetEditor(
                title = "单篇解读的常用指令",
                hint = "点开一篇通知后的快捷提问，可以增删",
                kind = "one",
                vm = vm,
            )
            PresetEditor(
                title = "AI 速览的常用指令",
                hint = "扫描后批量提问的快捷指令",
                kind = "batch",
                vm = vm,
            )

            // ---------- 数据 ----------
            CardBox {
                SectionTitle("数据", "清理是分开的，删哪一半自己选")
                Text(
                    "本地缓存 " + vm.feed.size + " 条通知 · " + vm.sessions.size + " 个会话",
                    fontSize = 12.5.sp,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp),
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { clearWhat = "notice" },
                        modifier = Modifier.weight(1f),
                    ) { Text("清理通知", fontSize = 13.sp) }
                    OutlinedButton(
                        onClick = { clearWhat = "chat" },
                        modifier = Modifier.weight(1f),
                    ) { Text("清理会话", fontSize = 13.sp) }
                }
                Text(
                    "清理通知：删掉已下载的通知和翻页进度，下次进首页重新拉取\n" +
                        "清理会话：删掉所有 AI 聊天记录，通知列表不受影响\n" +
                        "设置、学院、模型 Key 都不会被删",
                    fontSize = 11.sp,
                    lineHeight = 18.sp,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                if (vm.cacheNotice.isNotBlank()) {
                    Text(
                        vm.cacheNotice,
                        fontSize = 12.sp,
                        color = cs.primary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            CardBox {
                SectionTitle("关于", null)
                Text(
                    "深技大公文通 v" + BuildConfig.VERSION_NAME + "（课程设计作品）",
                    fontSize = 12.5.sp,
                    color = cs.onSurface,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    "数据来源：深圳技术大学公文通公开网页。本应用与学校无隶属关系，" +
                        "不代办任何校内业务，AI 输出仅供参考。",
                    fontSize = 11.5.sp,
                    lineHeight = 18.sp,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (picker) {
        CollegePicker(vm) { picker = false }
    }

    val what = clearWhat
    if (what != null) {
        val isChat = what == "chat"
        Dialog(onDismissRequest = { clearWhat = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = cs.surface) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        if (isChat) "清理全部会话？" else "清理通知缓存？",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        if (isChat)
                            "会删掉 ${vm.sessions.size} 个会话的全部聊天记录，" +
                                "通知列表和扫描结果都保留。删了没法恢复。"
                        else
                            "会删掉已下载的 ${vm.feed.size} 条通知和翻页进度，" +
                                "清完立刻重新拉取最新几页；会话记录保留。",
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { clearWhat = null }) { Text("取消") }
                        TextButton(onClick = {
                            clearWhat = null
                            if (isChat) vm.clearSessions() else vm.clearNotices()
                        }) { Text("清理") }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollegePicker(vm: AppViewModel, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val cfg = vm.cfg

    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(16.dp), color = cs.surface) {
            Column(Modifier.padding(16.dp)) {
                Text("关注哪些学院", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "可以多选。转专业、辅修、跨院项目都可以同时关注。",
                    fontSize = 11.5.sp,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                )
                Column(
                    Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    for (c in Depts.colleges) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val now = cfg.colleges
                                    val next = if (c in now) now - c else now + c
                                    val primary = if (c == cfg.primary && c !in next) "" else cfg.primary
                                    vm.saveConfig(cfg.copy(colleges = next, primary = primary))
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = c in cfg.colleges,
                                onCheckedChange = {
                                    val now = cfg.colleges
                                    val next = if (c in now) now - c else now + c
                                    val primary = if (c == cfg.primary && c !in next) "" else cfg.primary
                                    vm.saveConfig(cfg.copy(colleges = next, primary = primary))
                                },
                            )
                            Text(c, fontSize = 13.5.sp, color = cs.onSurface)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = {
                        // 选了学院但没设主学院时，自动把第一个设为主
                        if (cfg.colleges.isNotEmpty() && cfg.primary.isBlank()) {
                            vm.saveConfig(cfg.copy(primary = cfg.colleges.first()))
                        }
                        onClose()
                    }) { Text("完成") }
                }
            }
        }
    }
}

@Composable
private fun PresetEditor(title: String, hint: String, kind: String, vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    val list = if (kind == "batch") vm.presetsBatch else vm.presetsOne
    var adding by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }

    CardBox {
        SectionTitle(title, hint)
        Column(Modifier.padding(top = 8.dp)) {
            for (p in list) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        (if (p.hidden) "（已隐藏）" else "") + p.text,
                        fontSize = 13.sp,
                        color = if (p.hidden) cs.outline else cs.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { vm.deletePreset(kind, p) }) {
                        Text(if (p.builtin) "隐藏" else "删除", fontSize = 11.5.sp)
                    }
                }
            }
        }

        if (adding) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                singleLine = false,
                maxLines = 3,
                textStyle = TextStyle(fontSize = 13.sp),
                placeholder = { Text("比如：有没有需要提前准备的材料？", fontSize = 12.sp) },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = {
                    adding = false
                    text = ""
                }) { Text("取消", fontSize = 12.5.sp) }
                TextButton(onClick = {
                    vm.addPreset(kind, text)
                    adding = false
                    text = ""
                }) { Text("添加", fontSize = 12.5.sp) }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(onClick = { adding = true }) { Text("添加一条", fontSize = 12.5.sp) }
                TextButton(onClick = { vm.restorePresets(kind) }) { Text("恢复默认", fontSize = 12.5.sp) }
            }
        }
    }
}

/** 一行"标签 + 当前值 + 下拉箭头"，点击弹菜单。引导页也复用。 */
@Composable
internal fun PickerRow(
    label: String,
    value: String,
    hint: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 11.sp, color = cs.onSurfaceVariant)
                Text(
                    text = value,
                    fontSize = 13.5.sp,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!hint.isNullOrBlank()) {
                    Text(
                        text = hint,
                        fontSize = 10.5.sp,
                        color = cs.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
            )
        }
    }
}
