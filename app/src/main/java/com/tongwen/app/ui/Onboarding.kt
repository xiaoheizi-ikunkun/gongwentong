package com.tongwen.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tongwen.app.AppViewModel
import com.tongwen.app.data.Depts

@Composable
fun OnboardingScreen(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    val cfg = vm.cfg
    var picked by remember { mutableStateOf(cfg.colleges) }
    var identity by remember { mutableStateOf(cfg.identity) }

    Column(
        Modifier
            .fillMaxSize()
            .background(cs.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(52.dp))
        Text("深技大公文通", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = cs.primary)
        Text(
            "公文通里，跟我有关的那几条",
            fontSize = 13.5.sp,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )

        Text(
            "你关注哪些学院",
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
            modifier = Modifier.padding(top = 34.dp),
        )
        Text(
            "可以多选。转专业、辅修、跨院项目都能同时关注。",
            fontSize = 12.sp,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )

        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 340.dp)
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp)
        ) {
            for (c in Depts.colleges) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { picked = if (c in picked) picked - c else picked + c }
                        .padding(vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = c in picked,
                        onCheckedChange = { picked = if (c in picked) picked - c else picked + c },
                    )
                    Text(c, fontSize = 14.sp, color = cs.onSurface)
                }
            }
        }

        Text(
            "你的身份",
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
            modifier = Modifier.padding(top = 24.dp),
        )
        Text(
            "用来过滤教职工向的公文，比如项目申报、博士后考核。",
            fontSize = 12.sp,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(
            Modifier.padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (id in Depts.identities) {
                Chip(id, identity == id, onClick = { identity = id })
            }
        }

        Text(
            "AI 模型是可选的，之后在「设置 → 模型接入」里填接口地址和 Key。不填也能看通知。",
            fontSize = 11.5.sp,
            lineHeight = 18.sp,
            color = cs.outline,
            modifier = Modifier.padding(top = 26.dp),
        )

        Button(
            onClick = {
                vm.saveConfig(
                    cfg.copy(
                        colleges = picked,
                        primary = if (picked.isEmpty()) "" else picked.first(),
                        identity = identity,
                        onboarded = true,
                    )
                )
            },
            enabled = picked.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            Text("开始使用", fontSize = 15.sp)
        }

        TextButton(
            onClick = {
                vm.saveConfig(cfg.copy(identity = identity, onboarded = true))
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("先跳过，稍后再选", fontSize = 12.5.sp)
        }

        Spacer(Modifier.height(40.dp))
    }
}
