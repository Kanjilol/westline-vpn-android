package io.nekohasekai.sfa.compose.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme =
    darkColorScheme(
        primary = SimpleAccent,
        onPrimary = Color(0xFF0E1530),
        primaryContainer = SimpleAccentContainer,
        onPrimaryContainer = Color(0xFFE1E7FF),
        secondary = Color(0xFFB0BCE8),
        onSecondary = Color(0xFF121A2F),
        secondaryContainer = Color(0xFF263049),
        onSecondaryContainer = Color(0xFFDDE4FF),
        tertiary = Color(0xFF7CC7FF),
        onTertiary = Color(0xFF00263F),
        tertiaryContainer = Color(0xFF0E3855),
        onTertiaryContainer = Color(0xFFD1ECFF),
        background = SimpleDarkBackground,
        onBackground = Color(0xFFE6ECF8),
        surface = SimpleDarkBackground,
        onSurface = Color(0xFFE6ECF8),
        surfaceVariant = SimpleDarkSurfaceHighest,
        onSurfaceVariant = SimpleDarkTextMuted,
        surfaceContainerLowest = SimpleDarkBackground,
        surfaceContainerLow = SimpleDarkSurface,
        surfaceContainer = SimpleDarkSurfaceRaised,
        surfaceContainerHigh = Color(0xFF1B2438),
        surfaceContainerHighest = SimpleDarkSurfaceHighest,
        outline = SimpleDarkOutline,
        outlineVariant = SimpleDarkOutlineSoft,
        inverseSurface = Color(0xFFE6ECF8),
        inverseOnSurface = Color(0xFF11192B),
        error = ErrorRed,
        onError = Color.White,
        errorContainer = Color(0xFF5A1A22),
        onErrorContainer = Color(0xFFFFDAD6),
    )

private val LightColorScheme =
    lightColorScheme(
        primary = SimpleAccentStrong,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDDE4FF),
        onPrimaryContainer = Color(0xFF162140),
        secondary = Color(0xFF4E5E8F),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFDDE3FF),
        onSecondaryContainer = Color(0xFF111B35),
        tertiary = Color(0xFF00658A),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFC1E8FF),
        onTertiaryContainer = Color(0xFF001E2D),
        background = SimpleLightBackground,
        onBackground = Color(0xFF0F172C),
        surface = SimpleLightBackground,
        onSurface = Color(0xFF0F172C),
        surfaceVariant = SimpleLightSurfaceHighest,
        onSurfaceVariant = SimpleLightTextMuted,
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = SimpleLightSurface,
        surfaceContainer = SimpleLightSurfaceRaised,
        surfaceContainerHigh = Color(0xFFE8EEFF),
        surfaceContainerHighest = SimpleLightSurfaceHighest,
        outline = SimpleLightOutline,
        outlineVariant = Color(0xFFDDE3F7),
        inverseSurface = Color(0xFF20283D),
        inverseOnSurface = Color(0xFFF1F4FF),
        error = ErrorRed,
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
    )

@Composable
fun SFATheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= 31 -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            darkTheme -> DarkColorScheme
            else -> LightColorScheme
        }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = colorScheme.surface.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content,
    )
}
