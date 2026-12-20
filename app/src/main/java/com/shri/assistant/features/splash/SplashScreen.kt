package com.shri.assistant.features.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shri.assistant.designsystem.AudioWaveform
import com.shri.assistant.designsystem.ShriColors
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onDone: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(1500)
        onDone()
    }
    Box(Modifier.fillMaxSize().background(ShriColors.Background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("SHRI", style = MaterialTheme.typography.displayLarge, color = ShriColors.TextPrimary)
            Spacer(Modifier.height(8.dp))
            Text("Your Personal AI Companion", style = MaterialTheme.typography.bodyMedium, color = ShriColors.TextSecondary)
            Spacer(Modifier.height(32.dp))
            AudioWaveform(Modifier.width(160.dp), animated = true)
        }
    }
}
