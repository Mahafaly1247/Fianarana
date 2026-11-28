package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class FianaranaExtraColors(
    val seyesRule: Color,
    val seyesMargin: Color,
    val highlighter: Color,
    val cobaltInk: Color,
    val gold: Color,
    val goldSoft: Color,
    val good: Color,
    val goodSoft: Color,
    val bad: Color,
    val badSoft: Color,
    val line: Color,
    val surfaceElevated: Color,
    val subjectPalette: List<Color>,
)

private val LightExtraColors = FianaranaExtraColors(
    seyesRule = SeyesRuleLight,
    seyesMargin = SeyesMarginLight,
    highlighter = HighlighterLight,
    cobaltInk = CobaltInkLight,
    gold = GoldAccentLight,
    goldSoft = GoldSoftLight,
    good = GoodLight,
    goodSoft = GoodSoftLight,
    bad = BadLight,
    badSoft = BadSoftLight,
    line = LineLight,
    surfaceElevated = SeyesSurface2Light,
    subjectPalette = SubjectColorsLight,
)

private val DarkExtraColors = FianaranaExtraColors(
    seyesRule = SeyesRuleDark,
    seyesMargin = SeyesMarginDark,
    highlighter = HighlighterDark,
    cobaltInk = CobaltInkDark,
    gold = GoldAccentDark,
    goldSoft = GoldSoftDark,
    good = GoodDark,
    goodSoft = GoodSoftDark,
    bad = BadDark,
    badSoft = BadSoftDark,
    line = LineDark,
    surfaceElevated = SeyesSurface2Dark,
    subjectPalette = SubjectColorsDark,
)

val LocalFianaranaColors = staticCompositionLocalOf { LightExtraColors }

private val LightColorScheme = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = TealSoftLight,
    onPrimaryContainer = TealPrimaryLight,
    secondary = CobaltInkLight,
    onSecondary = Color.White,
    secondaryContainer = SeyesSurface2Light,
    onSecondaryContainer = InkLight,
    tertiary = GoldAccentLight,
    onTertiary = Color.White,
    tertiaryContainer = GoldSoftLight,
    onTertiaryContainer = GoldAccentLight,
    background = SeyesBgLight,
    onBackground = InkLight,
    surface = SeyesSurfaceLight,
    onSurface = InkLight,
    surfaceVariant = SeyesSurface2Light,
    onSurfaceVariant = MutedLight,
    outline = LineLight,
    error = BadLight,
    onError = Color.White,
    errorContainer = BadSoftLight,
    onErrorContainer = BadLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = TealPrimaryDark,
    onPrimary = Color(0xFF06242A),
    primaryContainer = TealSoftDark,
    onPrimaryContainer = TealPrimaryDark,
    secondary = CobaltInkDark,
    onSecondary = SeyesBgDark,
    secondaryContainer = SeyesSurface2Dark,
    onSecondaryContainer = InkDark,
    tertiary = GoldAccentDark,
    onTertiary = Color(0xFF281C04),
    tertiaryContainer = GoldSoftDark,
    onTertiaryContainer = GoldAccentDark,
    background = SeyesBgDark,
    onBackground = InkDark,
    surface = SeyesSurfaceDark,
    onSurface = InkDark,
    surfaceVariant = SeyesSurface2Dark,
    onSurfaceVariant = MutedDark,
    outline = LineDark,
    error = BadDark,
    onError = Color(0xFF320D07),
    errorContainer = BadSoftDark,
    onErrorContainer = BadDark,
)

@Composable
fun FianaranaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors

    CompositionLocalProvider(LocalFianaranaColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FianaranaTypography,
            content = content,
        )
    }
}
