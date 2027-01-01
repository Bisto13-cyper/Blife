package com.blife_os.bisto.ui.side

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.engines.sections.SectionDef
import com.blife_os.bisto.ui.shell.sectionIcon
import com.blife_os.bisto.ui.shell.sectionLabelRes

/**
 * The side bar, restored to its pre-G2 design (phone-feedback
 * item 1): it slides in smoothly from the physical right —
 * whatever the phone's direction is set to — over a fading
 * scrim, 292dp wide, with its title header and rounded rows,
 * respecting status/navigation insets. The G2 replacement had
 * opened abruptly from the left with no animation and no
 * insets, raised over the status bar.
 *
 * Contents come from the user's navigation config (registry
 * sections); hiding a section here never deletes or disables it.
 */
@Composable
fun SideBar(
    open: Boolean,
    entries: List<SectionDef>,
    selected: String,
    labelFor: (String, String) -> String,
    onClose: () -> Unit,
    onOpen: (String) -> Unit
) {
    val scrimInteraction = remember { MutableInteractionSource() }
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA000000))
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = onClose
                    )
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = slideInHorizontally(
                animationSpec = tween(280),
                initialOffsetX = { it }
            ),
            exit = slideOutHorizontally(
                animationSpec = tween(220),
                targetOffsetX = { it }
            ),
            // Absolute, not CenterEnd: CenterEnd flips to the
            // physical left in RTL (Arabic), while the slide
            // offsets are physical — the panel popped in over the
            // middle and slid left, the exact "sudden left
            // opening" of item 1. Physical right in both
            // directions, as the restored design intends.
            modifier = Modifier.align(AbsoluteAlignment.CenterRight)
        ) {
            Column(
                modifier = Modifier
                    .width(292.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 20.dp)
            ) {
                Text(
                    text = stringResource(R.string.side_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.size(8.dp))
                entries.forEach { def ->
                    val isSelected = selected == def.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    Color.Transparent
                                }
                            )
                            .clickable { onOpen(def.id) }
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Icon(
                            imageVector = sectionIcon(def),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.size(14.dp))
                        Text(
                            text = labelFor(
                                def.id,
                                stringResource(sectionLabelRes(def))
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
