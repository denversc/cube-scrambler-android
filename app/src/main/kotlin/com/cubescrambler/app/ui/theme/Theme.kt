package com.cubescrambler.app.ui.theme

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class ThemeMode {
  SYSTEM,
  LIGHT,
  DARK,
}

@Composable
fun ThemeMode.isDarkTheme(): Boolean =
  when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
  }

fun ThemeMode.isDarkTheme(configuration: Configuration): Boolean =
  when (this) {
    ThemeMode.SYSTEM ->
      (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
  }

@Composable
fun zebraStripeContainerColor(isDarkTheme: Boolean): Color =
  if (isDarkTheme) {
    MaterialTheme.colorScheme.surfaceContainerHigh
  } else {
    MaterialTheme.colorScheme.surfaceContainer
  }

object CubeStickerColors {
  val White: Color = Color(0xFFF8FAFC)
  val Yellow: Color = Color(0xFFFACC15)
  val Green: Color = Color(0xFF16A34A)
  val Blue: Color = Color(0xFF2563EB)
  val Red: Color = Color(0xFFDC2626)
  val Orange: Color = Color(0xFFF97316)
}

object CubeFrameColors {
  val LightFrame: Color = Color(0xFF1F2328)
  val DarkFrame: Color = Color(0xFF090B0F)
  val DarkBorder: Color = Color.White.copy(alpha = 0.16f)
}

object CopyFeedbackDefaults {
  const val DURATION_MILLIS: Long = 1_500L
  val LightTint: Color = Color(0xFF16A34A)
  val LightBackground: Color = Color(0xFF16A34A).copy(alpha = 0.14f)
  val DarkTint: Color = Color(0xFF4ADE80)
  val DarkBackground: Color = Color(0xFF16A34A).copy(alpha = 0.22f)
}

@Composable
fun CubeScramblerTheme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  darkTheme: Boolean = themeMode.isDarkTheme(),
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val colorScheme =
    if (darkTheme) {
      dynamicDarkColorScheme(context)
    } else {
      dynamicLightColorScheme(context)
    }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography(),
    content = content,
  )
}
