package com.example.xpensesplitter.ui.theme

import androidx.compose.material3.LocalContentColor
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.model.ThemeMode

// ------------------------------------------------------------------ colour

private val LightScheme = lightColorScheme(
    primary = Color(0xFF00626C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB5ECF2),
    onPrimaryContainer = Color(0xFF00262A),
    secondary = Color(0xFF6B5D2F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE08A),
    onSecondaryContainer = Color(0xFF261A00),
    tertiary = Color(0xFF8A4A00),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF2F3EE),
    onBackground = Color(0xFF1A1C18),
    surface = Color(0xFFFAFBF7),
    onSurface = Color(0xFF1A1C18),
    surfaceVariant = Color(0xFFE1E4DC),
    onSurfaceVariant = Color(0xFF454A42),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF0E9),
    surfaceContainer = Color(0xFFE8EBE3),
    surfaceContainerHigh = Color(0xFFE1E4DC),
    surfaceContainerHighest = Color(0xFFDADDD5),
    surfaceBright = Color(0xFFFAFBF7),
    surfaceDim = Color(0xFFDADDD5),
    outline = Color(0xFF737970),
    outlineVariant = Color(0xFFC5C9BF),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF2F312D),
    inverseOnSurface = Color(0xFFF0F1EA),
    inversePrimary = Color(0xFF82D3DD),
    scrim = Color(0xFF000000),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF82D3DD),
    onPrimary = Color(0xFF00363B),
    primaryContainer = Color(0xFF004F57),
    onPrimaryContainer = Color(0xFFB5ECF2),
    secondary = Color(0xFFD9C68C),
    onSecondary = Color(0xFF3A2F05),
    secondaryContainer = Color(0xFF4D3B00),
    onSecondaryContainer = Color(0xFFFFE08A),
    tertiary = Color(0xFFF2B46E),
    onTertiary = Color(0xFF4A2800),
    background = Color(0xFF111310),
    onBackground = Color(0xFFE2E3DC),
    surface = Color(0xFF181B16),
    onSurface = Color(0xFFE2E3DC),
    surfaceVariant = Color(0xFF2C2F29),
    onSurfaceVariant = Color(0xFFC4C8BD),
    surfaceContainerLowest = Color(0xFF0C0E0B),
    surfaceContainerLow = Color(0xFF1D201B),
    surfaceContainer = Color(0xFF222520),
    surfaceContainerHigh = Color(0xFF2C2F29),
    surfaceContainerHighest = Color(0xFF373A34),
    surfaceBright = Color(0xFF373A34),
    surfaceDim = Color(0xFF111310),
    outline = Color(0xFF8E9388),
    outlineVariant = Color(0xFF43483F),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    inverseSurface = Color(0xFFE2E3DC),
    inverseOnSurface = Color(0xFF2F312D),
    inversePrimary = Color(0xFF00626C),
    scrim = Color(0xFF000000),
)

/**
 * A signboard paint: the field, the lettering, the lettering's shade, and the accent
 * used for lorry-art trim (teeth, rosettes, fringe). The accent never carries text.
 */
@Immutable
data class Paint(val board: Color, val ink: Color, val shade: Color, val accent: Color)

enum class PaintName { MARIGOLD, PEACOCK, RANI, LEAF, SKY, BRICK }

@Immutable
data class XpenseColors(
    val owed: Color,
    val owing: Color,
    val paints: Map<PaintName, Paint>,
    val isDark: Boolean,
    /** The title bar on every screen: black with marigold lettering, apart from any board. */
    val bar: Paint,
) {
    val home: Paint get() = paints.getValue(PaintName.MARIGOLD)
    fun paint(name: PaintName) = paints.getValue(name)
}

private val LightXpense = XpenseColors(
    owed = Color(0xFF1E6B30),
    owing = Color(0xFF8A4A00),
    paints = mapOf(
        PaintName.MARIGOLD to Paint(Color(0xFFF6C445), Color(0xFF1B1600), Color(0xFF00626C), Color(0xFF1B1600)),
        PaintName.PEACOCK to Paint(Color(0xFF00626C), Color(0xFFFFFFFF), Color(0xFF00282C), Color(0xFFF6C445)),
        PaintName.RANI to Paint(Color(0xFFB8195A), Color(0xFFFFFFFF), Color(0xFF47001F), Color(0xFFF6C445)),
        PaintName.LEAF to Paint(Color(0xFF2D7432), Color(0xFFFFFFFF), Color(0xFF0B2C0E), Color(0xFFF6C445)),
        PaintName.SKY to Paint(Color(0xFF86C8EA), Color(0xFF04202D), Color(0xFF1D4E89), Color(0xFFF6C445)),
        PaintName.BRICK to Paint(Color(0xFFA2432B), Color(0xFFFFFFFF), Color(0xFF3A130A), Color(0xFFF6C445)),
    ),
    isDark = false,
    bar = Paint(Color(0xFF1B1A15), Color(0xFFF6C445), Color(0xFF000000), Color(0xFFF6C445)),
)

