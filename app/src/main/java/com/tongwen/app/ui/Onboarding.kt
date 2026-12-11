package com.tongwen.app.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tongwen.app.AppViewModel
import com.tongwen.app.data.Config
import com.tongwen.app.data.Depts
import com.tongwen.app.data.Providers

/**
 * 首次启动的三步引导：身份 → 学院 → AI 接入。
 *
 * 每一步都单独落盘（calls [AppViewModel.saveConfig]），所以：
 * 1. 中途被杀、被"跳过开屏广告"类工具点掉，已经填过的步骤不会丢；
 * 2. 页面上不出现"跳过""稍后"这类字眼，避免被自动化工具识别成广告跳过按钮；
 * 3. 三步走完才把 onboarded 置 true，下次启动直接进首页。
 */
@Composable
fun OnboardingScreen(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme

    var step by remember { mutableStateOf(0) }
    var identity by remember { mutableStateOf(vm.cfg.identity) }
    var picked by remember { mutableStateOf(vm.cfg.colleges) }
    var base by remember { mutableStateOf(vm.cfg.baseUrl) }
    var key by remember { mutableStateOf(vm.cfg.apiKey) }
    var model by remember { mutableStateOf(vm.cfg.model) }

    /** 把当前几步的状态立刻写进配置；done = true 表示三步走完了 */
    fun commit(done: Boolean) {
        vm.saveConfig(
            vm.cfg.copy(
                identity = identity,
                colleges = picked,
                primary = picked.firstOrNull() ?: "",
                baseUrl = base.trim().ifBlank { Config.DEFAULT_BASE },
                apiKey = key.trim(),
                model = model.trim().ifBlank { Config.DEFAULT_MODEL },
                onboarded = done,
            )
        )
    }

    BackHandler(enabled = step > 0) { step-- }

    Column(
        Modifier
            .fillMaxSize()
            .background(cs.background)
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(46.dp))
        Text("深技大公文通", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = cs.primary)
        Text(
            "公文通里，跟我有关的那几条",
            fontSize = 13.sp,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(top = 5.dp),
        )

        Spacer(Modifier.height(22.dp))
        StepBar(step)

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 20.dp)
        ) {
            when (step) {
                0 -> IdentityStep(identity) { identity = it }

                1 -> CollegeStep(picked) { picked = it }

                else -> AiStep(
                    base = base,
                    key = key,
                    model = model,
                    onBase = { base = it },
                    onKey = { key = it },
                    onModel = { model = it },
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        Button(
            onClick = {
                when (step) {
                    0 -> {
                        commit(false)   // 身份先存，后面哪一步被打断都不影响
                        step = 1
                    }

                    1 -> {
                        commit(false)   // 学院也先存
                        step = 2
                    }

                    else -> commit(true)
                }
            },
            enabled = step != 1 || picked.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            Text(
                text = when (step) {
                    0 -> "下一步"
                    1 -> if (picked.isEmpty()) "先选一个学院" else "下一步"
                    else -> "完成设置"
                },
                fontSize = 15.sp,
            )
        }

        if (step == 2) {
            // AI 是可选项，必须给一个"就是不配"的明确出口，否则会被当成强制填
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { step-- }) { Text("上一步", fontSize = 12.5.sp) }
                TextButton(onClick = {
                    key = ""
                    base = Config.DEFAULT_BASE
                    model = Config.DEFAULT_MODEL
                    commit(true)
                }) { Text("先不配 AI，之后再说", fontSize = 12.5.sp) }
            }
        } else if (step > 0) {
            TextButton(onClick = { step-- }, modifier = Modifier.fillMaxWidth()) {
                Text("上一步", fontSize = 12.5.sp)
            }
        } else {
            Text(
                "三步就绪：身份 → 学院 → AI。每一步都会立即保存。",
                fontSize = 11.sp,
                color = cs.outline,
                modifier = Modifier.padding(vertical = 14.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun StepBar(step: Int) {
    val cs = MaterialTheme.colorScheme
    val titles = listOf("你的身份", "关注学院", "AI 接入")
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (i in 0..2) {
            Box(
                Modifier
                    .weight(1f)
                    .height(3.dp)
                    .background(
                        color = if (i <= step) cs.primary else cs.outline.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(2.dp),
                    )
            )
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            "第 ${step + 1} / 3 步 · ${titles[step]}",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = cs.primary,
        )
        Text(
            titles[(step + 1) % 3],
            fontSize = 11.sp,
            color = cs.outline,
        )
    }
}

// ---------------- 第 1 步：身份 ----------------

@Composable
private fun IdentityStep(identity: String, onPick: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    ItemTitle("你的身份", "用来过滤教职工向的公文，比如项目申报、博士后考核。")
    Spacer(Modifier.height(14.dp))

    val desc = mapOf(
        "本科生" to "本科培养方案、选课、评教、竞赛",
        "研究生" to "学位与开题、导师、奖学金",
        "教职工" to "项目申报、考核、人事、采购",
    )
    for (id in Depts.identities) {
        OptionCard(
            title = id,
            desc = desc[id] ?: "",
            selected = identity == id,
            onClick = { onPick(id) },
        )
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "选错了也没关系，设置页里随时改。",
        fontSize = 11.sp,
        color = cs.outline,
    )
}

// ---------------- 第 2 步：学院 ----------------

@Composable
private fun CollegeStep(picked: List<String>, onChange: (List<String>) -> Unit) {
    val cs = MaterialTheme.colorScheme
    ItemTitle("你关注哪些学院", "可以多选。转专业、辅修、跨院项目都能同时关注。")
    Spacer(Modifier.height(6.dp))
    Text(
        "第一个选的会当主学院，决定「我的学院」里的排序。",
        fontSize = 11.sp,
        color = cs.outline,
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = RoundedCornerShape(12.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.5f)),
    ) {
        Column(
            Modifier
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 4.dp)
        ) {
            for (c in Depts.colleges) {
                val on = c in picked
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            onChange(if (on) picked - c else picked + c)
                        }
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = on,
                        onCheckedChange = { onChange(if (on) picked - c else picked + c) },
                    )
                    Text(
                        text = c + if (picked.firstOrNull() == c) "　· 主学院" else "",
                        fontSize = 14.sp,
                        color = if (on) cs.primary else cs.onSurface,
                    )
                }
            }
        }
    }
}

