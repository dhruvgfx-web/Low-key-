package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.model.AuraTemplateId

data class AuraVisualConfig(
    val templateId: AuraTemplateId = AuraTemplateId.AURA,
    val palette: AuraPalette = AuraPalettes.getValue(AuraTemplateId.AURA),
    val cornerRadiusDp: Int = 22,
    val blurIntensity: Float = 0.72f,
    val glowEnabled: Boolean = true,
    val lyricScale: Float = 1.0f
)

val LocalAuraVisualConfig = staticCompositionLocalOf { AuraVisualConfig() }

@Composable
fun AuraTheme(
    config: AuraVisualConfig = AuraVisualConfig(),
    content: @Composable () -> Unit
) {
    val palette = AuraPalettes[config.templateId] ?: AuraPalettes.getValue(AuraTemplateId.AURA)
    val effectiveRadius = if (palette.harshBorders) config.cornerRadiusDp.coerceAtMost(10) else config.cornerRadiusDp

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            secondary = palette.secondary,
            tertiary = palette.tertiary,
            background = palette.background,
            onBackground = palette.onBackground,
            surface = palette.surface,
            onSurface = palette.onSurface,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = palette.mutedText,
            outline = palette.borderColor
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            secondary = palette.secondary,
            tertiary = palette.tertiary,
            background = palette.background,
            onBackground = palette.onBackground,
            surface = palette.surface,
            onSurface = palette.onSurface,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = palette.mutedText,
            outline = palette.borderColor
        )
    }

    val shapes = Shapes(
        small = RoundedCornerShape((effectiveRadius * 0.55f).dp),
        medium = RoundedCornerShape(effectiveRadius.dp),
        large = RoundedCornerShape((effectiveRadius * 1.25f).coerceAtMost(36f).dp)
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !palette.isDark
                isAppearanceLightNavigationBars = !palette.isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalAuraVisualConfig provides config.copy(
            palette = palette,
            cornerRadiusDp = effectiveRadius
        )
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typographyForTemplate(config.templateId),
            shapes = shapes,
            content = content
        )
    }
}
