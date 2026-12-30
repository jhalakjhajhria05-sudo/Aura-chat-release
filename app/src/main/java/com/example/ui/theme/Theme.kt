package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemePreference(val label: String) {
    LIGHT("Aura Snow"),
    DARK("Obsidian Slate"),
    SYSTEM("Match System")
}

@Immutable
data class AuraSemanticColors(
    val hairline: Color,
    val strongBorder: Color,
    val codeSurface: Color,
    val accentCyan: Color,
    val coralGlow: Color,
    val sageInk: Color,
    val sageWash: Color,
    val sageBorder: Color,
    val ochreInk: Color,
    val ochreWash: Color,
    val ochreBorder: Color,
    val terracottaInk: Color,
    val terracottaWash: Color,
    val terracottaBorder: Color,
    val diffAddedBg: Color,
    val diffRemovedBg: Color,
)

private val LightSemanticColors = AuraSemanticColors(
    hairline = HairlineStone,
    strongBorder = StrongStoneBorder,
    codeSurface = SoftStoneSurface,
    accentCyan = AuraCyan,
    coralGlow = AuraCoralGlow,
    sageInk = SageInk,
    sageWash = SageWash,
    sageBorder = SageBorder,
    ochreInk = OchreInk,
    ochreWash = OchreWash,
    ochreBorder = OchreBorder,
    terracottaInk = TerracottaInk,
    terracottaWash = TerracottaWash,
    terracottaBorder = TerracottaBorder,
    diffAddedBg = SageWash,
    diffRemovedBg = TerracottaWash,
)

private val DarkSemanticColors = AuraSemanticColors(
    hairline = DarkHairline,
    strongBorder = DarkStrongBorder,
    codeSurface = DarkSurfaceElevated,
    accentCyan = DarkAuraCyan,
    coralGlow = DarkOchreInk,
    sageInk = DarkSageInk,
    sageWash = DarkSageWash,
    sageBorder = DarkSageBorder,
    ochreInk = DarkOchreInk,
    ochreWash = DarkOchreWash,
    ochreBorder = DarkOchreBorder,
    terracottaInk = DarkTerracottaInk,
    terracottaWash = DarkTerracottaWash,
    terracottaBorder = DarkTerracottaBorder,
    diffAddedBg = DarkSageWash,
    diffRemovedBg = DarkTerracottaWash,
)

val LocalAuraSemanticColors = staticCompositionLocalOf { DarkSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = SarvamIndigo,
    onPrimary = Color.White,
    primaryContainer = IndigoWash,
    onPrimaryContainer = IndigoWashInk,
    secondary = AuraCyan,
    onSecondary = Color.White,
    secondaryContainer = SoftStoneSurface,
    onSecondaryContainer = InkCharcoal,
    tertiary = SageInk,
    onTertiary = Color.White,
    background = PaperCanvas,
    onBackground = InkCharcoal,
    surface = ParchmentWhite,
    onSurface = InkCharcoal,
    surfaceVariant = SoftStoneSurface,
    onSurfaceVariant = GraphiteSecondary,
    outline = HairlineStone,
    outlineVariant = StrongStoneBorder,
    error = TerracottaInk,
    onError = Color.White,
    errorContainer = TerracottaWash,
    onErrorContainer = TerracottaInk,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkIndigo,
    onPrimary = Color(0xFF0A0B1E),
    primaryContainer = DarkIndigoContainer,
    onPrimaryContainer = Color(0xFFE1E4FF),
    secondary = DarkAuraCyan,
    onSecondary = Color(0xFF071E29),
    secondaryContainer = DarkSurfaceElevated,
    onSecondaryContainer = DarkInk,
    tertiary = DarkSageInk,
    onTertiary = Color(0xFF0A2417),
    background = DarkObsidianCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkSecondaryInk,
    outline = DarkHairline,
    outlineVariant = DarkStrongBorder,
    error = DarkTerracottaInk,
    onError = Color(0xFF3E120E),
    errorContainer = DarkTerracottaWash,
    onErrorContainer = DarkTerracottaInk,
)

val AuraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

object AuraThemeTokens {
    val semantic: AuraSemanticColors
        @Composable
        get() = LocalAuraSemanticColors.current
}

@Composable
fun AuraAgentTheme(
    preference: ThemePreference = ThemePreference.LIGHT,
    content: @Composable () -> Unit
) {
    val darkTheme = when (preference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalAuraSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AuraTypography,
            shapes = AuraShapes,
            content = content
        )
    }
}
