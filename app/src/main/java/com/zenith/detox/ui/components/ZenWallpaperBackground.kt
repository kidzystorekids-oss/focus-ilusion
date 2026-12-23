package com.zenith.detox.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.zenith.detox.data.prefs.DetoxSettings
import com.zenith.detox.data.prefs.ZenWallpaperStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ZenWallpaperBackground(
    settings: DetoxSettings,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val customBitmap = produceState<ImageBitmap?>(initialValue = null, settings.customWallpaperUri, settings.wallpaperStyle) {
        value = if (settings.wallpaperStyle == ZenWallpaperStyle.CUSTOM_PHOTO && settings.customWallpaperUri.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(settings.customWallpaperUri))?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        } else null
    }.value

    val bg = MaterialTheme.colorScheme.background
    val dimAlpha = (1f - settings.wallpaperIntensity).coerceIn(0.05f, 0.75f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
    ) {
        when (settings.wallpaperStyle) {
            ZenWallpaperStyle.CUSTOM_PHOTO -> {
                if (customBitmap != null) {
                    Image(
                        bitmap = customBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.25f + dimAlpha * 0.45f))
                    )
                }
            }
            ZenWallpaperStyle.SOLID -> Unit
            else -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawZenIllustration(settings.wallpaperStyle)
                }
                if (dimAlpha > 0.18f && !settings.wallpaperStyle.isLightBackground) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = (dimAlpha - 0.15f).coerceIn(0f, 0.55f)))
                    )
                }
            }
        }
    }
}

@Composable
fun ZenWallpaperPreviewCanvas(
    style: ZenWallpaperStyle,
    modifier: Modifier = Modifier
) {
    val bg = MaterialTheme.colorScheme.background
    Box(modifier = modifier.background(bg)) {
        if (style != ZenWallpaperStyle.SOLID && style != ZenWallpaperStyle.CUSTOM_PHOTO) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawZenIllustration(style)
            }
        }
    }
}

private fun DrawScope.drawZenIllustration(style: ZenWallpaperStyle) {
    when (style) {
        ZenWallpaperStyle.NIGHT_CITY -> drawNightCity()
        ZenWallpaperStyle.SAGE_TREE -> drawSageTree()
        ZenWallpaperStyle.STAR_COMET -> drawStarComet()
        ZenWallpaperStyle.INK_CRANE -> drawInkCrane()
        ZenWallpaperStyle.SUNSET_OCEAN -> drawSunsetOcean()
        ZenWallpaperStyle.CUSTOM_PHOTO, ZenWallpaperStyle.SOLID -> Unit
    }
}

private fun DrawScope.drawNightCity() {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF28325C), Color(0xFF1A2143), Color(0xFF0E1328))
        )
    )
    // Stars
    val stars = listOf(
        0.15f to 0.14f, 0.38f to 0.23f, 0.72f to 0.16f, 0.84f to 0.28f,
        0.24f to 0.34f, 0.55f to 0.30f, 0.65f to 0.42f, 0.10f to 0.44f
    )
    stars.forEachIndexed { idx, (sx, sy) ->
        drawCircle(
            color = Color(0xFFD6DCFF).copy(alpha = if (idx % 2 == 0) 0.75f else 0.45f),
            radius = if (idx % 3 == 0) w * 0.009f else w * 0.005f,
            center = Offset(w * sx, h * sy)
        )
    }
    // Skyline buildings
    val buildings = listOf(
        Triple(0.00f, 0.12f, 0.60f),
        Triple(0.11f, 0.11f, 0.54f),
        Triple(0.21f, 0.12f, 0.62f),
        Triple(0.32f, 0.13f, 0.56f),
        Triple(0.45f, 0.11f, 0.63f),
        Triple(0.56f, 0.12f, 0.55f),
        Triple(0.68f, 0.10f, 0.64f),
        Triple(0.77f, 0.13f, 0.58f),
        Triple(0.89f, 0.12f, 0.49f)
    )
    buildings.forEach { (xFrac, wFrac, topFrac) ->
        drawRect(
            color = Color(0xFF10142C),
            topLeft = Offset(w * xFrac, h * topFrac),
            size = Size(w * wFrac, h * (1f - topFrac))
        )
    }
    // Foreground dark band + grass blades
    drawRect(
        color = Color(0xFF0A0D1D),
        topLeft = Offset(0f, h * 0.78f),
        size = Size(w, h * 0.22f)
    )
    for (i in 0..28) {
        val bx = w * (i / 28f)
        val blade = Path().apply {
            moveTo(bx, h)
            lineTo(bx + w * 0.015f, h * 0.76f - ((i % 4) * h * 0.012f))
            lineTo(bx + w * 0.03f, h)
            close()
        }
        drawPath(blade, Color(0xFF050711))
    }
}

