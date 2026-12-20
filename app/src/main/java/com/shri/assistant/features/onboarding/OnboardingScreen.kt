package com.shri.assistant.features.onboarding

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shri.assistant.designsystem.ShriCard
import com.shri.assistant.designsystem.ShriColors
import kotlinx.coroutines.launch

private data class OnboardingPage(val title: String, val body: String, val points: List<String>)

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun OnboardingScreen(onFinished: () -> Unit) {
    val pages = remember {
        listOf(
            OnboardingPage(
                "Talk, and SHRI handles the rest",
                "Give commands in Bengali, English or Banglish. SHRI plans the task, checks permissions, does it, and tells you what actually happened.",
                listOf("Open apps and settings", "Set timers and alarms", "Control media playback"),
            ),
            OnboardingPage(
                "Your voice, your control",
                "SHRI can learn your voice so it recognizes you. A voice match is one signal, not a lock, and it never replaces your phone's screen lock.",
                listOf("The microphone is used only when you can see it", "No secret recording or uploads", "Delete your voice profile any time"),
            ),
            OnboardingPage(
                "Permissions, only when needed",
                "SHRI asks for access one step at a time, with the reason. Sending messages, payments and deleting data always need your confirmation.",
                listOf("Microphone comes first", "Everything else is optional", "Revoke access in the Permission center"),
            ),
        )
    }
    val pager = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.lastIndex

    Column(
        Modifier.fillMaxSize().background(ShriColors.Background)
            .statusBarsPadding().navigationBarsPadding().padding(24.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onFinished) { Text("Skip", color = ShriColors.TextSecondary) }
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { index ->
            val page = pages[index]
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Spacer(Modifier.height(24.dp))
                Text(page.title, style = MaterialTheme.typography.headlineMedium)
                Text(page.body, style = MaterialTheme.typography.bodyLarge, color = ShriColors.TextSecondary)
                ShriCard {
                    page.points.forEach {
                        Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 6.dp))
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(pages.size) { i ->
                Spacer(
                    Modifier.padding(4.dp).size(8.dp)
                        .background(if (i == pager.currentPage) ShriColors.Pink else ShriColors.Border, CircleShape),
                )
            }
        }
        Button(
            onClick = {
                if (last) onFinished() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ShriColors.Pink),
        ) { Text(if (last) "Set up my voice" else "Next") }
    }
}
