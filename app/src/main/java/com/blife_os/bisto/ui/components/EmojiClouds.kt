package com.blife_os.bisto.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blife_os.bisto.core.Clouds
import com.blife_os.bisto.core.Looks
import com.blife_os.bisto.ui.theme.LocalLook

/**
 * The clouds above a picture: emoji in small thought bubbles that sit as if they are drifting out
 * of the face. Tapping one takes it away when the screen is editable; the bubble with a plus adds
 * another, and it disappears once there are as many as fit.
 */
@Composable
fun EmojiClouds(
    clouds: List<String>,
    modifier: Modifier = Modifier,
    editable: Boolean = false,
    onRemove: (Int) -> Unit = {},
    onAdd: () -> Unit = {},
    bubbleSize: Int = 34
) {
    val look = LocalLook.current
    val motion = Looks.motionScale(look)
    val room = editable && !Clouds.isFull(clouds.joinToString(","))
    val spots = Clouds.layout(clouds.size + if (room) 1 else 0)
    if (spots.isEmpty()) return
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val appear by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = (240 * motion).toInt().coerceAtLeast(1)),
        label = "clouds"
    )

    BoxWithConstraints(modifier = modifier.fillMaxWidth().height((bubbleSize + 20).dp)) {
        val width = maxWidth
        val size = bubbleSize.dp
        clouds.forEachIndexed { index, emoji ->
            val spot = spots.getOrNull(index) ?: return@forEachIndexed
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = width * spot.x - size / 2, y = (spot.y * 40).dp)
                    .size(size)
                    .scale(spot.scale * appear)
                    .alpha(appear)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(percent = 50))
                    .clickable(enabled = editable) { onRemove(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(text = emoji, fontSize = (bubbleSize * 0.5f).sp, textAlign = TextAlign.Center)
            }
        }
        if (room) {
            val spot = spots.getOrNull(clouds.size) ?: return@BoxWithConstraints
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = width * spot.x - size / 2, y = (spot.y * 40).dp)
                    .size(size)
                    .scale(spot.scale * appear)
                    .alpha(appear)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(percent = 50))
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "+", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