private fun DrawScope.drawSageTree() {
    val w = size.width
    val h = size.height
    drawRect(color = Color(0xFF4B6456))
    // Warm sun
    drawCircle(
        color = Color(0xFFC98642),
        radius = w * 0.145f,
        center = Offset(w * 0.26f, h * 0.20f)
    )
    // Rolling dark green hill
    val hill = Path().apply {
        moveTo(0f, h * 0.87f)
        quadraticTo(w * 0.28f, h * 0.83f, w * 0.62f, h * 0.88f)
        quadraticTo(w * 0.82f, h * 0.90f, w, h * 0.85f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(hill, Color(0xFF0D2416))

    // Tree trunk & branches
    val trunkColor = Color(0xFF080D0A)
    drawLine(trunkColor, Offset(w * 0.61f, h * 0.89f), Offset(w * 0.60f, h * 0.56f), strokeWidth = w * 0.032f, cap = StrokeCap.Round)
    val branches = listOf(
        Triple(Offset(w * 0.60f, h * 0.68f), Offset(w * 0.43f, h * 0.58f), w * 0.014f),
        Triple(Offset(w * 0.60f, h * 0.64f), Offset(w * 0.77f, h * 0.56f), w * 0.014f),
        Triple(Offset(w * 0.60f, h * 0.58f), Offset(w * 0.50f, h * 0.48f), w * 0.010f),
        Triple(Offset(w * 0.60f, h * 0.56f), Offset(w * 0.70f, h * 0.49f), w * 0.010f)
    )
    branches.forEach { (start, end, sw) ->
        drawLine(trunkColor, start, end, strokeWidth = sw, cap = StrokeCap.Round)
    }
    // Canopy clusters
    val canopyCenters = listOf(
        0.44f to 0.57f, 0.52f to 0.48f, 0.61f to 0.45f, 0.70f to 0.50f,
        0.77f to 0.57f, 0.39f to 0.64f, 0.66f to 0.60f, 0.53f to 0.59f
    )
    canopyCenters.forEachIndexed { idx, (cx, cy) ->
        drawCircle(
            color = trunkColor.copy(alpha = 0.92f),
            radius = w * (0.055f + (idx % 3) * 0.015f),
            center = Offset(w * cx, h * cy)
        )
    }
    // Birds
    val birds = listOf(0.42f to 0.34f, 0.36f to 0.38f, 0.72f to 0.36f, 0.66f to 0.40f)
    birds.forEach { (bx, by) ->
        val bird = Path().apply {
            moveTo(w * (bx - 0.04f), h * by)
            quadraticTo(w * (bx - 0.015f), h * (by - 0.015f), w * bx, h * by)
            quadraticTo(w * (bx + 0.015f), h * (by - 0.015f), w * (bx + 0.04f), h * by)
        }
        drawPath(bird, trunkColor, style = Stroke(width = 3f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawStarComet() {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF0A1022), Color(0xFF151E3B), Color(0xFF1E294A))
        )
    )
    // Soft clouds
    drawCircle(Color(0xFF475170).copy(alpha = 0.45f), w * 0.35f, Offset(w * 0.05f, h * 0.28f))
    drawCircle(Color(0xFF4E597B).copy(alpha = 0.45f), w * 0.42f, Offset(w * 0.92f, h * 0.56f))
    drawCircle(Color(0xFF3E4866).copy(alpha = 0.40f), w * 0.38f, Offset(w * 0.12f, h * 0.72f))

    // Comet trail
    drawLine(
        brush = Brush.linearGradient(
            listOf(Color(0xFF9F67FF), Color(0xFF6B3FD1).copy(alpha = 0.35f), Color.Transparent),
            start = Offset(w * 0.34f, h * 0.39f),
            end = Offset(w * 0.98f, h * 0.04f)
        ),
        start = Offset(w * 0.34f, h * 0.39f),
        end = Offset(w * 0.98f, h * 0.04f),
        strokeWidth = w * 0.045f,
        cap = StrokeCap.Round
    )
    // Starburst halo & core
    val core = Offset(w * 0.34f, h * 0.39f)
    drawCircle(Color(0xFF9F67FF).copy(alpha = 0.28f), w * 0.12f, core)
    drawCircle(Color(0xFFFFFBEB), w * 0.025f, core)
    drawLine(Color.White, Offset(core.x - w * 0.07f, core.y), Offset(core.x + w * 0.07f, core.y), strokeWidth = 3f)
    drawLine(Color.White, Offset(core.x, core.y - w * 0.07f), Offset(core.x, core.y + w * 0.07f), strokeWidth = 3f)

    // Twinkling stars
    listOf(0.20f to 0.12f, 0.55f to 0.18f, 0.78f to 0.26f, 0.42f to 0.65f, 0.68f to 0.78f).forEach { (x, y) ->
        drawCircle(Color.White.copy(alpha = 0.7f), w * 0.006f, Offset(w * x, h * y))
    }
}

private fun DrawScope.drawInkCrane() {
    val w = size.width
    val h = size.height
    drawRect(color = Color(0xFFF3F2EC))

    // Misty layered ink mountains
    val m1 = Path().apply {
        moveTo(0f, h * 0.28f)
        quadraticTo(w * 0.32f, h * 0.16f, w * 0.65f, h * 0.26f)
        quadraticTo(w * 0.85f, h * 0.30f, w, h * 0.22f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(m1, Color(0xFFE5E5DF))

    val m2 = Path().apply {
        moveTo(0f, h * 0.46f)
        quadraticTo(w * 0.40f, h * 0.37f, w * 0.75f, h * 0.45f)
        lineTo(w, h * 0.42f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(m2, Color(0xFFD2D3CC).copy(alpha = 0.65f))

    // Foreground ink shore
    val shore = Path().apply {
        moveTo(0f, h * 0.77f)
        quadraticTo(w * 0.5f, h * 0.83f, w, h * 0.88f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(shore, Color(0xFF7B7D78).copy(alpha = 0.65f))

    // Plum blossom branch top-right
    val branch = Color(0xFF2B2B2B)
    drawLine(branch, Offset(w, h * 0.04f), Offset(w * 0.64f, h * 0.14f), strokeWidth = w * 0.014f, cap = StrokeCap.Round)
    drawLine(branch, Offset(w * 0.78f, h * 0.10f), Offset(w * 0.71f, h * 0.18f), strokeWidth = w * 0.008f, cap = StrokeCap.Round)
    listOf(0.76f to 0.10f, 0.83f to 0.08f, 0.70f to 0.12f, 0.88f to 0.12f, 0.73f to 0.17f).forEach { (fx, fy) ->
        drawCircle(Color(0xFFD93B30), w * 0.022f, Offset(w * fx, h * fy))
        drawCircle(Color(0xFFFCA5A5), w * 0.008f, Offset(w * fx, h * fy))
    }

    // Minimalist crane silhouette
    val craneCenter = Offset(w * 0.30f, h * 0.67f)
    drawOval(Color.White, topLeft = Offset(craneCenter.x - w * 0.06f, craneCenter.y - h * 0.025f), size = Size(w * 0.12f, h * 0.045f))
    drawOval(Color(0xFF222222), topLeft = Offset(craneCenter.x - w * 0.065f, craneCenter.y - h * 0.015f), size = Size(w * 0.055f, h * 0.035f))
    drawLine(Color(0xFF222222), Offset(craneCenter.x + w * 0.04f, craneCenter.y - h * 0.01f), Offset(craneCenter.x + w * 0.08f, craneCenter.y - h * 0.08f), strokeWidth = 5f)
    drawLine(Color(0xFF222222), Offset(craneCenter.x, craneCenter.y + h * 0.02f), Offset(craneCenter.x, craneCenter.y + h * 0.08f), strokeWidth = 3f)
}

private fun DrawScope.drawSunsetOcean() {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.verticalGradient(
            listOf(
                Color(0xFF2B3B5F),
                Color(0xFFB35F33),
                Color(0xFFE9A84B),
                Color(0xFFFBE17A),
                Color(0xFFD9873E),
                Color(0xFF6B532C)
            )
        )
    )
    // Soft clouds
    drawOval(Color(0xFF9C4D2A).copy(alpha = 0.55f), Offset(w * 0.48f, h * 0.25f), Size(w * 0.45f, h * 0.05f))
    drawOval(Color(0xFF424563).copy(alpha = 0.50f), Offset(w * 0.65f, h * 0.22f), Size(w * 0.35f, h * 0.04f))

    // Ocean wave highlights
    for (i in 0..8) {
        val y = h * (0.74f + i * 0.022f)
        drawLine(
            color = Color(0xFFFFF3B0).copy(alpha = 0.55f - i * 0.04f),
            start = Offset(w * (0.05f + (i % 3) * 0.08f), y),
            end = Offset(w * (0.95f - (i % 2) * 0.1f), y),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
    }
    // Sand foreground
    drawRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF7B5D32), Color(0xFF4A381D))),
        topLeft = Offset(0f, h * 0.90f),
        size = Size(w, h * 0.10f)
    )
}
