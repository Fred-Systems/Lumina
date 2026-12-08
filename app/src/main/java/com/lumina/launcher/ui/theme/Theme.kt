package com.lumina.launcher.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lumina.launcher.model.ThemeMode
import java.util.Calendar

data class LuminaPalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val onBackground: Color,
    val onSurface: Color,
    val outline: Color,
    val isDark: Boolean
)

object Palettes {
    val Light = LuminaPalette(
        Color(0xFFF7F7FB), Color(0xFFFFFFFF), Color(0xFFECECF5),
        Color(0xFF6C5CE7), Color(0xFF00B8A9), Color(0xFFFFB300),
        Color(0xFF1A1A24), Color(0xFF1A1A24), Color(0xFFC7C7D4), false
    )
    val Dark = LuminaPalette(
        Color(0xFF121218), Color(0xFF1C1C26), Color(0xFF272736),
        Color(0xFFA29BFE), Color(0xFF4DD0E1), Color(0xFFFFCA28),
        Color(0xFFF5F5FA), Color(0xFFF5F5FA), Color(0xFF3A3A4C), true
    )
    val Midnight = LuminaPalette(
        Color(0xFF05060F), Color(0xFF0C0E1C), Color(0xFF141830),
        Color(0xFF7C6CFF), Color(0xFF3DDC97), Color(0xFFFFD166),
        Color(0xFFE8EAFF), Color(0xFFE8EAFF), Color(0xFF23284D), true
    )
    val Amoled = LuminaPalette(
        Color(0xFF000000), Color(0xFF050505), Color(0xFF0D0D0D),
        Color(0xFFB388FF), Color(0xFF18FFFF), Color(0xFFFFD180),
        Color(0xFFFFFFFF), Color(0xFFFFFFFF), Color(0xFF222222), true
    )
    val Sunrise = LuminaPalette(
        Color(0xFFFFF3E0), Color(0xFFFFFFFF), Color(0xFFFFE0B2),
        Color(0xFFFF7043), Color(0xFFFFA726), Color(0xFF42A5F5),
        Color(0xFF3E2723), Color(0xFF3E2723), Color(0xFFFFCC80), false
    )
    val Forest = LuminaPalette(
        Color(0xFFE8F5E9), Color(0xFFFFFFFF), Color(0xFFC8E6C9),
        Color(0xFF2E7D32), Color(0xFF66BB6A), Color(0xFFFFA726),
        Color(0xFF1B5E20), Color(0xFF1B5E20), Color(0xFFA5D6A7), false
    )
    val Ocean = LuminaPalette(
        Color(0xFFE3F2FD), Color(0xFFFFFFFF), Color(0xFFBBDEFB),
        Color(0xFF1565C0), Color(0xFF00ACC1), Color(0xFFFFB74D),
        Color(0xFF0D47A1), Color(0xFF0D47A1), Color(0xFF90CAF9), false
    )
    val Lavender = LuminaPalette(
        Color(0xFFF3E5F5), Color(0xFFFFFFFF), Color(0xFFE1BEE7),
        Color(0xFF7B1FA2), Color(0xFFAB47BC), Color(0xFFFFB300),
        Color(0xFF4A148C), Color(0xFF4A148C), Color(0xFFCE93D8), false
    )
    val Monochrome = LuminaPalette(
        Color(0xFFFAFAFA), Color(0xFFFFFFFF), Color(0xFFEEEEEE),
        Color(0xFF212121), Color(0xFF616161), Color(0xFF9E9E9E),
        Color(0xFF000000), Color(0xFF000000), Color(0xFFBDBDBD), false
    )

    fun resolve(mode: ThemeMode, systemDark: Boolean, weather: String = ""): LuminaPalette {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (mode) {
            ThemeMode.SYSTEM -> if (systemDark) Dark else Light
            ThemeMode.LIGHT -> Light
            ThemeMode.DARK -> Dark
            ThemeMode.MIDNIGHT -> Midnight
            ThemeMode.AMOLED -> Amoled
            ThemeMode.SUNRISE -> Sunrise
            ThemeMode.FOREST -> Forest
            ThemeMode.OCEAN -> Ocean
            ThemeMode.LAVENDER -> Lavender
            ThemeMode.MONOCHROME -> Monochrome
            ThemeMode.AUTO_TIME -> when (hour) {
                in 5..9 -> Sunrise
                in 10..16 -> Light
                in 17..20 -> Lavender
                else -> Midnight
            }
            ThemeMode.AUTO_WEATHER -> when {
                weather.contains("rain", true) -> Ocean
                weather.contains("snow", true) -> Monochrome
                weather.contains("sun", true) -> Sunrise
                weather.contains("cloud", true) -> Lavender
                hour in 19..23 || hour in 0..5 -> Midnight
                else -> Light
            }
        }
    }
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun LuminaTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    weather: String = "",
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val palette = Palettes.resolve(mode, systemDark, weather)

    val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (palette.isDark) darkColorScheme(
            primary = palette.primary, secondary = palette.secondary, tertiary = palette.tertiary,
            background = palette.background, surface = palette.surface,
            surfaceVariant = palette.surfaceVariant, onBackground = palette.onBackground,
            onSurface = palette.onSurface, outline = palette.outline
        ) else lightColorScheme(
            primary = palette.primary, secondary = palette.secondary, tertiary = palette.tertiary,
            background = palette.background, surface = palette.surface,
            surfaceVariant = palette.surfaceVariant, onBackground = palette.onBackground,
            onSurface = palette.onSurface, outline = palette.outline
        )
    } else if (palette.isDark) darkColorScheme(
        primary = palette.primary, secondary = palette.secondary, tertiary = palette.tertiary,
        background = palette.background, surface = palette.surface, onSurface = palette.onSurface
    ) else lightColorScheme(
        primary = palette.primary, secondary = palette.secondary, tertiary = palette.tertiary,
        background = palette.background, surface = palette.surface, onSurface = palette.onSurface
    )

    MaterialTheme(colorScheme = colors, shapes = AppShapes, typography = Typography(), content = content)
}
