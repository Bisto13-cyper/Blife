package com.blife_os.bisto.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Clouds
import com.blife_os.bisto.core.DebtLedger
import com.blife_os.bisto.core.Looks
import com.blife_os.bisto.data.entity.PersonEntity
import com.blife_os.bisto.data.entity.PersonTagRow
import com.blife_os.bisto.ui.theme.LocalLook

/**
 * One person in the book: their picture with a cloud coming out of it, their name, the tags that
 * say what they are to him, what is owed between them, and their age beside the picture.
 *
 * His own card is the strip at the top of the home screen and stays exactly as it is.
 */
@Composable
fun PersonCard(
    person: PersonEntity,
    tags: List<PersonTagRow>,
    owedToMeMinor: Long = 0L,
    iOweMinor: Long = 0L,
    currency: String = "EGP",
    age: Int? = null,
    onClick: () -> Unit
) {
    val look = LocalLook.current
    val corner = Looks.cornerDp(look).dp
    val clouds = Clouds.parse(person.clouds)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (clouds.isNotEmpty()) {
                EmojiClouds(
                    clouds = clouds,
                    bubbleSize = 26,
                    modifier = Modifier.widthIn(max = 120.dp)
                )
            }
            Avatar(name = person.name, photo = person.photoUri, size = 54)
            if (age != null) {
                Spacer(Modifier.size(3.dp))
                Text(
                    text = stringResource(R.string.age_compact, age),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = person.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (person.nickname.isNotBlank()) {
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = person.nickname,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            val small = buildList {
                tags.forEach { add(it.name) }
                if (owedToMeMinor > 0) add(stringResource(R.string.debt_they_owe_me) + " " + DebtLedger.format(owedToMeMinor, currency))
                if (iOweMinor > 0) add(stringResource(R.string.debt_i_owe_them) + " " + DebtLedger.format(iOweMinor, currency))
            }
            if (small.isNotEmpty()) {
                Spacer(Modifier.size(3.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    tags.take(3).forEach { tag ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Dot(color = tagColour(tag.colour), size = 5)
                                Spacer(Modifier.size(4.dp))
                                Text(
                                    text = tag.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (owedToMeMinor > 0 || iOweMinor > 0) {
                    Spacer(Modifier.size(2.dp))
                    Text(
                        text = buildList {
                            if (owedToMeMinor > 0) add(stringResource(R.string.debt_they_owe_me) + " " + DebtLedger.format(owedToMeMinor, currency))
                            if (iOweMinor > 0) add(stringResource(R.string.debt_i_owe_them) + " " + DebtLedger.format(iOweMinor, currency))
                        }.joinToString("  ·  "),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (iOweMinor > owedToMeMinor) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (person.description.isNotBlank()) {
                Spacer(Modifier.size(2.dp))
                Text(
                    text = person.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** A tag's stored colour as something Compose can paint, falling back to the theme's accent. */
@Composable
fun tagColour(hex: String): Color =
    Looks.argb(hex)?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
