package com.mealfit.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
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

private val LightColors = lightColorScheme(
    primary = Green40,
    onPrimary = Neutral0,
    primaryContainer = Green90,
    onPrimaryContainer = Green20,
    inversePrimary = Green80,
    secondary = Tangerine40,
    onSecondary = Neutral0,
    secondaryContainer = Tangerine90,
    onSecondaryContainer = Tangerine10,
    tertiary = Berry40,
    onTertiary = Neutral0,
    tertiaryContainer = Berry90,
    onTertiaryContainer = Berry10,
    background = Neutral5,
    onBackground = Neutral10,
    surface = Neutral99,
    onSurface = Neutral10,
    surfaceVariant = Neutral90,
    onSurfaceVariant = Neutral30,
    surfaceTint = Green40,
    inverseSurface = Neutral20,
    inverseOnSurface = Neutral95,
    error = Color(0xFFB3261E),
    onError = Neutral0,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    outline = Neutral50,
    outlineVariant = Neutral80,
    scrim = Color(0xFF000000),
    surfaceBright = Neutral99,
    surfaceDim = Neutral90,
    surfaceContainerLowest = Neutral0,
    surfaceContainerLow = Color(0xFFF1F8EC),
    surfaceContainer = Color(0xFFEBF3E5),
    surfaceContainerHigh = Color(0xFFE5EEDF),
    surfaceContainerHighest = Color(0xFFDFEAD9),
)

private val DarkColors = darkColorScheme(
    primary = Green80,
    onPrimary = Green10,
    primaryContainer = Green30,
    onPrimaryContainer = Green90,
    inversePrimary = Green40,
    secondary = Tangerine80,
    onSecondary = Tangerine10,
    secondaryContainer = Tangerine30,
    onSecondaryContainer = Tangerine90,
    tertiary = Berry80,
    onTertiary = Berry10,
    tertiaryContainer = Berry30,
    onTertiaryContainer = Berry90,
    background = SurfaceDark,
    onBackground = Color(0xFFE4F0DE),
    surface = SurfaceDarkLow,
    onSurface = Color(0xFFE4F0DE),
    surfaceVariant = SurfaceDarkHighest,
    onSurfaceVariant = Neutral80,
    surfaceTint = Green80,
    inverseSurface = Color(0xFFE4F0DE),
    inverseOnSurface = SurfaceDarkHighest,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Neutral60,
    outlineVariant = Neutral30,
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF2E3D31),
    surfaceDim = SurfaceDark,
    surfaceContainerLowest = Color(0xFF08100B),
    surfaceContainerLow = SurfaceDarkLow,
    surfaceContainer = SurfaceDarkMid,
    surfaceContainerHigh = SurfaceDarkHigh,
    surfaceContainerHighest = SurfaceDarkHighest,
)

val MealFitShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun MealFitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MealFitTypography,
        shapes = MealFitShapes,
        content = content,
    )
}
