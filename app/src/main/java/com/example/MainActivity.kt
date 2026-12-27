package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.admin.AdminMonitor
import com.example.ui.ProfNeetApp
import com.example.ui.theme.ProfNeetTheme
import com.example.util.configureAppCheck

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase AI calls.
        configureAppCheck(this, intent)
        AdminMonitor.init(this)

        enableEdgeToEdge()

        setContent {
            ProfNeetTheme {
                ProfNeetApp()
            }
        }
    }
}
