package com.zenith.detox.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiParticle(
    val angleRad: Float,
    val speed: Float,
    val size: Float,
    val color: Color
)

@Composable
fun ConfettiBurst(
    triggerKey: Int,
    modifier: Modifier = Modifier
) {
    if (triggerKey <= 0) return

    val progress = remember(triggerKey) { Animatable(0f) }
    val particles = remember(triggerKey) {
        val palette = listOf(
            Color(0xFF6EE7B7),
            Color(0xFF60A5FA),
            Color(0xFFFBBF24),
            Color(0xFFF472B6),
            Color(0xFFA78BFA)
        )
        List(48) {
            ConfettiParticle(
                angleRad = Random.nextFloat() * (2f * Math.PI.toFloat()),
                speed = 180f + Random.nextFloat() * 520f,
                size = 8f + Random.nextFloat() * 10f,
                color = palette.random()
            )
        }
    }

    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 1100, easing = LinearEasing))
    }

    if (progress.value < 1f) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.35f
            val t = progress.value
            val alpha = (1f - t).coerceIn(0f, 1f)
            val gravity = 520f * t * t

            particles.forEach { p ->
                val x = cx + cos(p.angleRad) * p.speed * t
                val y = cy + sin(p.angleRad) * p.speed * t + gravity
                drawRect(
                    color = p.color.copy(alpha = alpha),
                    topLeft = Offset(x, y),
                    size = Size(p.size, p.size * 0.65f)
                )
            }
        }
    }
}
