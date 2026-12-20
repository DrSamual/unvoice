package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.UnvoiceTheme
import com.example.unvoice.navigation.UnvoiceNavHost
import com.example.unvoice.ui.UnvoiceViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: UnvoiceViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()
            UnvoiceTheme(themeMode = state.themeMode) {
                UnvoiceNavHost(viewModel = vm)
            }
        }
    }
}
