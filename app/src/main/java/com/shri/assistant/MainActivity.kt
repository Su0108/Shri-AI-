package com.shri.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Surface
import com.shri.assistant.designsystem.ShriColors
import com.shri.assistant.designsystem.ShriTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ShriTheme {
                Surface(color = ShriColors.Background, contentColor = ShriColors.TextPrimary) {
                    ShriApp()
                }
            }
        }
    }
}
