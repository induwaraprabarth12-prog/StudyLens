package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val StudyDarkColorScheme = darkColorScheme(
    primary = TealPrimary,
    onPrimary = TealOnPrimary,
    primaryContainer = TealContainer,
    onPrimaryContainer = TealOnContainer,
    secondary = IndigoSecondary,
    onSecondary = IndigoOnSecondary,
    secondaryContainer = IndigoContainer,
    onSecondaryContainer = IndigoOnContainer,
    tertiary = AmberTertiary,
    onTertiary = AmberOnTertiary,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberOnContainer,
    background = ObsidianBg,
    onBackground = ChalkText,
    surface = SlateSurface,
    onSurface = ChalkText,
    surfaceVariant = SlateSurfaceContainer,
    onSurfaceVariant = MutedSlateText,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurfaceContainerLow,
    surfaceContainer = SlateSurfaceContainer,
    surfaceContainerHigh = SlateSurfaceContainerHigh,
    surfaceContainerHighest = SlateSurfaceContainerHighest,
    outline = SubtleSlateOutline,
    outlineVariant = HairlineOutline,
    error = CoralError,
    onError = CoralOnError,
    errorContainer = CoralContainer,
    onErrorContainer = CoralOnContainer,
)

private val StudyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Immutable
data class StudySemanticColors(
    val success: Color = EmeraldSuccess,
    val successContainer: Color = EmeraldContainer,
    val onSuccessContainer: Color = EmeraldOnContainer,
    val warning: Color = AmberTertiary,
    val warningContainer: Color = AmberContainer,
    val onWarningContainer: Color = AmberOnContainer,
    val cardBorder: Color = HairlineOutline,
    val cardBorderStrong: Color = SubtleSlateOutline,
)

val LocalStudyColors = staticCompositionLocalOf { StudySemanticColors() }

@Composable
fun StudyLensTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalStudyColors provides StudySemanticColors()) {
        MaterialTheme(
            colorScheme = StudyDarkColorScheme,
            typography = StudyTypography,
            shapes = StudyShapes,
            content = content,
        )
    }
}
