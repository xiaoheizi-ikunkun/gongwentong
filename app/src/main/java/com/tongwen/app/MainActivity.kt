package com.tongwen.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tongwen.app.ui.Root
import com.tongwen.app.ui.TongwenTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TongwenTheme {
                val vm: AppViewModel = viewModel()
                Root(vm)
            }
        }
    }
}
