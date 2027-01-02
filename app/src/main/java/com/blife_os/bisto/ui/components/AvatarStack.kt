package com.blife_os.bisto.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The little overlapping circles that stand for the people on a project. Three at most, then a
 * "..." circle, which is what he asked for.
 */
@Composable
fun AvatarStack(
    names: List<String>,
    photos: List<String?>,
    modifier: Modifier = Modifier,
    size: Int = 26,
    max: Int = 3
) {
    val shown = names.size.coerceAtMost(max)
    val step = (size * 0.62f).dp
    val circles = shown + if (names.size > max) 1 else 0
    val totalWidth = if (circles <= 0) size.dp else step * (circles - 1) + size.dp
    Box(modifier = modifier.width(totalWidth).height(size.dp)) {
        for (index in 0 until shown) {
            Avatar(
                name = names[index],
                photo = photos.getOrNull(index),
                size = size,
                modifier = Modifier.offset(x = step * index)
            )
        }
        if (names.size > max) {
            Box(
                modifier = Modifier
                    .offset(x = step * shown)
                    .size(size.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "…",
                    fontSize = (size * 0.4f).sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun Avatar(
    name: String,
    photo: String?,
    size: Int,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (photo != null) {
            UriImage(
                uri = photo,
                contentDescription = null,
                modifier = Modifier.size(size.dp).clip(CircleShape)
            )
        } else {
            Text(
                text = name.take(1).uppercase(),
                fontSize = (size * 0.42f).sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
