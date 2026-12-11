package com.vasik96.nonweb.stravacz.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.vasik96.nonweb.stravacz.data.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}

/** Material 3 Expressive theme with expressive motion. minSdk 33: dynamic color is always available. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StravaTheme(
    themeMode: ThemeMode = ThemeMode.System,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val dark = themeMode.isDark()
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && dark -> dynamicDarkColorScheme(context)
        dynamicColor -> dynamicLightColorScheme(context)
        dark -> DarkColorScheme
        else -> LightColorScheme
    }

    CompositionLocalProvider(LocalDarkTheme provides dark) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = Typography,
            content = content
        )
    }
}

val LocalDarkTheme = staticCompositionLocalOf { false }

/**
 * Surfaces like the system Settings app: list items are always lighter than what they sit on
 * in dark theme (screen, dialog or sheet).
 */
object AppSurfaces {
    /** Screen background. */
    val background: Color
        @Composable get() = with(MaterialTheme.colorScheme) {
            if (LocalDarkTheme.current) surface else surfaceContainer
        }

    /** List items and cards on [background]. */
    val item: Color
        @Composable get() = with(MaterialTheme.colorScheme) {
            if (LocalDarkTheme.current) surfaceContainerHigh else surfaceBright
        }

    /** List items inside dialogs. */
    val itemOnDialog: Color
        @Composable get() = with(MaterialTheme.colorScheme) {
            if (LocalDarkTheme.current) surfaceBright else surfaceContainerLowest
        }

    /** Dialog container. */
    val dialog: Color
        @Composable get() = MaterialTheme.colorScheme.surfaceContainer
}
