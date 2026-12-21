package com.blife_os.bisto.ui.pets

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.PetChoice
import com.blife_os.bisto.core.PetCorner

/**
 * The pet is a resident, not a sticker: it stands behind the edge of the page with half of itself
 * hidden, so it reads as something living in the app rather than something floating over it.
 *
 * It deliberately takes no taps at all. A pet that is only decoration can never be in the way of a
 * button, and "it must not stop me pressing things" wins over the squeak.
 */
@Composable
fun PetOverlay(
    pet: PetChoice,
    corner: PetCorner,
    modifier: Modifier = Modifier
) {
    if (pet == PetChoice.NONE) return
    val breath = rememberInfiniteTransition(label = "pet")
    // A slow lean, the way something leaning on a wall shifts its weight.
    val lean by breath.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(2600), repeatMode = RepeatMode.Reverse),
        label = "lean"
    )
    val alignment = when (corner) {
        PetCorner.BOTTOM_END -> Alignment.BottomEnd
        PetCorner.BOTTOM_START -> Alignment.BottomStart
        PetCorner.TOP_END -> Alignment.TopEnd
        PetCorner.TOP_START -> Alignment.TopStart
    }
    Box(modifier = modifier.fillMaxSize(), contentAlignment = alignment) {
        // A window the height of half the drawing, pressed against the edge of the page. The pet
        // is drawn inside it and the rest is clipped away, so half of it really is hidden behind
        // the edge instead of floating on top of the page.
        Box(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .size(width = 92.dp, height = 46.dp)
                .clipToBounds()
        ) {
            Image(
                painter = painterResource(
                    if (pet == PetChoice.DUCK) R.drawable.ic_pet_duck else R.drawable.ic_pet_bear
                ),
                contentDescription = null,
                modifier = Modifier
                    .size(92.dp)
                    .graphicsLayer {
                        rotationZ = lean * 2.5f
                        translationY = lean * 1.5f
                    }
            )
        }
    }
}
