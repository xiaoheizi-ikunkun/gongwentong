package com.tongwen.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tongwen.app.AppViewModel
import com.tongwen.app.Overlay

@Composable
fun Root(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(Unit) { vm.boot() }

    // 也拦住"点过跳过、学院还是空"的存量用户：直接送回引导，把身份和学院补齐
    if (!vm.cfg.onboarded || vm.cfg.colleges.isEmpty()) {
        OnboardingScreen(vm)
        return
    }

    BackHandler(enabled = vm.overlay != null) { vm.back() }

    Box(
        Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                when (vm.tab) {
                    1 -> BatchScreen(vm)
                    2 -> SettingsScreen(vm)
                    else -> HomeScreen(vm)
                }
            }
            if (vm.overlay == null) BottomBar(vm)
        }

        when (val ov = vm.overlay) {
            is Overlay.Detail -> DetailScreen(vm, ov.n)
            is Overlay.Chat -> ChatScreen(vm, ov.s)
            null -> Unit
        }
    }
}

@Composable
private fun BottomBar(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    Surface(color = cs.surface, shadowElevation = 10.dp) {
        Column {
            HLine()
            Row(Modifier.fillMaxWidth().height(56.dp)) {
                BarItem(
                    label = "首页",
                    icon = Icons.Filled.Home,
                    selected = vm.tab == 0,
                    onClick = { vm.tab = 0 },
                    modifier = Modifier.weight(1f),
                )
                BarItem(
                    label = "AI 速览",
                    icon = Icons.Filled.Search,
                    selected = vm.tab == 1,
                    onClick = {
                        vm.tab = 1
                        vm.batchShowSetup = true   // 每次从底部进来先看扫描页
                    },
                    modifier = Modifier.weight(1f),
                )
                BarItem(
                    label = "设置",
                    icon = Icons.Filled.Settings,
                    selected = vm.tab == 2,
                    onClick = { vm.tab = 2 },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BarItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val color = if (selected) cs.primary else cs.onSurfaceVariant
    Column(
        modifier = modifier
            .clickable { onClick() }
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = color,
            modifier = Modifier.height(22.dp),
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            color = color,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
