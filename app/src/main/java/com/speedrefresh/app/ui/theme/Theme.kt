package com.speedrefresh.app.ui.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowInsetsControllerCompat
import com.speedrefresh.app.data.PaletteStyle
import com.speedrefresh.app.data.ThemeMode

val keyColorOptions = listOf(
    Color(0xFFF44336).toArgb(),
    Color(0xFFE91E63).toArgb(),
    Color(0xFF9C27B0).toArgb(),
    Color(0xFF673AB7).toArgb(),
    Color(0xFF3F51B5).toArgb(),
    Color(0xFF2196F3).toArgb(),
    Color(0xFF00BCD4).toArgb(),
    Color(0xFF009688).toArgb(),
    Color(0xFF4FAF50).toArgb(),
    Color(0xFFFFEB3B).toArgb(),
    Color(0xFFFFC107).toArgb(),
    Color(0xFFFF9800).toArgb(),
    Color(0xFF795548).toArgb(),
    Color(0xFF607D8F).toArgb(),
    Color(0xFFFF9CA8).toArgb(),
)

@Immutable
data class ColorButtonPalette(
    val surfaceContainer: Color,
    val primaryContainer: Color,
    val tertiaryContainer: Color,
    val primary: Color,
    val onPrimary: Color,
)

fun resolveDefaultSeedColor(context: Context, isDark: Boolean): Color {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).primary
    } else {
        Color(0xFF4FAF50)
    }
}

private fun hslColor(hue: Float, saturation: Float, lightness: Float): Color {
    val wrappedHue = ((hue % 360f) + 360f) % 360f
    val clampedSat = saturation.coerceIn(0f, 1f)
    val clampedLight = lightness.coerceIn(0f, 1f)
    return Color(ColorUtils.HSLToColor(floatArrayOf(wrappedHue, clampedSat, clampedLight)))
}

fun buildKernelColorScheme(
    context: Context,
    seedArgb: Int,
    isDark: Boolean,
    isAmoled: Boolean,
    style: PaletteStyle
): ColorScheme {
    if (seedArgb == 0 && style == PaletteStyle.TONAL_SPOT && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dynamic = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        return dynamic.amoledBackground(isAmoled)
    }

    val seedColor = if (seedArgb == 0) resolveDefaultSeedColor(context, isDark) else Color(seedArgb)
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seedColor.toArgb(), hsl)
    val baseHue = hsl[0]
    val baseSat = hsl[1].coerceAtLeast(0.18f)

    val (pSat, sSat, tHueOffset, nSat) = when (style) {
        PaletteStyle.TONAL_SPOT -> listOf(baseSat.coerceAtMost(0.65f), 0.28f, 60f, 0.08f)
        PaletteStyle.NEUTRAL -> listOf(0.22f, 0.14f, 30f, 0.04f)
        PaletteStyle.VIBRANT -> listOf(0.90f, 0.45f, 45f, 0.12f)
        PaletteStyle.EXPRESSIVE -> listOf(0.75f, 0.42f, 120f, 0.10f)
        PaletteStyle.RAINBOW -> listOf(0.85f, 0.50f, 180f, 0.08f)
        PaletteStyle.FRUIT_SALAD -> listOf(0.80f, 0.55f, 240f, 0.09f)
        PaletteStyle.MONOCHROME -> listOf(0.0f, 0.0f, 0f, 0.0f)
        PaletteStyle.FIDELITY -> listOf(baseSat, baseSat * 0.6f, 30f, 0.06f)
        PaletteStyle.CONTENT -> listOf(baseSat, baseSat * 0.45f, 45f, 0.07f)
    }

    val secHue = when (style) {
        PaletteStyle.EXPRESSIVE -> baseHue + 40f
        PaletteStyle.FRUIT_SALAD -> baseHue - 50f
        else -> baseHue
    }
    val terHue = baseHue + tHueOffset

    val scheme = if (isDark) {
        darkColorScheme(
            primary = hslColor(baseHue, pSat, 0.78f),
            onPrimary = hslColor(baseHue, pSat, 0.16f),
            primaryContainer = hslColor(baseHue, pSat * 0.85f, 0.28f),
            onPrimaryContainer = hslColor(baseHue, pSat, 0.90f),
            secondary = hslColor(secHue, sSat, 0.76f),
            onSecondary = hslColor(secHue, sSat, 0.18f),
            secondaryContainer = hslColor(secHue, sSat, 0.28f),
            onSecondaryContainer = hslColor(secHue, sSat, 0.88f),
            tertiary = hslColor(terHue, pSat * 0.8f, 0.78f),
            onTertiary = hslColor(terHue, pSat * 0.8f, 0.18f),
            tertiaryContainer = hslColor(terHue, pSat * 0.7f, 0.28f),
            onTertiaryContainer = hslColor(terHue, pSat * 0.8f, 0.90f),
            background = hslColor(baseHue, nSat, 0.07f),
            onBackground = hslColor(baseHue, nSat * 0.5f, 0.90f),
            surface = hslColor(baseHue, nSat, 0.07f),
            onSurface = hslColor(baseHue, nSat * 0.5f, 0.90f),
            surfaceVariant = hslColor(baseHue, nSat * 1.4f, 0.24f),
            onSurfaceVariant = hslColor(baseHue, nSat, 0.76f),
            surfaceContainerLowest = hslColor(baseHue, nSat, 0.05f),
            surfaceContainerLow = hslColor(baseHue, nSat, 0.10f),
            surfaceContainer = hslColor(baseHue, nSat, 0.12f),
            surfaceContainerHigh = hslColor(baseHue, nSat, 0.16f),
            surfaceContainerHighest = hslColor(baseHue, nSat, 0.20f),
            surfaceBright = hslColor(baseHue, nSat, 0.22f),
            outline = hslColor(baseHue, nSat, 0.52f),
            outlineVariant = hslColor(baseHue, nSat, 0.26f)
        )
    } else {
        lightColorScheme(
            primary = hslColor(baseHue, pSat, 0.36f),
            onPrimary = Color.White,
            primaryContainer = hslColor(baseHue, pSat * 0.9f, 0.88f),
            onPrimaryContainer = hslColor(baseHue, pSat, 0.12f),
            secondary = hslColor(secHue, sSat, 0.38f),
            onSecondary = Color.White,
            secondaryContainer = hslColor(secHue, sSat * 0.85f, 0.88f),
            onSecondaryContainer = hslColor(secHue, sSat, 0.14f),
            tertiary = hslColor(terHue, pSat * 0.8f, 0.38f),
            onTertiary = Color.White,
            tertiaryContainer = hslColor(terHue, pSat * 0.8f, 0.88f),
            onTertiaryContainer = hslColor(terHue, pSat * 0.8f, 0.14f),
            background = hslColor(baseHue, nSat, 0.98f),
            onBackground = hslColor(baseHue, nSat, 0.11f),
            surface = hslColor(baseHue, nSat, 0.98f),
            onSurface = hslColor(baseHue, nSat, 0.11f),
            surfaceVariant = hslColor(baseHue, nSat * 1.4f, 0.88f),
            onSurfaceVariant = hslColor(baseHue, nSat, 0.30f),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = hslColor(baseHue, nSat, 0.95f),
            surfaceContainer = hslColor(baseHue, nSat, 0.93f),
            surfaceContainerHigh = hslColor(baseHue, nSat, 0.90f),
            surfaceContainerHighest = hslColor(baseHue, nSat, 0.87f),
            surfaceBright = Color.White,
            outline = hslColor(baseHue, nSat, 0.48f),
            outlineVariant = hslColor(baseHue, nSat, 0.78f)
        )
    }

    return scheme.amoledBackground(isAmoled)
}

