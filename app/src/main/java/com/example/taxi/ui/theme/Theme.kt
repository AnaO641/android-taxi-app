package com.example.taxi.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color.Companion.White
import androidx.compose.ui.platform.LocalContext
import com.example.taxi.*

private val DarkColorScheme = darkColorScheme(
    primary = TaxiYellow,
    onPrimary = NavyBlue,
    secondary = TaxiYellowSoft,
    onSecondary = NavyBlue,
    background = NavyBlue,
    onBackground = LightGray,
    surface = Graphite,
    onSurface = LightGray,
    error = ErrorRed,
    onError = LightGray
)

private val LightColorScheme = lightColorScheme(
    primary = TaxiYellow,
    onPrimary = NavyBlue,
    secondary = TaxiYellowSoft,
    onSecondary = NavyBlue,
    background = LightGray,
    onBackground = DarkGray,
    surface = White,
    onSurface = DarkGray,
    error = ErrorRed,
    onError = White
)

@Composable
fun TAXITheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
