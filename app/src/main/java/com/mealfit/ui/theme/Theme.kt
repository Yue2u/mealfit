package com.mealfit.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Green40,
    onPrimary = Neutral90,
    primaryContainer = Green90,
    onPrimaryContainer = Green10,
    secondary = Olive40,
    onSecondary = Neutral90,
    secondaryContainer = Olive80,
    tertiary = Clay40,
    onTertiary = Neutral90,
    tertiaryContainer = Clay80,
    background = Neutral90,
    onBackground = Neutral10,
)

private val DarkColors = darkColorScheme(
    primary = Green80,
    onPrimary = Green10,
    primaryContainer = Green40,
    onPrimaryContainer = Green90,
    secondary = Olive80,
    onSecondary = Neutral10,
    tertiary = Clay80,
    onTertiary = Neutral10,
    background = SurfaceDark,
)

@Composable
fun MealFitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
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
        content = content,
    )
}