// ---------------- 第 3 步：AI 接入 ----------------

@Composable
private fun AiStep(
    base: String,
    key: String,
    model: String,
    onBase: (String) -> Unit,
    onKey: (String) -> Unit,
    onModel: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var providerOpen by remember { mutableStateOf(false) }
    var modelOpen by remember { mutableStateOf(false) }
    val cur = Providers.match(base)

    ItemTitle("接一个 AI 模型", "选服务商、贴个 Key 就行。不填也能看通知，只是没有 AI 解读。")
    Spacer(Modifier.height(12.dp))

    PickerRow(
        label = "服务商",
        value = cur?.name ?: "自定义 / 其他",
        hint = cur?.note ?: "自己填接口地址",
        onClick = { providerOpen = true },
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
                    onBase(p.baseUrl)
                    if (p.models.isNotEmpty()) onModel(p.models.first())
                },
            )
        }
        DropdownMenuItem(
            text = { Text("自定义 / 其他（手填地址和模型）", fontSize = 13.sp) },
            onClick = {
                providerOpen = false
                onBase("")
            },
        )
    }

    OutlinedTextField(
        value = base,
        onValueChange = onBase,
        label = { Text("接口地址", fontSize = 12.sp) },
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        singleLine = true,
        textStyle = TextStyle(fontSize = 13.sp),
        placeholder = { Text("选上面的服务商会自动填", fontSize = 12.sp) },
    )

    OutlinedTextField(
        value = key,
        onValueChange = onKey,
        label = { Text("API Key", fontSize = 12.sp) },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        singleLine = true,
        textStyle = TextStyle(fontSize = 13.sp),
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    )

    Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        OutlinedTextField(
            value = model,
            onValueChange = onModel,
            label = { Text("模型名", fontSize = 12.sp) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            textStyle = TextStyle(fontSize = 13.sp),
            placeholder = { Text(Config.DEFAULT_MODEL, fontSize = 12.sp) },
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
                        onModel(m)
                    },
                )
            }
        }
    }

    Text(
        "AI 是可选的：不填也能正常看通知，随时能在「设置 → 模型接入」里补。" +
            "Key 加密存在这台手机里，只有这台机器能解开。",
        fontSize = 11.sp,
        lineHeight = 17.sp,
        color = cs.outline,
        modifier = Modifier.padding(top = 10.dp),
    )
}

// ---------------- 小块组件 ----------------

@Composable
private fun ItemTitle(title: String, desc: String) {
    val cs = MaterialTheme.colorScheme
    Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
    Text(
        desc,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        color = cs.onSurfaceVariant,
        modifier = Modifier.padding(top = 5.dp),
    )
}

@Composable
private fun OptionCard(title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) cs.primary.copy(alpha = 0.08f) else cs.surface,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) cs.primary else cs.outline.copy(alpha = 0.5f),
        ),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (selected) cs.primary else cs.onSurface,
                )
                if (desc.isNotBlank()) {
                    Text(
                        text = desc,
                        fontSize = 11.5.sp,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = cs.primary,
                )
            }
        }
    }
}
