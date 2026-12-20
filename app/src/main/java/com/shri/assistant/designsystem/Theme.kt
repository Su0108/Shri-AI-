package com.shri.assistant.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val ShriScheme = darkColorScheme(
    primary = ShriColors.Pink,
    onPrimary = Color.White,
    secondary = ShriColors.Orange,
    tertiary = ShriColors.Gold,
    background = ShriColors.Background,
    onBackground = ShriColors.TextPrimary,
    surface = ShriColors.Surface,
    onSurface = ShriColors.TextPrimary,
    surfaceVariant = ShriColors.Surface,
    onSurfaceVariant = ShriColors.TextSecondary,
    error = ShriColors.Coral,
)

private val ShriTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.Light, fontSize = 48.sp, letterSpacing = 14.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 32.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, letterSpacing = 0.2.sp),
)

@Composable
fun ShriTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ShriScheme, typography = ShriTypography, content = content)
}
