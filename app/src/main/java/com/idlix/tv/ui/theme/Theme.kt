package com.idlix.tv.ui.theme

import androidx.compose.material3.MaterialTheme as MobileMaterialTheme
import androidx.compose.material3.darkColorScheme as mobileDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.darkColorScheme as tvDarkColorScheme

@OptIn(ExperimentalTvMaterial3Api::class)
private val TvDarkColorScheme = tvDarkColorScheme(
    primary = CinemaCrimson,
    onPrimary = CinemaTextPrimary,
    primaryContainer = CinemaCrimsonDark,
    onPrimaryContainer = CinemaTextPrimary,
    secondary = CinemaSurfaceElevated,
    onSecondary = CinemaTextPrimary,
    background = CinemaBg,
    onBackground = CinemaTextPrimary,
    surface = CinemaSurface,
    onSurface = CinemaTextPrimary,
    surfaceVariant = CinemaSurfaceElevated,
    onSurfaceVariant = CinemaTextSecondary
)

private val MobileDarkColorScheme = mobileDarkColorScheme(
    primary = CinemaCrimson,
    onPrimary = CinemaTextPrimary,
    primaryContainer = CinemaCrimsonDark,
    onPrimaryContainer = CinemaTextPrimary,
    secondary = CinemaSurfaceElevated,
    onSecondary = CinemaTextPrimary,
    background = CinemaBg,
    onBackground = CinemaTextPrimary,
    surface = CinemaSurface,
    onSurface = CinemaTextPrimary,
    surfaceVariant = CinemaSurfaceElevated,
    onSurfaceVariant = CinemaTextSecondary,
    outline = CinemaBorder
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CinePixelTheme(
    content: @Composable () -> Unit
) {
    MobileMaterialTheme(colorScheme = MobileDarkColorScheme) {
        TvMaterialTheme(
            colorScheme = TvDarkColorScheme,
            content = content
        )
    }
}

@Composable
fun IdlixTvTheme(
    content: @Composable () -> Unit
) {
    CinePixelTheme(content = content)
}
