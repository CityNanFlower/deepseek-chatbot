package io.github.citynanflower.deepseekchat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.citynanflower.deepseekchat.ui.ChatViewModel
import io.github.citynanflower.deepseekchat.ui.DeepSeekApp
import io.github.citynanflower.deepseekchat.ui.DeepSeekTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DeepSeekTheme {
                val vm: ChatViewModel = viewModel()
                val state by vm.state.collectAsStateWithLifecycle()
                DeepSeekApp(state = state, vm = vm)
            }
        }
    }
}
