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
    primary = Color(0xFF141414),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4F7A0),
    onPrimaryContainer = Color(0xFF1E2A00),
    secondary = Color(0xFF4A5A1C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE4F7A0),
    onSecondaryContainer = Color(0xFF1E2A00),
    tertiary = Color(0xFFA84B12),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE1CC),
    onTertiaryContainer = Color(0xFF3A1500),
    background = Color(0xFFF4F3EF),
    onBackground = Color(0xFF141414),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF141414),
    surfaceVariant = Color(0xFFEFEEE9),
    onSurfaceVariant = Color(0xFF62625D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAF9F6),
    surfaceContainer = Color(0xFFEFEEE9),
    surfaceContainerHigh = Color(0xFFE8E7E1),
    surfaceContainerHighest = Color(0xFFE1E0DA),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE1E0DA),
    outline = Color(0xFF8A8984),
    outlineVariant = Color(0xFFE3E2DC),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF141414),
    inverseOnSurface = Color(0xFFF4F3EF),
    inversePrimary = Color(0xFFD7F36B),
    scrim = Color(0xFF000000),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFD7F36B),
    onPrimary = Color(0xFF141414),
    primaryContainer = Color(0xFF3A4A12),
    onPrimaryContainer = Color(0xFFE4F7A0),
    secondary = Color(0xFFC6D88E),
    onSecondary = Color(0xFF1E2A00),
    secondaryContainer = Color(0xFF3A4A12),
    onSecondaryContainer = Color(0xFFE4F7A0),
    tertiary = Color(0xFFFFAB76),
    onTertiary = Color(0xFF3A1500),
    tertiaryContainer = Color(0xFF4A2410),
    onTertiaryContainer = Color(0xFFFFE1CC),
    background = Color(0xFF0E0E0F),
    onBackground = Color(0xFFF2F2EE),
    surface = Color(0xFF18181A),
    onSurface = Color(0xFFF2F2EE),
    surfaceVariant = Color(0xFF242427),
    onSurfaceVariant = Color(0xFFA8A8A2),
    surfaceContainerLowest = Color(0xFF0A0A0B),
    surfaceContainerLow = Color(0xFF141416),
    surfaceContainer = Color(0xFF1C1C1F),
    surfaceContainerHigh = Color(0xFF242427),
    surfaceContainerHighest = Color(0xFF2E2E32),
    surfaceBright = Color(0xFF2E2E32),
    surfaceDim = Color(0xFF0E0E0F),
    outline = Color(0xFF8D8D88),
    outlineVariant = Color(0xFF2E2E32),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    inverseSurface = Color(0xFFF2F2EE),
    inverseOnSurface = Color(0xFF18181A),
    inversePrimary = Color(0xFF141414),
    scrim = Color(0xFF000000),
)

/**
 * A card colour scheme: the card, its text ink, a quieter ink for secondary lines, and the
 * accent used for buttons on the card.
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
    /** Top bars sit on the screen ground. */
    val bar: Paint,
    /** Home's balance card: black with white text, lime in dark theme. */
    val hero: Paint,
) {
    val home: Paint get() = hero
    fun paint(name: PaintName) = paints.getValue(name)
}

private fun tint(card: Long, ink: Long) = Paint(Color(card), Color(ink), Color(ink).copy(alpha = 0.72f), Color(ink))

private val LightXpense = XpenseColors(
    owed = Color(0xFF157F4A),
    owing = Color(0xFFA84B12),
    paints = mapOf(
        PaintName.MARIGOLD to tint(0xFFFBEAC0, 0xFF4A3300),
        PaintName.PEACOCK to tint(0xFFD8ECEA, 0xFF0B3B38),
        PaintName.RANI to tint(0xFFF6DDE7, 0xFF5A1030),
        PaintName.LEAF to tint(0xFFDDEEDB, 0xFF163D19),
        PaintName.SKY to tint(0xFFDCE9F7, 0xFF0F2E4F),
        PaintName.BRICK to tint(0xFFF7E0D6, 0xFF4F1C0D),
    ),
    isDark = false,
    bar = Paint(Color(0xFFF4F3EF), Color(0xFF141414), Color(0xFF62625D), Color(0xFF141414)),
    hero = Paint(Color(0xFF151515), Color(0xFFFFFFFF), Color(0xFFFFFFFF).copy(alpha = 0.66f), Color(0xFFD7F36B)),
)

