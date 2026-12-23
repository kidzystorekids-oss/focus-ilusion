package com.zenith.detox.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import com.zenith.detox.data.prefs.DetoxSettings
import com.zenith.detox.data.prefs.ZenWallpaperStyle

@Composable
fun ZenWallpaperBackground(
    settings: DetoxSettings,
    modifier: Modifier = Modifier
) {
    val bg = MaterialTheme.colorScheme.background
    val tint = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val alpha = settings.wallpaperIntensity.coerceIn(0.05f, 0.7f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
    ) {
        if (settings.wallpaperStyle != ZenWallpaperStyle.SOLID) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                when (settings.wallpaperStyle) {
                    ZenWallpaperStyle.ZEN_RINGS -> {
                        val center = Offset(size.width * 0.78f, size.height * 0.24f)
                        listOf(0.22f, 0.38f, 0.56f, 0.76f).forEachIndexed { idx, rFactor ->
                            drawCircle(
                                color = tint.copy(alpha = (alpha * 0.22f) / (idx + 1)),
                                radius = size.minDimension * rFactor,
                                center = center,
                                style = Stroke(width = 2.2f)
                            )
                        }
                    }
                    ZenWallpaperStyle.DOT_MATRIX -> {
                        val step = 44f
                        var y = step / 2f
                        while (y < size.height) {
                            var x = step / 2f
                            while (x < size.width) {
                                drawCircle(
                                    color = subtle.copy(alpha = alpha * 0.24f),
                                    radius = 1.8f,
                                    center = Offset(x, y)
                                )
                                x += step
                            }
                            y += step
                        }
                    }
                    ZenWallpaperStyle.CALM_HORIZON -> {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    tint.copy(alpha = alpha * 0.16f),
                                    bg,
                                    subtle.copy(alpha = alpha * 0.12f)
                                )
                            )
                        )
                    }
                    ZenWallpaperStyle.SOLID -> Unit
                }
            }
        }
    }
}
