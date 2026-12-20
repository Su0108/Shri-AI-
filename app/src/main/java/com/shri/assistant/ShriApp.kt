package com.shri.assistant

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.shri.assistant.data.ShriPrefs
import com.shri.assistant.features.ai.AiSettingsScreen
import com.shri.assistant.features.dashboard.DashboardScreen
import com.shri.assistant.features.onboarding.OnboardingScreen
import com.shri.assistant.features.splash.SplashScreen
import com.shri.assistant.features.voice.PermissionCenterScreen
import com.shri.assistant.features.voice.VoiceSettingsScreen
import com.shri.assistant.features.voice.VoiceSetupScreen

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val VOICE_SETUP = "voice_setup"
    const val VOICE_SETTINGS = "voice_settings"
    const val PERMISSIONS = "permissions"
    const val AI_SETTINGS = "ai_settings"
    const val HOME = "home"
}

@Composable
fun ShriApp() {
    val nav = rememberNavController()
    val ctx = LocalContext.current

    NavHost(navController = nav, startDestination = Routes.SPLASH) {
        composable(Routes.SPLASH) {
            SplashScreen(onDone = {
                val next = if (ShriPrefs.isOnboarded(ctx)) Routes.HOME else Routes.ONBOARDING
                nav.navigate(next) { popUpTo(Routes.SPLASH) { inclusive = true } }
            })
        }
        composable(Routes.ONBOARDING) {
            OnboardingScreen(onFinished = {
                nav.navigate(Routes.VOICE_SETUP) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
            })
        }
        composable(Routes.VOICE_SETUP) {
            VoiceSetupScreen(onDone = {
                ShriPrefs.setOnboarded(ctx)
                nav.navigate(Routes.HOME) { popUpTo(Routes.VOICE_SETUP) { inclusive = true } }
            })
        }
        composable(Routes.HOME) {
            DashboardScreen(
                onOpenVoiceSettings = { nav.navigate(Routes.VOICE_SETTINGS) },
                onOpenPermissions = { nav.navigate(Routes.PERMISSIONS) },
                onOpenAiSettings = { nav.navigate(Routes.AI_SETTINGS) },
            )
        }
        composable(Routes.VOICE_SETTINGS) {
            VoiceSettingsScreen(onBack = { nav.popBackStack() })
        }
        composable(Routes.AI_SETTINGS) {
            AiSettingsScreen(onBack = { nav.popBackStack() })
        }
        composable(Routes.PERMISSIONS) {
            PermissionCenterScreen(onBack = { nav.popBackStack() })
        }
    }
}
