package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.BizMasterRoot
import com.example.ui.state.BizMasterViewModel
import com.example.ui.state.CloudViewModel
import com.example.ui.theme.BizMasterTheme

class MainActivity : ComponentActivity() {
    private val viewModel: BizMasterViewModel by viewModels()
    private val cloudViewModel: CloudViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            BizMasterTheme(themeMode = settings.themeMode) {
                BizMasterRoot(viewModel = viewModel, cloudViewModel = cloudViewModel)
            }
        }
    }
}
