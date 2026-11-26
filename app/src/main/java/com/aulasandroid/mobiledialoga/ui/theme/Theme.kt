package com.aulasandroid.mobiledialoga.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Paleta "Original Dark Mode" (mesma do site)
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8B5BBE),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2A2136),
    onPrimaryContainer = Color(0xFFB59CE0),
    secondary = Color(0xFFBAB1C6),
    tertiary = Pink80,
    background = Color(0xFF17111F),
    onBackground = Color(0xFFF6EFFF),
    surface = Color(0xFF1F1828),
    onSurface = Color(0xFFF6EFFF),
    surfaceVariant = Color(0xFF2A2136),
    onSurfaceVariant = Color(0xFFBAB1C6),
    surfaceContainer = Color(0xFF1F1828),
    surfaceContainerHigh = Color(0xFF241C2E),
    surfaceContainerHighest = Color(0xFF2A2136),
    outline = Color(0xFF483E59),
    outlineVariant = Color(0xFF383048),
    error = Color(0xFFEF4444),
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF7B4FA6),
    secondary = Color(0xFF4A4458),
    tertiary = Pink40,
    background = Color(0xFFF5F0FF),
    surface = Color.White,
    onPrimary = Color.White,
    onBackground = Color(0xFF1A0F2B),
    onSurface = Color(0xFF1A0F2B),
    error = Color(0xFFDC2626)
)

@Composable
fun MobileDialogaTheme(
    // Escolha da pessoa (botão de tema); na primeira vez segue o sistema (ver TemaApp.iniciar)
    darkTheme: Boolean = TemaApp.escuro,
    // Dynamic color desligado para manter as cores do Dialoga
    dynamicColor: Boolean = false,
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

    // Ícones da barra de status/navegação: claros no tema escuro e escuros no tema claro
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val janela = (view.context as? Activity)?.window
            if (janela != null) {
                val controle = WindowCompat.getInsetsController(janela, view)
                controle.isAppearanceLightStatusBars = !darkTheme
                controle.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
