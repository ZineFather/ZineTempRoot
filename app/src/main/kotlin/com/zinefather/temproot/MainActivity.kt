package com.zinefather.temproot

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zinefather.temproot.core.designsystem.ZineTempRootTheme
import com.zinefather.temproot.ui.AppViewModel
import com.zinefather.temproot.ui.ZineRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            ZineTempRootTheme {
                val viewModel: AppViewModel = viewModel(
                    factory = AppViewModel.factory((application as ZineApplication).container),
                )
                ZineRoot(viewModel)
            }
        }
    }
}
