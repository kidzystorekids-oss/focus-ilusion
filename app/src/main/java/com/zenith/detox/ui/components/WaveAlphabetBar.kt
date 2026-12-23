package com.zenith.detox.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

@Composable
fun WaveAlphabetBar(
    letters: List<Char>,
    onLetterSelected: (Char) -> Unit,
    onDoubleTapSleep: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (letters.isEmpty()) return
    var activeIndex by remember { mutableIntStateOf(-1) }
    var barHeightPx by remember { mutableStateOf(1) }

    fun indexForY(y: Float): Int {
        val ratio = (y / barHeightPx.toFloat()).coerceIn(0f, 0.999f)
        return (ratio * letters.size).toInt().coerceIn(0, letters.lastIndex)
    }

    Box(
        modifier = modifier
            .width(42.dp)
            .fillMaxHeight()
            .onSizeChanged { barHeightPx = it.height.coerceAtLeast(1) }
            .pointerInput(letters) {
                detectTapGestures(
                    onDoubleTap = { onDoubleTapSleep() },
                    onTap = { offset ->
                        val idx = indexForY(offset.y)
                        onLetterSelected(letters[idx])
                    }
                )
            }
            .pointerInput(letters) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val idx = indexForY(offset.x * 0f + offset.y)
                        activeIndex = idx
                        onLetterSelected(letters[idx])
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val idx = indexForY(change.position.y)
                        if (idx != activeIndex) {
                            activeIndex = idx
                            onLetterSelected(letters[idx])
                        }
                    },
                    onDragEnd = { activeIndex = -1 },
                    onDragCancel = { activeIndex = -1 }
                )
            },
        contentAlignment = Alignment.CenterEnd
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(vertical = 8.dp, horizontal = 6.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.End
        ) {
            letters.forEachIndexed { idx, ch ->
                val dist = if (activeIndex >= 0) abs(idx - activeIndex) else 99
                val targetOffset = when (dist) {
                    0 -> (-26).dp
                    1 -> (-16).dp
                    2 -> (-8).dp
                    else -> 0.dp
                }
                val targetScale = when (dist) {
                    0 -> 1.65f
                    1 -> 1.25f
                    else -> 1f
                }
                val xOffset by animateDpAsState(targetValue = targetOffset, animationSpec = spring(), label = "waveX")
                val scale by animateFloatAsState(targetValue = targetScale, animationSpec = spring(), label = "waveS")

                Text(
                    text = ch.toString(),
                    fontSize = 11.sp,
                    fontWeight = if (dist == 0) FontWeight.Bold else FontWeight.Medium,
                    color = if (dist == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .offset(x = xOffset)
                        .scale(scale)
                )
            }
        }
    }
}
