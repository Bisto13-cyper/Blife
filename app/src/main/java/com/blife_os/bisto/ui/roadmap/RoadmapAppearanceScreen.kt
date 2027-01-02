package com.blife_os.bisto.ui.roadmap

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.data.entity.RoadmapEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsLabelledContent
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsSection
import com.blife_os.bisto.ui.components.UriImage
import com.blife_os.bisto.ui.components.rememberImagePicker
import com.blife_os.bisto.ui.notes.NoteImages

/** The colours offered for the two backgrounds. Neutral ones first, so a roadmap can stay calm. */
private val ROADMAP_COLORS: List<Long> = listOf(
    0xFFF7F7FA, 0xFFFFFFFF, 0xFFEDEFF5, 0xFFE3E8F0, 0xFFDCE7FF, 0xFFE6F2E8,
    0xFFFFF3DC, 0xFFFBE4E4, 0xFF1E2230, 0xFF14161C, 0xFF243044, 0xFF2E3A2F,
    0xFF7AA2FF, 0xFF9C7BFF, 0xFF3DBF8F, 0xFFE0A23C
)

/**
 * The roadmap's own appearance: the colour around the map, the colour of the area its steps sit
 * on, and a picture for that inner area only.
 *
 * These settings belong to the roadmap. They are not the Blife theme, they do not follow it, and
 * changing one never changes the other. The picture is the inner background's alone; the outer
 * background stays the colour he chose.
 */
@Composable
fun RoadmapAppearanceScreen(
    roadmap: RoadmapEntity,
    onSave: (RoadmapEntity) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var outer by remember(roadmap.id) { mutableStateOf(roadmap.outerColor) }
    var inner by remember(roadmap.id) { mutableStateOf(roadmap.innerColor) }
    var image by remember(roadmap.id) { mutableStateOf(roadmap.innerImage) }
    val pick = rememberImagePicker { uri ->
        val stored = NoteImages.copyInto(context, Uri.parse(uri))
        if (stored != null) image = stored
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.roadmap_appearance),
                subtitle = roadmap.name,
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // A small picture of what the two choices do, so the difference is visible, not read.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(outer?.let { Color(it) } ?: MaterialTheme.colorScheme.background)
                    .padding(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(inner?.let { Color(it) } ?: MaterialTheme.colorScheme.surface)
                ) {
                    if (image.isNotBlank()) {
                        val file = NoteImages.resolve(context, image)
                        if (file != null) {
                            UriImage(
                                uri = Uri.fromFile(file).toString(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.roadmap_appearance_preview),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            SettingsSection(title = stringResource(R.string.roadmap_appearance)) {
            SettingsLabelledContent(title = stringResource(R.string.roadmap_outer_background)) {
                ColorRow(selected = outer, onPick = { outer = it })
            }
            SettingsDivider()
            SettingsLabelledContent(title = stringResource(R.string.roadmap_inner_background)) {
                ColorRow(selected = inner, onPick = { inner = it })
            }
            SettingsDivider()
            SettingsLabelledContent(title = stringResource(R.string.roadmap_inner_image)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { pick() }) {
                    Text(
                        stringResource(
                            if (image.isBlank()) R.string.roadmap_inner_image_pick
                            else R.string.roadmap_inner_image_change
                        )
                    )
                }
                if (image.isNotBlank()) {
                    TextButton(onClick = { image = "" }) {
                        Text(stringResource(R.string.roadmap_inner_image_remove))
                    }
                }
            }
            SettingsNote(stringResource(R.string.roadmap_inner_image_hint))
            }
            }

            Spacer(Modifier.size(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    onSave(
                        roadmap.copy(
                            outerColor = outer,
                            innerColor = inner,
                            innerImage = image,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    onBack()
                }) { Text(stringResource(R.string.common_save)) }
                TextButton(onClick = onBack) { Text(stringResource(R.string.common_cancel)) }
            }
            Text(
                text = stringResource(R.string.roadmap_appearance_independent),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(28.dp))
        }
    }
}


@Composable
private fun ColorRow(selected: Long?, onPick: (Long?) -> Unit) {
    var picking by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ROADMAP_COLORS.forEach { value ->
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(value))
                        .border(
                            width = if (selected == value) 2.dp else 1.dp,
                            color = if (selected == value) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape
                        )
                        .clickable { onPick(value) }
                )
            }
        }
        // Shared picker (§3): swatches are shortcuts, not the only choice.
        TextButton(onClick = { picking = true }) {
            Text(stringResource(R.string.color_custom))
        }
        if (picking) {
            com.blife_os.bisto.ui.components.BlifeColorPickerDialog(
                title = stringResource(R.string.color_custom),
                initial = selected?.let {
                    com.blife_os.bisto.core.BlifeColor.hex(it)
                },
                allowClear = true,
                onDismiss = { picking = false },
                onDone = { chosen ->
                    picking = false
                    onPick(
                        chosen?.let {
                            com.blife_os.bisto.core.BlifeColor.argb(it)
                        }
                    )
                }
            )
        }
        TextButton(onClick = { onPick(null) }) {
            Text(
                text = stringResource(
                    if (selected == null) R.string.roadmap_background_app_default_on
                    else R.string.roadmap_background_app_default
                ),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
