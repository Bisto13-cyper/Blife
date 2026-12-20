package com.blife_os.bisto.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.data.prefs.Preferences
import com.blife_os.bisto.ui.components.UriImage
import com.blife_os.bisto.ui.ideas.IdeasTabScreen
import com.blife_os.bisto.ui.notes.NotesTabScreen
import com.blife_os.bisto.ui.projects.ProjectsScreen
import com.blife_os.bisto.ui.sheets.SheetsScreen
import com.blife_os.bisto.ui.today.TodayScreen

/** The five rooms of the app. Everything else stays reachable from the list on the first one. */
enum class HomeTab { TASKS, IDEAS, SHEETS, NOTES, WORKS }

@Composable
fun HomeScreen(
    onAddTask: () -> Unit,
    onOpenTask: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenIdea: (Long) -> Unit,
    onOpenSheet: (Long) -> Unit,
    onOpenNote: (Long) -> Unit,
    onOpenProject: (Long) -> Unit
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = HomeTab.entries

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEachIndexed { index, entry ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(iconFor(entry), contentDescription = null) },
                        label = {
                            Text(
                                text = stringResource(labelFor(entry)),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { padding ->
        // The outer scaffold owns the status bar and the tab bar, so the screens inside must not
        // pad for those insets a second time.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
        ) {
            ProfileStrip()
            Box(modifier = Modifier.weight(1f)) {
                when (tabs[tab]) {
                    HomeTab.TASKS -> TodayScreen(
                        onAddTask = onAddTask,
                        onOpenTask = onOpenTask,
                        onOpenSearch = onOpenSearch,
                        onOpenBlocks = onOpenMore,
                        onOpenReview = onOpenReview,
                        onOpenSettings = onOpenSettings
                    )
                    HomeTab.IDEAS -> IdeasTabScreen(onOpenIdea = onOpenIdea)
                    HomeTab.SHEETS -> SheetsScreen(onOpenSheet = onOpenSheet)
                    HomeTab.NOTES -> NotesTabScreen(onOpenNote = onOpenNote)
                    HomeTab.WORKS -> ProjectsScreen(onBack = null, onOpenProject = onOpenProject)
                }
            }
        }
    }
}

private fun iconFor(tab: HomeTab) = when (tab) {
    HomeTab.TASKS -> Icons.Filled.CheckCircle
    HomeTab.IDEAS -> Icons.Filled.Star
    HomeTab.SHEETS -> Icons.Filled.List
    HomeTab.NOTES -> Icons.Filled.Edit
    HomeTab.WORKS -> Icons.Filled.Person
}

private fun labelFor(tab: HomeTab) = when (tab) {
    HomeTab.TASKS -> R.string.nav_tasks
    HomeTab.IDEAS -> R.string.nav_ideas
    HomeTab.SHEETS -> R.string.nav_sheets
    HomeTab.NOTES -> R.string.nav_notes
    HomeTab.WORKS -> R.string.nav_works
}

/**
 * The corner of the home screen: his picture in a circle on the left, the emoji and one line
 * beside it. Tapping it opens the editor; nothing here is shared with anyone.
 */
@Composable
private fun ProfileStrip() {
    val context = LocalContext.current
    val preferences = (context.applicationContext as BlifeApplication).preferences
    val profile by preferences.profile.collectAsStateWithLifecycle()
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { open = true }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            if (profile.avatarUri != null) {
                UriImage(
                    uri = profile.avatarUri,
                    contentDescription = stringResource(R.string.profile_photo),
                    modifier = Modifier.size(46.dp).clip(CircleShape)
                )
            } else {
                Text(text = profile.emoji, style = MaterialTheme.typography.titleMedium)
            }
        }
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = profile.emoji, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.size(6.dp))
                Text(
                    text = profile.name.ifBlank { stringResource(R.string.profile_default_name) },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (profile.tagline.isNotBlank()) {
                Text(
                    text = profile.tagline,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (open) {
        ProfileDialog(
            profile = profile,
            onDismiss = { open = false },
            onSave = { updated ->
                preferences.updateProfile(updated)
                open = false
            }
        )
    }
}
