package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AppColorTheme(
    val label: String,
    val primarySwatch: Color,
    val secondarySwatch: Color,
    val accentSwatch: Color
) {
    COBALT("Cobalt Blue", CobaltPrimary, IndigoSecondary, AmberTertiary),
    EMERALD("Emerald", EmeraldPrimary, EmeraldSecondary, AmberTertiary),
    VIOLET("Amethyst", VioletPrimary, VioletSecondary, VioletTertiary),
    ROSE("Crimson Rose", RosePrimary, RoseSecondary, AmberTertiary),
    SUNSET("Terracotta", SunsetPrimary, SunsetSecondary, SunsetTertiary),
    OCEAN("Ocean Teal", OceanPrimary, OceanSecondary, AmberTertiary),
    DYNAMIC("Wallpaper", Color(0xFF3B82F6), Color(0xFF10B981), Color(0xFFF59E0B));

    companion object {
        fun fromRaw(raw: String?): AppColorTheme =
            entries.firstOrNull { it.name == raw } ?: COBALT
    }
}

private val CobaltLightColors = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = OnCobaltPrimary,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = OnCobaltContainer,
    secondary = IndigoSecondary,
    onSecondary = OnIndigoSecondary,
    secondaryContainer = IndigoContainer,
    onSecondaryContainer = OnIndigoContainer,
    tertiary = AmberTertiary,
    onTertiary = OnAmberTertiary,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = OnAmberContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainer = LightSurfaceContainer,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val CobaltDarkColors = darkColorScheme(
    primary = SkyPrimaryDark,
    onPrimary = OnSkyPrimaryDark,
    primaryContainer = SkyContainerDark,
    onPrimaryContainer = OnSkyContainerDark,
    secondary = IndigoSecondaryDark,
    onSecondary = OnIndigoSecondaryDark,
    secondaryContainer = IndigoContainerDark,
    onSecondaryContainer = OnIndigoContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = OnAmberTertiaryDark,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = OnAmberContainerDark,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainer = DarkSurfaceContainer,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val EmeraldLightColors = CobaltLightColors.copy(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = EmeraldSecondary,
    onSecondary = Color.White,
    secondaryContainer = EmeraldSecondaryContainer,
    onSecondaryContainer = OnEmeraldSecondaryContainer,
    background = EmeraldLightBg,
    surfaceVariant = EmeraldLightSurfaceVariant,
    surfaceContainer = EmeraldLightSurfaceContainer
)

private val EmeraldDarkColors = CobaltDarkColors.copy(
    primary = EmeraldPrimaryDark,
    onPrimary = OnEmeraldPrimaryDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = OnEmeraldContainerDark,
    secondary = EmeraldSecondaryDark,
    onSecondary = OnEmeraldSecondaryDark,
    secondaryContainer = EmeraldSecondaryContainerDark,
    onSecondaryContainer = OnEmeraldSecondaryContainerDark,
    background = EmeraldDarkBg,
    surface = EmeraldDarkSurface,
    surfaceVariant = EmeraldDarkSurfaceVariant,
    surfaceContainer = EmeraldDarkSurfaceContainer
)

private val VioletLightColors = CobaltLightColors.copy(
    primary = VioletPrimary,
    onPrimary = Color.White,
    primaryContainer = VioletContainer,
    onPrimaryContainer = OnVioletContainer,
    secondary = VioletSecondary,
    onSecondary = Color.White,
    secondaryContainer = VioletSecondaryContainer,
    onSecondaryContainer = OnVioletSecondaryContainer,
    tertiary = VioletTertiary,
    onTertiary = Color.White,
    tertiaryContainer = VioletTertiaryContainer,
    onTertiaryContainer = OnVioletTertiaryContainer,
    background = VioletLightBg,
    surfaceVariant = VioletLightSurfaceVariant,
    surfaceContainer = VioletLightSurfaceContainer
)

private val VioletDarkColors = CobaltDarkColors.copy(
    primary = VioletPrimaryDark,
    onPrimary = OnVioletPrimaryDark,
    primaryContainer = VioletContainerDark,
    onPrimaryContainer = OnVioletContainerDark,
    secondary = VioletSecondaryDark,
    onSecondary = OnVioletSecondaryDark,
    secondaryContainer = VioletSecondaryContainerDark,
    onSecondaryContainer = OnVioletSecondaryContainerDark,
    tertiary = VioletTertiaryDark,
    onTertiary = OnVioletTertiaryDark,
    tertiaryContainer = VioletTertiaryContainerDark,
    onTertiaryContainer = OnVioletTertiaryContainerDark,
    background = VioletDarkBg,
    surface = VioletDarkSurface,
    surfaceVariant = VioletDarkSurfaceVariant,
    surfaceContainer = VioletDarkSurfaceContainer
)

private val RoseLightColors = CobaltLightColors.copy(
    primary = RosePrimary,
    onPrimary = Color.White,
    primaryContainer = RoseContainer,
    onPrimaryContainer = OnRoseContainer,
    secondary = RoseSecondary,
    onSecondary = Color.White,
    secondaryContainer = RoseSecondaryContainer,
    onSecondaryContainer = OnRoseSecondaryContainer,
    background = RoseLightBg,
    surfaceVariant = RoseLightSurfaceVariant,
    surfaceContainer = RoseLightSurfaceContainer
)

private val RoseDarkColors = CobaltDarkColors.copy(
    primary = RosePrimaryDark,
    onPrimary = OnRosePrimaryDark,
    primaryContainer = RoseContainerDark,
    onPrimaryContainer = OnRoseContainerDark,
    secondary = RoseSecondaryDark,
    onSecondary = OnRoseSecondaryDark,
    secondaryContainer = RoseSecondaryContainerDark,
    onSecondaryContainer = OnRoseSecondaryContainerDark,
    background = RoseDarkBg,
    surface = RoseDarkSurface,
    surfaceVariant = RoseDarkSurfaceVariant,
    surfaceContainer = RoseDarkSurfaceContainer
)

private val SunsetLightColors = CobaltLightColors.copy(
    primary = SunsetPrimary,
    onPrimary = Color.White,
    primaryContainer = SunsetContainer,
    onPrimaryContainer = OnSunsetContainer,
    secondary = SunsetSecondary,
    onSecondary = Color.White,
    secondaryContainer = SunsetSecondaryContainer,
    onSecondaryContainer = OnSunsetSecondaryContainer,
    tertiary = SunsetTertiary,
    onTertiary = Color.White,
    tertiaryContainer = SunsetTertiaryContainer,
    onTertiaryContainer = OnSunsetTertiaryContainer,
    background = SunsetLightBg,
    surfaceVariant = SunsetLightSurfaceVariant,
    surfaceContainer = SunsetLightSurfaceContainer
)

private val SunsetDarkColors = CobaltDarkColors.copy(
    primary = SunsetPrimaryDark,
    onPrimary = OnSunsetPrimaryDark,
    primaryContainer = SunsetContainerDark,
    onPrimaryContainer = OnSunsetContainerDark,
    secondary = SunsetSecondaryDark,
    onSecondary = OnSunsetSecondaryDark,
    secondaryContainer = SunsetSecondaryContainerDark,
    onSecondaryContainer = OnSunsetSecondaryContainerDark,
    tertiary = SunsetTertiaryDark,
    onTertiary = OnSunsetTertiaryDark,
    tertiaryContainer = SunsetTertiaryContainerDark,
    onTertiaryContainer = OnSunsetTertiaryContainerDark,
    background = SunsetDarkBg,
    surface = SunsetDarkSurface,
    surfaceVariant = SunsetDarkSurfaceVariant,
    surfaceContainer = SunsetDarkSurfaceContainer
)

private val OceanLightColors = CobaltLightColors.copy(
    primary = OceanPrimary,
    onPrimary = Color.White,
    primaryContainer = OceanContainer,
    onPrimaryContainer = OnOceanContainer,
    secondary = OceanSecondary,
    onSecondary = Color.White,
    secondaryContainer = OceanSecondaryContainer,
    onSecondaryContainer = OnOceanSecondaryContainer,
    background = OceanLightBg,
    surfaceVariant = OceanLightSurfaceVariant,
    surfaceContainer = OceanLightSurfaceContainer
)

private val OceanDarkColors = CobaltDarkColors.copy(
    primary = OceanPrimaryDark,
    onPrimary = OnOceanPrimaryDark,
    primaryContainer = OceanContainerDark,
    onPrimaryContainer = OnOceanContainerDark,
    secondary = OceanSecondaryDark,
    onSecondary = OnOceanSecondaryDark,
    secondaryContainer = OceanSecondaryContainerDark,
    onSecondaryContainer = OnOceanSecondaryContainerDark,
    background = OceanDarkBg,
    surface = OceanDarkSurface,
    surfaceVariant = OceanDarkSurfaceVariant,
    surfaceContainer = OceanDarkSurfaceContainer
)

val AsapShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun AsapTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    colorTheme: AppColorTheme = AppColorTheme.COBALT,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val colorScheme: ColorScheme = when (colorTheme) {
        AppColorTheme.DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (useDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (useDarkTheme) CobaltDarkColors else CobaltLightColors
            }
        }
        AppColorTheme.COBALT -> if (useDarkTheme) CobaltDarkColors else CobaltLightColors
        AppColorTheme.EMERALD -> if (useDarkTheme) EmeraldDarkColors else EmeraldLightColors
        AppColorTheme.VIOLET -> if (useDarkTheme) VioletDarkColors else VioletLightColors
        AppColorTheme.ROSE -> if (useDarkTheme) RoseDarkColors else RoseLightColors
        AppColorTheme.SUNSET -> if (useDarkTheme) SunsetDarkColors else SunsetLightColors
        AppColorTheme.OCEAN -> if (useDarkTheme) OceanDarkColors else OceanLightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AsapTypography,
        shapes = AsapShapes,
        content = content
    )
}
