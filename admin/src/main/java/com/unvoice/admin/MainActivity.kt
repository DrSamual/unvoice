package com.unvoice.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.unvoice.admin.theme.UnvoiceAdminTheme
import com.unvoice.admin.ui.AdminConsoleApp
import com.unvoice.admin.ui.AdminViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: AdminViewModel = viewModel()
            UnvoiceAdminTheme {
                AdminConsoleApp(vm = vm)
            }
        }
    }
}
