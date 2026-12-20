package com.kailashkhatiwada.kazo.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.kailashkhatiwada.kazo.data.AccentColor
import com.kailashkhatiwada.kazo.data.ThemeMode

private val KazoDark = darkColorScheme(
    primary = Color(0xFF10B981),
    onPrimary = Color(0xFF2A1650),
    secondary = Color(0xFF34D399),
    background = Color(0xFF0B0B10),
    onBackground = Color(0xFFF2F2F8),
    surface = Color(0xFF14141D),
    onSurface = Color(0xFFF2F2F8),
    surfaceVariant = Color(0xFF1E1E2A),
    onSurfaceVariant = Color(0xFFB8B8C8),
    error = Color(0xFFFF8A80),
)

private val KazoAmoled = KazoDark.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color(0xFF0A0A0A),
)

@Composable
fun KazoTheme(
    themeMode: ThemeMode,
    accent: AccentColor = AccentColor.EMERALD,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when (themeMode) {
        ThemeMode.AMOLED -> KazoAmoled
        ThemeMode.DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (isSystemInDarkTheme()) dynamicDarkColorScheme(context)
                else dynamicLightColorScheme(context)
            } else {
                KazoDark
            }
        }
        ThemeMode.DARK -> KazoDark
    }.let { scheme ->
        if (themeMode == ThemeMode.DYNAMIC) scheme
        else scheme.copy(primary = Color(accent.argb))
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