private val DarkXpense = XpenseColors(
    owed = Color(0xFF7BDCA2),
    owing = Color(0xFFFFAB76),
    paints = mapOf(
        PaintName.MARIGOLD to tint(0xFF3A2C0A, 0xFFFFE19A),
        PaintName.PEACOCK to tint(0xFF12302E, 0xFFB8EAE4),
        PaintName.RANI to tint(0xFF3A1424, 0xFFFFC2D9),
        PaintName.LEAF to tint(0xFF17301A, 0xFFBFE8BC),
        PaintName.SKY to tint(0xFF142638, 0xFFC4DEFF),
        PaintName.BRICK to tint(0xFF3A1D13, 0xFFFFC9B3),
    ),
    isDark = true,
    bar = Paint(Color(0xFF0E0E0F), Color(0xFFF2F2EE), Color(0xFFA8A8A2), Color(0xFFF2F2EE)),
    hero = Paint(Color(0xFFD7F36B), Color(0xFF111111), Color(0xFF111111).copy(alpha = 0.66f), Color(0xFF111111)),
)

/** Each group's tint is fixed by its id, so it never changes between devices. */
fun paintNameFor(groupId: String): PaintName {
    var h = 0
    groupId.forEach { h = 31 * h + it.code }
    return PaintName.entries[Math.floorMod(h, PaintName.entries.size)]
}

val LocalXpenseColors = staticCompositionLocalOf { LightXpense }

// ------------------------------------------------------------------ type

/** Bricolage Grotesque (OFL): amounts and headings. */
val DisplayFont = FontFamily(
    Font(R.font.display_semibold, FontWeight.SemiBold),
    Font(R.font.display_bold, FontWeight.Bold),
    Font(R.font.display_extrabold, FontWeight.ExtraBold),
)

/** Figtree (OFL): everything else. */
val TextFont = FontFamily(
    Font(R.font.text_regular, FontWeight.Normal),
    Font(R.font.text_medium, FontWeight.Medium),
    Font(R.font.text_semibold, FontWeight.SemiBold),
    Font(R.font.text_bold, FontWeight.Bold),
)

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
    boardFigure = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 52.sp, lineHeight = 56.sp, letterSpacing = (-1.5).sp),
    boardFigureSmall = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-1).sp),
    boardTitle = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp, letterSpacing = (-0.5).sp),
    amountRow = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp, fontFeatureSettings = TABULAR),
    amountEntry = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, lineHeight = 52.sp, letterSpacing = (-1).sp, fontFeatureSettings = TABULAR),
    wordmark = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.5).sp),
    plaque = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
)

val LocalXpenseType = staticCompositionLocalOf { Type }

private val Base = Typography()
private fun TextStyle.text(weight: FontWeight = FontWeight.Normal) = copy(fontFamily = TextFont, fontWeight = weight, letterSpacing = 0.sp)
private val AppTypography = Typography(
    displayLarge = Base.displayLarge.copy(fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold),
    displayMedium = Base.displayMedium.copy(fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold),
    displaySmall = Base.displaySmall.copy(fontFamily = DisplayFont, fontWeight = FontWeight.Bold),
    headlineLarge = Base.headlineLarge.copy(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = Base.headlineMedium.copy(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.3).sp),
    titleMedium = Base.titleMedium.text(FontWeight.SemiBold),
    titleSmall = Base.titleSmall.text(FontWeight.SemiBold),
    bodyLarge = Base.bodyLarge.text(),
    bodyMedium = Base.bodyMedium.text(),
    bodySmall = Base.bodySmall.text(),
    labelLarge = Base.labelLarge.text(FontWeight.SemiBold).copy(letterSpacing = 0.1.sp),
    labelMedium = Base.labelMedium.text(FontWeight.Medium).copy(letterSpacing = 0.1.sp),
    labelSmall = Base.labelSmall.text(FontWeight.Medium).copy(letterSpacing = 0.1.sp),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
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
            // Screens sit on a transparent Scaffold over the ground, and Material falls back to
            // the inherited content colour there. Without this it is black in dark theme.
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}

object Xpense {
    val colors: XpenseColors @Composable get() = LocalXpenseColors.current
    val type: XpenseType @Composable get() = LocalXpenseType.current
}
