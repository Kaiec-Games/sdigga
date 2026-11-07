package com.kaiec.stickerapp.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kaiec.stickerapp.R

object Snipp {
    val Bg = Color(0xFF0E0A1F)
    val Surface = Color(0xFF1A1433)
    val Surface2 = Color(0xFF251C47)
    val Surface3 = Color(0xFF33285C)
    val Pink = Color(0xFFFF4FA3)
    val Purple = Color(0xFF8B5CF6)
    val Cyan = Color(0xFF2EE6F5)
    val Lime = Color(0xFFC6FF4A)
    val Yellow = Color(0xFFFFD84D)
    val Orange = Color(0xFFFF8A3D)
    val Muted = Color(0xFFB3A9D6)
    val Faint = Color(0xFF6E6491)

    val brand = Brush.linearGradient(listOf(Pink, Purple))
    val brandWide = Brush.linearGradient(listOf(Pink, Purple, Cyan))
    val limeBrush = Brush.linearGradient(listOf(Lime, Cyan))
}

@OptIn(ExperimentalTextApi::class)
private fun fredoka(weight: Int) = Font(
    R.font.fredoka,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

@OptIn(ExperimentalTextApi::class)
val Fredoka = FontFamily(fredoka(400), fredoka(500), fredoka(600), fredoka(700))
val Display = FontFamily(Font(R.font.luckiest_guy))

private val base = Typography()
private fun TextStyle.f() = copy(fontFamily = Fredoka)

val SnippTypography = Typography(
    displayLarge = base.displayLarge.f(),
    displayMedium = base.displayMedium.f(),
    displaySmall = base.displaySmall.f(),
    headlineLarge = base.headlineLarge.f().copy(fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.f().copy(fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.f().copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.f().copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.f().copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.f().copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.f(),
    bodyMedium = base.bodyMedium.f(),
    bodySmall = base.bodySmall.f(),
    labelLarge = base.labelLarge.f().copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    labelMedium = base.labelMedium.f().copy(fontWeight = FontWeight.SemiBold),
    labelSmall = base.labelSmall.f().copy(fontWeight = FontWeight.Medium),
)

@Composable
fun SnippTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Snipp.Pink,
            onPrimary = Color.White,
            secondary = Snipp.Purple,
            tertiary = Snipp.Cyan,
            background = Snipp.Bg,
            onBackground = Color.White,
            surface = Snipp.Surface,
            onSurface = Color.White,
            surfaceVariant = Snipp.Surface2,
            onSurfaceVariant = Snipp.Muted,
            surfaceContainer = Snipp.Surface,
            surfaceContainerHigh = Snipp.Surface2,
            surfaceContainerHighest = Snipp.Surface3,
            surfaceContainerLow = Snipp.Surface,
            outline = Snipp.Faint,
            outlineVariant = Snipp.Surface3,
            error = Color(0xFFFF5C7A),
        ),
        typography = SnippTypography,
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White, content = content)
    }
}
