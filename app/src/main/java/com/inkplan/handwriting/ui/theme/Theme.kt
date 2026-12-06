package com.inkplan.handwriting.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkplan.handwriting.i18n.AppStrings
import com.inkplan.handwriting.i18n.LocalAppStrings
import com.inkplan.handwriting.i18n.ZhCnStrings

@Immutable
data class InkColors(
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val fg: Color,
    val fgSecondary: Color,
    val fgMuted: Color,
    val border: Color,
    val borderStrong: Color,
    val invertedBg: Color,
    val invertedFg: Color,
    val accentSoft: Color,
    val danger: Color
)

val LightInkColors = InkColors(
    bg = Color(0xFFFAF8F5),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFF2EFE9),
    fg = Color(0xFF141414),
    fgSecondary = Color(0xFF57534E),
    fgMuted = Color(0xFF8C867E),
    border = Color(0xFFE3DED6),
    borderStrong = Color(0xFF141414),
    invertedBg = Color(0xFF141414),
    invertedFg = Color(0xFFFAF8F5),
    accentSoft = Color(0xFFEAE5DC),
    danger = Color(0xFFB91C1C)
)

val DarkInkColors = InkColors(
    bg = Color(0xFF0E0E0E),
    surface = Color(0xFF161616),
    surfaceAlt = Color(0xFF202020),
    fg = Color(0xFFF5F5F4),
    fgSecondary = Color(0xFFA8A29E),
    fgMuted = Color(0xFF78716C),
    border = Color(0xFF292524),
    borderStrong = Color(0xFFF5F5F4),
    invertedBg = Color(0xFFF5F5F4),
    invertedFg = Color(0xFF0E0E0E),
    accentSoft = Color(0xFF262422),
    danger = Color(0xFFEF4444)
)

val LocalInkColors = staticCompositionLocalOf { LightInkColors }

private val InkTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        letterSpacing = 0.4.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp
    )
)

private val InkShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp)
)

@Composable
fun InkPlanTheme(
    darkTheme: Boolean,
    strings: AppStrings = ZhCnStrings,
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkInkColors else LightInkColors
    val m3Colors = if (darkTheme) {
        darkColorScheme(
            primary = colors.invertedBg,
            onPrimary = colors.invertedFg,
            background = colors.bg,
            onBackground = colors.fg,
            surface = colors.surface,
            onSurface = colors.fg,
            outline = colors.borderStrong
        )
    } else {
        lightColorScheme(
            primary = colors.invertedBg,
            onPrimary = colors.invertedFg,
            background = colors.bg,
            onBackground = colors.fg,
            surface = colors.surface,
            onSurface = colors.fg,
            outline = colors.borderStrong
        )
    }

    CompositionLocalProvider(
        LocalInkColors provides colors,
        LocalAppStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = m3Colors,
            typography = InkTypography,
            shapes = InkShapes,
            content = content
        )
    }
}
