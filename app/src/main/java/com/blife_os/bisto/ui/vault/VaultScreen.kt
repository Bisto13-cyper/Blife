package com.blife_os.bisto.ui.vault

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.vault.PasswordGenerator
import com.blife_os.bisto.core.vault.PasswordOptions
import com.blife_os.bisto.core.vault.VaultPayload
import com.blife_os.bisto.data.entity.VaultEntryEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import kotlinx.coroutines.delay

@Composable
fun VaultScreen(
    onBack: () -> Unit,
    viewModel: VaultViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val unlocked by viewModel.unlocked.collectAsStateWithLifecycle()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val category by viewModel.category.collectAsStateWithLifecycle()
    val revealed by viewModel.revealed.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var editing by remember { mutableStateOf<VaultEntryEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<ByteArray?>(null) }

    // Screenshots and the recents thumbnail are blocked while this screen is on top.
    val view = LocalView.current
    DisposableEffect(view) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    // Leaving the app locks the vault, and an idle vault closes itself after three minutes.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.lock()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(unlocked) {
        while (unlocked) {
            delay(15_000)
            viewModel.tick()
        }
    }

    LaunchedEffect(error) {
        val resId = error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(context.getString(resId))
        viewModel.consumeError()
    }
    LaunchedEffect(message) {
        val resId = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(context.getString(resId))
        viewModel.consumeMessage()
    }

    val saveFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val bytes = pendingExport
        if (uri != null && bytes != null) {
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
        }
        pendingExport = null
    }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.vault_title),
                subtitle = stringResource(R.string.vault_subtitle),
                onBack = onBack,
                extraActions = {
                    if (unlocked) {
                        IconButton(onClick = { exporting = true }) {
                            Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.vault_export))
                        }
                        IconButton(onClick = { viewModel.lock() }) {
                            Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.vault_lock))
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (unlocked) {
                ExtendedFloatingActionButton(
                    onClick = { creating = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.vault_add)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent
    ) { padding ->
        if (!unlocked) {
            LockedState(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                onUnlock = {
                    if (activity == null || !VaultUnlock.canAuthenticate(activity)) {
                        viewModel.lock()
                    } else {
                        VaultUnlock.authenticate(
                            activity = activity,
                            title = context.getString(R.string.vault_unlock_title),
                            subtitle = context.getString(R.string.vault_unlock_subtitle),
                            onSuccess = { viewModel.unlock() },
                            onFailure = { viewModel.lock() }
                        )
                    }
                }
            )
            return@Scaffold
        }

        val filtered = entries.filter { entry ->
            (category == null || entry.category == category) &&
                (query.isBlank() || entry.title.contains(query, true) ||
                    entry.username.contains(query, true) || entry.url.contains(query, true))
        }
        val categories = entries.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()

        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.vault_search_hint)) },
                singleLine = true
            )
            if (categories.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = category == null,
                        onClick = { viewModel.setCategory(null) },
                        label = { Text(stringResource(R.string.vault_all)) }
                    )
                    categories.forEach { name ->
                        FilterChip(
                            selected = category == name,
                            onClick = { viewModel.setCategory(name) },
                            label = { Text(name) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.vault_empty_title),
                    body = stringResource(R.string.vault_empty_body)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
                ) {
                    items(items = filtered, key = { it.id }) { entry ->
                        EntryRow(
                            entry = entry,
                            revealed = revealed.contains(entry.id),
                            onCopy = { viewModel.copyPassword(entry) },
                            onReveal = { viewModel.toggleReveal(entry) },
                            onEdit = { editing = entry },
                            onDelete = { viewModel.delete(entry) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        val entry = editing
        VaultEntryDialog(
            initial = if (entry == null) null else entry,
            onDismiss = { creating = false; editing = null },
            onLoad = { callback ->
                if (entry != null) viewModel.payload(entry) { callback(it) }
            },
            onSave = { payload ->
                viewModel.save(entry?.id ?: 0L, payload) {
                    creating = false
                    editing = null
                }
            }
        )
    }

    if (exporting) {
        ExportDialog(
            onDismiss = { exporting = false },
            onConfirm = { passphrase ->
                viewModel.export(passphrase) { bytes ->
                    pendingExport = bytes
                    saveFile.launch("blife-vault-export.bin")
                }
                exporting = false
            }
        )
    }
}

@Composable
private fun LockedState(modifier: Modifier, onUnlock: () -> Unit) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start
    ) {
        Text(text = stringResource(R.string.vault_locked_title), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.size(8.dp))
        Text(
            text = stringResource(R.string.vault_locked_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.size(20.dp))
        Button(onClick = onUnlock) { Text(stringResource(R.string.vault_unlock)) }
        Spacer(Modifier.size(24.dp))
        Text(
            text = stringResource(R.string.vault_threat_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EntryRow(
    entry: VaultEntryEntity,
    revealed: Boolean,
    onCopy: () -> Unit,
    onReveal: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).clickable(onClick = onEdit)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = listOfNotNull(
                entry.username.takeIf { it.isNotBlank() },
                entry.category.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        TextButton(onClick = onReveal) {
            Text(stringResource(if (revealed) R.string.vault_hide else R.string.vault_reveal))
        }
        TextButton(onClick = onCopy) { Text(stringResource(R.string.vault_copy)) }
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = stringResource(R.string.vault_delete),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun VaultEntryDialog(
    initial: VaultEntryEntity?,
    onDismiss: () -> Unit,
    onLoad: ((VaultPayload) -> Unit) -> Unit,
    onSave: (VaultPayload) -> Unit
) {
    var payload by remember { mutableStateOf(VaultPayload(title = "")) }
    var loaded by remember { mutableStateOf(initial == null) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(initial) {
        if (initial != null) {
            onLoad { decrypted ->
                payload = decrypted
                loaded = true
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (initial == null) R.string.vault_new_title else R.string.vault_edit_title))
        },
        text = {
            Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = payload.title,
                    onValueChange = { payload = payload.copy(title = it) },
                    label = { Text(stringResource(R.string.vault_field_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = payload.username,
                    onValueChange = { payload = payload.copy(username = it) },
                    label = { Text(stringResource(R.string.vault_field_username)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = payload.password,
                    onValueChange = { payload = payload.copy(password = it) },
                    label = { Text(stringResource(R.string.vault_field_password)) },
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        TextButton(onClick = { visible = !visible }) {
                            Text(stringResource(if (visible) R.string.vault_hide else R.string.vault_reveal))
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = {
                        payload = payload.copy(password = PasswordGenerator.generate(PasswordOptions()))
                    }) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(stringResource(R.string.vault_generate))
                    }
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = stringResource(
                            R.string.vault_entropy,
                            PasswordGenerator.entropyBits(PasswordOptions())
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = payload.url,
                    onValueChange = { payload = payload.copy(url = it) },
                    label = { Text(stringResource(R.string.vault_field_url)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = payload.category,
                    onValueChange = { payload = payload.copy(category = it) },
                    label = { Text(stringResource(R.string.vault_field_category)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = payload.notes,
                    onValueChange = { payload = payload.copy(notes = it) },
                    label = { Text(stringResource(R.string.vault_field_notes)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(payload) }, enabled = loaded) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun ExportDialog(onDismiss: () -> Unit, onConfirm: (CharArray) -> Unit) {
    var passphrase by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.vault_export_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.vault_export_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(12.dp))
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text(stringResource(R.string.vault_export_passphrase)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(passphrase.toCharArray()) }) {
                Text(stringResource(R.string.vault_export_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

private fun Context.findFragmentActivity(): FragmentActivity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is FragmentActivity) return current
        current = current.baseContext
    }
    return null
}