fun ColorScheme.amoledBackground(amoled: Boolean): ColorScheme =
    if (!amoled) this
    else copy(
        background = Color.Black,
        onBackground = Color.White,
        surface = Color.Black,
        onSurface = Color.White,
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF0A0A0A),
        surfaceContainer = Color(0xFF111111),
        surfaceContainerHigh = Color(0xFF181818),
        surfaceContainerHighest = Color(0xFF202020),
        surfaceBright = Color(0xFF181818)
    )

fun ColorScheme.toColorButtonPalette(): ColorButtonPalette = ColorButtonPalette(
    surfaceContainer = surfaceContainer,
    primaryContainer = primaryContainer,
    tertiaryContainer = tertiaryContainer,
    primary = primary,
    onPrimary = onPrimary
)

@Composable
private fun ColorScheme.animateAsState(): ColorScheme {
    val spec = spring<Color>(stiffness = 500f)
    return copy(
        primary = animateColorAsState(primary, spec, label = "p").value,
        onPrimary = animateColorAsState(onPrimary, spec, label = "op").value,
        primaryContainer = animateColorAsState(primaryContainer, spec, label = "pc").value,
        onPrimaryContainer = animateColorAsState(onPrimaryContainer, spec, label = "opc").value,
        secondary = animateColorAsState(secondary, spec, label = "s").value,
        onSecondary = animateColorAsState(onSecondary, spec, label = "os").value,
        secondaryContainer = animateColorAsState(secondaryContainer, spec, label = "sc").value,
        onSecondaryContainer = animateColorAsState(onSecondaryContainer, spec, label = "osc").value,
        tertiary = animateColorAsState(tertiary, spec, label = "t").value,
        tertiaryContainer = animateColorAsState(tertiaryContainer, spec, label = "tc").value,
        background = animateColorAsState(background, spec, label = "bg").value,
        surface = animateColorAsState(surface, spec, label = "sf").value,
        surfaceContainer = animateColorAsState(surfaceContainer, spec, label = "sfc").value,
        surfaceContainerHigh = animateColorAsState(surfaceContainerHigh, spec, label = "sfch").value,
        surfaceContainerLow = animateColorAsState(surfaceContainerLow, spec, label = "sfcl").value,
        surfaceBright = animateColorAsState(surfaceBright, spec, label = "sfb").value,
        onSurface = animateColorAsState(onSurface, spec, label = "osf").value,
        onSurfaceVariant = animateColorAsState(onSurfaceVariant, spec, label = "osfv").value
    )
}

@Composable
fun SpeedRefreshTheme(
    themeMode: ThemeMode,
    keyColor: Int,
    paletteStyle: PaletteStyle,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val isAmoled = themeMode == ThemeMode.AMOLED

    val colorScheme = remember(keyColor, useDark, isAmoled, paletteStyle) {
        buildKernelColorScheme(context, keyColor, useDark, isAmoled, paletteStyle)
    }

    LaunchedEffect(useDark) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !useDark
            isAppearanceLightNavigationBars = !useDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme.animateAsState(),
        typography = Typography(),
        content = content
    )
}
