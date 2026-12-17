package com.velo.spend.ui.theme

import android.app.Activity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.velo.spend.R

val VeloFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold)
)

data class VeloThemeSpec(
    val key: String,
    val name: String,
    val shortName: String,
    val subtitle: String,
    val isDark: Boolean,
    val scheme: ColorScheme,
    val incomeColor: Color,
    val expenseColor: Color,
    val transferColor: Color,
    val hairline: Color,
    val elevatedSurface: Color,
    val recessedSurface: Color,
    val specularTop: Color,
    val specularBottom: Color,
    val ambientGlow: Color
)

val VeloThemes: List<VeloThemeSpec> = listOf(
    VeloThemeSpec(
        key = "obsidian_emerald",
        name = "Noir Champagne",
        shortName = "Noir",
        subtitle = "Matte obsidian & brushed gold",
        isDark = true,
        scheme = darkColorScheme(
            primary = Color(0xFFE5C78B),
            onPrimary = Color(0xFF171209),
            primaryContainer = Color(0xFF282217),
            onPrimaryContainer = Color(0xFFF6E6C4),
            secondary = Color(0xFF9CA3AF),
            onSecondary = Color(0xFF111317),
            background = Color(0xFF08080A),
            onBackground = Color(0xFFF5F5F7),
            surface = Color(0xFF121216),
            onSurface = Color(0xFFF5F5F7),
            surfaceVariant = Color(0xFF1B1B21),
            onSurfaceVariant = Color(0xFF8C8C96),
            outline = Color(0xFF27272E),
            error = Color(0xFFE57373)
        ),
        incomeColor = Color(0xFF56D3A2),
        expenseColor = Color(0xFFF08A92),
        transferColor = Color(0xFF8AB8F8),
        hairline = Color(0xFF212127),
        elevatedSurface = Color(0xFF1A1A20),
        recessedSurface = Color(0xFF0D0D11),
        specularTop = Color(0x18FFFFFF),
        specularBottom = Color(0x04FFFFFF),
        ambientGlow = Color(0xFFE5C78B)
    ),
    VeloThemeSpec(
        key = "amoled_pitch",
        name = "Monochrome Stealth",
        shortName = "Stealth",
        subtitle = "Pure OLED black & milled silver",
        isDark = true,
        scheme = darkColorScheme(
            primary = Color(0xFFF4F4F6),
            onPrimary = Color(0xFF08080A),
            primaryContainer = Color(0xFF202026),
            onPrimaryContainer = Color(0xFFFAFAFC),
            secondary = Color(0xFFA1A1AA),
            onSecondary = Color(0xFF08080A),
            background = Color(0xFF000000),
            onBackground = Color(0xFFFAFAFC),
            surface = Color(0xFF101014),
            onSurface = Color(0xFFFAFAFC),
            surfaceVariant = Color(0xFF19191F),
            onSurfaceVariant = Color(0xFF8A8A94),
            outline = Color(0xFF24242C),
            error = Color(0xFFF07878)
        ),
        incomeColor = Color(0xFF56D3A2),
        expenseColor = Color(0xFFF08A92),
        transferColor = Color(0xFF93B4FA),
        hairline = Color(0xFF1E1E24),
        elevatedSurface = Color(0xFF18181E),
        recessedSurface = Color(0xFF09090C),
        specularTop = Color(0x16FFFFFF),
        specularBottom = Color(0x03FFFFFF),
        ambientGlow = Color(0xFFFFFFFF)
    ),
    VeloThemeSpec(
        key = "midnight_indigo",
        name = "Midnight Slate",
        shortName = "Slate",
        subtitle = "Deep graphite-navy & glacial blue",
        isDark = true,
        scheme = darkColorScheme(
            primary = Color(0xFF7DD3FC),
            onPrimary = Color(0xFF071A26),
            primaryContainer = Color(0xFF132638),
            onPrimaryContainer = Color(0xFFE0F2FE),
            secondary = Color(0xFFA5B4FC),
            onSecondary = Color(0xFF0E142B),
            background = Color(0xFF070A11),
            onBackground = Color(0xFFF1F5F9),
            surface = Color(0xFF101623),
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF182032),
            onSurfaceVariant = Color(0xFF8B98B0),
            outline = Color(0xFF232E44),
            error = Color(0xFFF08090)
        ),
        incomeColor = Color(0xFF56D3A2),
        expenseColor = Color(0xFFF08A92),
        transferColor = Color(0xFF7DD3FC),
        hairline = Color(0xFF1D273B),
        elevatedSurface = Color(0xFF161F30),
        recessedSurface = Color(0xFF0B101A),
        specularTop = Color(0x18E0F2FE),
        specularBottom = Color(0x04FFFFFF),
        ambientGlow = Color(0xFF38BDF8)
    ),
    VeloThemeSpec(
        key = "emerald_studio",
        name = "Obsidian Jade",
        shortName = "Jade",
        subtitle = "Charcoal dark & muted emerald",
        isDark = true,
        scheme = darkColorScheme(
            primary = Color(0xFF3FD49F),
            onPrimary = Color(0xFF042117),
            primaryContainer = Color(0xFF0E2920),
            onPrimaryContainer = Color(0xFFD1FAE5),
            secondary = Color(0xFF94A3B8),
            onSecondary = Color(0xFF0B1214),
            background = Color(0xFF080B0B),
            onBackground = Color(0xFFF1F5F4),
            surface = Color(0xFF111717),
            onSurface = Color(0xFFF1F5F4),
            surfaceVariant = Color(0xFF192222),
            onSurfaceVariant = Color(0xFF889996),
            outline = Color(0xFF23302E),
            error = Color(0xFFF08A92)
        ),
        incomeColor = Color(0xFF3FD49F),
        expenseColor = Color(0xFFF08A92),
        transferColor = Color(0xFF7DD3FC),
        hairline = Color(0xFF1D2726),
        elevatedSurface = Color(0xFF161F1F),
        recessedSurface = Color(0xFF0C1010),
        specularTop = Color(0x16D1FAE5),
        specularBottom = Color(0x04FFFFFF),
        ambientGlow = Color(0xFF10B981)
    ),
    VeloThemeSpec(
        key = "cyber_sunset",
        name = "Rosewood Noir",
        shortName = "Rose",
        subtitle = "Deep espresso & brushed rose gold",
        isDark = true,
        scheme = darkColorScheme(
            primary = Color(0xFFE6ABA0),
            onPrimary = Color(0xFF24110E),
            primaryContainer = Color(0xFF2D1C1A),
            onPrimaryContainer = Color(0xFFFDE6E1),
            secondary = Color(0xFFC4B5FD),
            onSecondary = Color(0xFF1B142B),
            background = Color(0xFF0D0A0B),
            onBackground = Color(0xFFF6F1F1),
            surface = Color(0xFF171214),
            onSurface = Color(0xFFF6F1F1),
            surfaceVariant = Color(0xFF221A1D),
            onSurfaceVariant = Color(0xFFA09195),
            outline = Color(0xFF32272B),
            error = Color(0xFFF08A92)
        ),
        incomeColor = Color(0xFF6DD9A0),
        expenseColor = Color(0xFFF08A92),
        transferColor = Color(0xFFF4C96B),
        hairline = Color(0xFF292023),
        elevatedSurface = Color(0xFF1F181B),
        recessedSurface = Color(0xFF110D0F),
        specularTop = Color(0x18FDE6E1),
        specularBottom = Color(0x04FFFFFF),
        ambientGlow = Color(0xFFE6ABA0)
    ),
    VeloThemeSpec(
        key = "nordic_frost",
        name = "Ivory Editorial",
        shortName = "Ivory",
        subtitle = "Warm gallery alabaster & ink",
        isDark = false,
        scheme = lightColorScheme(
            primary = Color(0xFF18181B),
            onPrimary = Color(0xFFFAFAFA),
            primaryContainer = Color(0xFFEBE7DF),
            onPrimaryContainer = Color(0xFF18181B),
            secondary = Color(0xFF52525B),
            onSecondary = Color(0xFFFFFFFF),
            background = Color(0xFFF5F2EC),
            onBackground = Color(0xFF141413),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF141413),
            surfaceVariant = Color(0xFFECE9E2),
            onSurfaceVariant = Color(0xFF6F6F6A),
            outline = Color(0xFFE4E0D7),
            error = Color(0xFFDC2626)
        ),
        incomeColor = Color(0xFF15803D),
        expenseColor = Color(0xFFBE123C),
        transferColor = Color(0xFF1D4ED8),
        hairline = Color(0xFFE9E5DC),
        elevatedSurface = Color(0xFFF0EDE6),
        recessedSurface = Color(0xFFEAE6DE),
        specularTop = Color(0xD8FFFFFF),
        specularBottom = Color(0x10141413),
        ambientGlow = Color(0xFFD6CFC2)
    )
)

fun themeByKey(key: String): VeloThemeSpec =
    VeloThemes.firstOrNull { it.key == key } ?: VeloThemes.first()

val LocalVeloTheme = staticCompositionLocalOf { VeloThemes.first() }

private val VeloTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum"
    ),
    displayMedium = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.7).sp,
        fontFeatureSettings = "tnum"
    ),
    displaySmall = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.7).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = "tnum"
    ),
    titleLarge = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp,
        fontFeatureSettings = "tnum"
    ),
    titleSmall = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.05).sp,
        fontFeatureSettings = "tnum"
    ),
    bodyLarge = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    bodySmall = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    labelLarge = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = VeloFontFamily,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.1.sp,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun VeloTheme(
    themeKey: String,
    content: @Composable () -> Unit
) {
    val spec = themeByKey(themeKey)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                @Suppress("DEPRECATION")
                window.statusBarColor = spec.scheme.background.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = spec.scheme.background.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !spec.isDark
                controller.isAppearanceLightNavigationBars = !spec.isDark
            }
        }
    }

    CompositionLocalProvider(LocalVeloTheme provides spec) {
        MaterialTheme(
            colorScheme = spec.scheme,
            typography = VeloTypography,
            content = content
        )
    }
}