private val DarkXpense = XpenseColors(
    owed = Color(0xFF8FD694),
    owing = Color(0xFFF2B46E),
    paints = mapOf(
        PaintName.MARIGOLD to Paint(Color(0xFF3A2E00), Color(0xFFFFD86B), Color(0xFF000000), Color(0xFFFFD86B)),
        PaintName.PEACOCK to Paint(Color(0xFF00393F), Color(0xFFA6EEF6), Color(0xFF000000), Color(0xFFFFD86B)),
        PaintName.RANI to Paint(Color(0xFF57092B), Color(0xFFFFB2CD), Color(0xFF000000), Color(0xFFFFD86B)),
        PaintName.LEAF to Paint(Color(0xFF103B15), Color(0xFFA9E5A5), Color(0xFF000000), Color(0xFFFFD86B)),
        PaintName.SKY to Paint(Color(0xFF0D3550), Color(0xFFBEE6FF), Color(0xFF000000), Color(0xFFFFD86B)),
        PaintName.BRICK to Paint(Color(0xFF4D1A0E), Color(0xFFFFB59E), Color(0xFF000000), Color(0xFFFFD86B)),
    ),
    isDark = true,
    bar = Paint(Color(0xFF26231B), Color(0xFFFFD86B), Color(0xFF000000), Color(0xFFFFD86B)),
)

/** Each group's paint is fixed by its id, so it never changes between devices. */
fun paintNameFor(groupId: String): PaintName {
    val choices = PaintName.entries.filter { it != PaintName.MARIGOLD }
    var h = 0
    groupId.forEach { h = 31 * h + it.code }
    return choices[Math.floorMod(h, choices.size)]
}

val LocalXpenseColors = staticCompositionLocalOf { LightXpense }

// ------------------------------------------------------------------ type

val BoardFont = FontFamily(
    Font(R.font.board_medium, FontWeight.Medium),
    Font(R.font.board_semibold, FontWeight.SemiBold),
)

/** Rozha One (Indian Type Foundry, OFL), cut to Latin. Used only for the app's name. */
val WordmarkFont = FontFamily(Font(R.font.wordmark_regular, FontWeight.Normal))

private const val TABULAR = "tnum"

@Immutable
data class XpenseType(
    val boardFigure: TextStyle,
    val boardFigureSmall: TextStyle,
    val boardTitle: TextStyle,
    val amountRow: TextStyle,
    val amountEntry: TextStyle,
    val wordmark: TextStyle,
    val plaque: TextStyle,
)

private val Type = XpenseType(
    boardFigure = TextStyle(fontFamily = BoardFont, fontWeight = FontWeight.SemiBold, fontSize = 64.sp, lineHeight = 60.sp),
    boardFigureSmall = TextStyle(fontFamily = BoardFont, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, lineHeight = 42.sp),
    boardTitle = TextStyle(fontFamily = BoardFont, fontWeight = FontWeight.Medium, fontSize = 30.sp, lineHeight = 30.sp),
    amountRow = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp, fontFeatureSettings = TABULAR),
    amountEntry = TextStyle(fontWeight = FontWeight.Medium, fontSize = 40.sp, lineHeight = 48.sp, fontFeatureSettings = TABULAR),
    wordmark = TextStyle(fontFamily = WordmarkFont, fontSize = 28.sp, lineHeight = 34.sp),
    plaque = TextStyle(fontFamily = BoardFont, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 26.sp, letterSpacing = 0.5.sp),
)

val LocalXpenseType = staticCompositionLocalOf { Type }

private val Base = Typography()
private val AppTypography = Typography(
    headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.Medium),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.Medium),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
    bodyLarge = Base.bodyLarge.copy(letterSpacing = 0.sp),
    bodyMedium = Base.bodyMedium.copy(letterSpacing = 0.sp),
    labelLarge = Base.labelLarge,
    labelMedium = Base.labelMedium,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

// ------------------------------------------------------------------ motion

/** True when the person turned animations off (animator duration scale 0). */
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun XpenseTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val reduced = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    CompositionLocalProvider(
        LocalXpenseColors provides if (dark) DarkXpense else LightXpense,
        LocalXpenseType provides Type,
        LocalReducedMotion provides reduced,
    ) {
        val scheme = if (dark) DarkScheme else LightScheme
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes) {
            // Screens sit on a transparent Scaffold over the patterned ground, and Material falls
            // back to the inherited content colour there. Without this it is black in dark theme.
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}

object Xpense {
    val colors: XpenseColors @Composable get() = LocalXpenseColors.current
    val type: XpenseType @Composable get() = LocalXpenseType.current
}
