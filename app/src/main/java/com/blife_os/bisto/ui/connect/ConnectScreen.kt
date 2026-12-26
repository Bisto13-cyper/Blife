package com.blife_os.bisto.ui.connect

import android.bluetooth.BluetoothDevice
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.connect.BluetoothPermissions
import com.blife_os.bisto.connect.BluetoothTransport
import com.blife_os.bisto.connect.TransferEngineHolder
import com.blife_os.bisto.connect.TransferFeatures
import com.blife_os.bisto.core.CategoryOutcome
import com.blife_os.bisto.core.ConflictPolicy
import com.blife_os.bisto.core.ImportOutcome
import com.blife_os.bisto.core.SessionStage
import com.blife_os.bisto.core.TransferCatalog
import com.blife_os.bisto.core.TransferCheck
import com.blife_os.bisto.core.TransferPackage
import com.blife_os.bisto.core.TransferSession
import com.blife_os.bisto.core.TransferWire
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.ui.components.BlifeTopBar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Connect with Blife Users (spec 9).
 *
 * Bluetooth Classic carries everything; there is no QR in this version, so a session starts either
 * by waiting for the other phone or by picking a phone this one already knows and reading out the
 * six-digit code. Both sides approve before anything moves, both sides choose what they send and
 * what they accept, and the session is over on Disconnect or when the work finishes.
 */
@Composable
fun ConnectScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val db = remember { BlifeDatabase.get(context) }
    val transport = remember { BluetoothTransport(context) }
    val scope = remember { CoroutineScope(Dispatchers.Main) }
    val code = remember { TransferWire.newCode { (0..9).random() } }

    var role by remember { mutableStateOf<TransferWire.Role?>(null) }
    var session by remember { mutableStateOf<TransferSession?>(null) }
    var status by remember { mutableStateOf("") }
    var peerCode by remember { mutableStateOf("") }
    var hostCodeInput by remember { mutableStateOf("") }
    var permissionGranted by remember { mutableStateOf(BluetoothPermissions.granted(context)) }
    var paired by remember { mutableStateOf<List<BluetoothDevice>>(emptyList()) }
    var sendSelection by remember { mutableStateOf(emptySet<String>()) }
    var acceptSelection by remember { mutableStateOf(emptySet<String>()) }
    var estimate by remember { mutableStateOf<Map<String, com.blife_os.bisto.core.TransferEstimate>>(emptyMap()) }
    var showDevicePicker by remember { mutableStateOf(false) }

    val permissionRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted -> permissionGranted = granted.values.all { it } }

    LaunchedEffect(Unit) {
        TransferFeatures(context, db).registerAll()
        if (BluetoothPermissions.required().isNotEmpty() && !permissionGranted) {
            runCatching { permissionRequest.launch(BluetoothPermissions.required()) }
        }
        paired = transport.paired()
    }

    // The session is temporary: leaving the page ends it, whatever stage it reached.
    DisposableEffect(Unit) {
        onDispose {
            session?.end()
            transport.close()
        }
    }

    fun handleFrame(frame: ByteArray) {
        val message = TransferWire.decode(frame) ?: return
        when (message) {
            is TransferWire.Message.Hello -> {
                peerCode = message.code
                val current = session
                if (current == null) {
                    session = TransferSession(message.name.ifBlank { "Blife" }, message.code)
                    // The other side's code must be the one on this screen, or nothing continues.
                    if (message.code == code || role == TransferWire.Role.GUEST) {
                        status = context.getString(R.string.connect_peer_found, message.name.ifBlank { "Blife" })
                    } else {
                        status = context.getString(R.string.connect_code_mismatch)
                    }
                }
            }
            is TransferWire.Message.Approve -> session?.approveOtherSide()
            is TransferWire.Message.Choices -> session?.choose(message.send, message.accept)
            is TransferWire.Message.Ready -> Unit
            is TransferWire.Message.Package -> {
                val pkg = TransferPackage(
                    message.categoryId, message.schemaVersion, message.bytes, message.checksum, 0
                )
                val categoryId = message.categoryId
                scope.launch {
                    val check = withContext(Dispatchers.IO) { TransferEngineHolder.engine().verify(pkg) }
                    if (check is TransferCheck.Refused) {
                        session?.update(categoryId, CategoryOutcome.Status.FAILED, message = check.reason)
                    } else {
                        session?.update(categoryId, CategoryOutcome.Status.RUNNING)
                        val outcome = withContext(Dispatchers.IO) {
                            TransferEngineHolder.engine().import(pkg, ConflictPolicy.IMPORT_AS_COPY)
                        }
                        when (outcome) {
                            is ImportOutcome.Imported -> {
                                session?.update(categoryId, CategoryOutcome.Status.DONE, items = outcome.items)
                                transport.send(TransferWire.Message.Result(categoryId, true, ""))
                            }
                            is ImportOutcome.Failed -> {
                                session?.update(categoryId, CategoryOutcome.Status.FAILED, message = outcome.reason)
                                transport.send(TransferWire.Message.Result(categoryId, false, outcome.reason))
                            }
                        }
                    }
                }
            }
            is TransferWire.Message.Result ->
                session?.update(
                    message.categoryId,
                    if (message.ok) CategoryOutcome.Status.DONE else CategoryOutcome.Status.FAILED,
                    message = message.message
                )
            is TransferWire.Message.Done -> session?.end()
            is TransferWire.Message.Bye -> {
                session?.end()
                status = context.getString(R.string.connect_peer_left)
            }
        }
    }

    fun startTransfer() {
        val current = session ?: return
        if (!current.begin()) return
        val agreed = current.agreed
        val categories = agreed.mapNotNull { TransferCatalog.categoryOf(it)?.id }.distinct()
        scope.launch {
            categories.forEach { categoryId ->
                val feature = TransferEngineHolder.engine().feature(categoryId) ?: return@forEach
                current.update(categoryId, CategoryOutcome.Status.RUNNING)
                val built = withContext(Dispatchers.IO) {
                    runCatching { feature.build(agreed) }
                }
                val pkg = built.getOrNull()
                if (pkg == null) {
                    current.update(categoryId, CategoryOutcome.Status.FAILED, message = "could not be prepared")
                } else {
                    val sent = transport.send(
                        TransferWire.Message.Package(categoryId, pkg.schemaVersion, pkg.checksum, pkg.bytes)
                    )
                    if (!sent) current.update(categoryId, CategoryOutcome.Status.FAILED, message = "the link dropped")
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.connect_title),
                subtitle = session?.peerName,
                onBack = { session?.end(); transport.close(); onBack() }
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
            if (!transport.supported()) {
                Text(stringResource(R.string.connect_no_bluetooth), color = MaterialTheme.colorScheme.error)
                return@Column
            }
            if (BluetoothPermissions.required().isNotEmpty() && !permissionGranted) {
                Text(stringResource(R.string.connect_need_permission))
                Spacer(Modifier.size(8.dp))
                Button(onClick = { runCatching { permissionRequest.launch(BluetoothPermissions.required()) } }) {
                    Text(stringResource(R.string.connect_grant))
                }
                return@Column
            }
            if (!transport.enabled()) {
                Text(stringResource(R.string.connect_bluetooth_off))
                Spacer(Modifier.size(8.dp))
                Button(onClick = { transport.requestEnable() }) {
                    Text(stringResource(R.string.connect_bluetooth_on))
                }
                return@Column
            }

            Text(
                text = stringResource(R.string.connect_explain),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(10.dp))

            val current = session
            if (current == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        role = TransferWire.Role.HOST
                        val started = transport.host(
                            onFrame = { frame -> handleFrame(frame) },
                            onClosed = { reason -> if (reason != null) status = reason },
                            onListening = { status = context.getString(R.string.connect_waiting) }
                        )
                        status = if (started) context.getString(R.string.connect_waiting)
                        else context.getString(R.string.connect_cannot_start)
                    }) { Text(stringResource(R.string.connect_host)) }
                    OutlinedButton(onClick = {
                        role = TransferWire.Role.GUEST
                        paired = transport.paired()
                        showDevicePicker = true
                    }) { Text(stringResource(R.string.connect_join)) }
                }
                Spacer(Modifier.size(10.dp))
                if (role == TransferWire.Role.HOST) {
                    Text(stringResource(R.string.connect_your_code), style = MaterialTheme.typography.labelMedium)
                    Text(code, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = stringResource(R.string.connect_code_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (status.isNotBlank()) {
                    Spacer(Modifier.size(8.dp))
                    Text(status, style = MaterialTheme.typography.bodySmall)
                }
                if (role == TransferWire.Role.GUEST) {
                    Spacer(Modifier.size(10.dp))
                    OutlinedTextField(
                        value = hostCodeInput,
                        onValueChange = { hostCodeInput = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text(stringResource(R.string.connect_enter_code)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.size(12.dp))
                Text(
                    text = stringResource(R.string.connect_no_qr),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }

            // A session exists: peer, approvals, choices, preview, transfer, results.
            Text(
                text = stringResource(R.string.connect_peer, current.peerName),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.size(4.dp))
            when (current.stage) {
                SessionStage.IDENTIFIED, SessionStage.AWAITING_APPROVAL -> {
                    Text(stringResource(R.string.connect_approve_explain), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = {
                        current.approveOneSide()
                        transport.send(TransferWire.Message.Approve(code))
                    }) { Text(stringResource(R.string.connect_approve)) }
                }
                else -> Unit
            }

            if (current.stage == SessionStage.CHOOSING || current.stage == SessionStage.PREVIEW) {
                Spacer(Modifier.size(10.dp))
                Text(stringResource(R.string.connect_send_section), style = MaterialTheme.typography.labelMedium)
                ToggleList(
                    selection = sendSelection,
                    onChange = { sendSelection = it },
                    onChanged = {
                        current.choose(sendSelection, acceptSelection)
                        val picked = sendSelection
                        scope.launch {
                            estimate = withContext(Dispatchers.IO) { TransferEngineHolder.engine().estimate(picked) }
                        }
                    }
                )
                Spacer(Modifier.size(10.dp))
                Text(stringResource(R.string.connect_accept_section), style = MaterialTheme.typography.labelMedium)
                ToggleList(
                    selection = acceptSelection,
                    onChange = { acceptSelection = it },
                    onChanged = {
                        current.choose(sendSelection, acceptSelection)
                        val picked = sendSelection
                        scope.launch {
                            estimate = withContext(Dispatchers.IO) { TransferEngineHolder.engine().estimate(picked) }
                        }
                    }
                )
                if (estimate.isNotEmpty()) {
                    Spacer(Modifier.size(8.dp))
                    estimate.forEach { (categoryId, value) ->
                        Text(
                            text = stringResource(R.string.connect_estimate, categoryId, value.items),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.connect_agreed, current.agreed.size),
                    style = MaterialTheme.typography.labelSmall
                )
                Spacer(Modifier.size(8.dp))
                Button(
                    enabled = current.agreed.isNotEmpty(),
                    onClick = {
                        transport.send(TransferWire.Message.Choices(sendSelection, acceptSelection))
                        startTransfer()
                    }
                ) { Text(stringResource(R.string.connect_start)) }
            }

            if (current.outcomes.isNotEmpty()) {
                Spacer(Modifier.size(12.dp))
                Text(stringResource(R.string.connect_results), style = MaterialTheme.typography.labelMedium)
                current.outcomes.forEach { outcome ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = outcome.categoryId,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = when (outcome.status) {
                                CategoryOutcome.Status.DONE -> stringResource(R.string.connect_done, outcome.items)
                                CategoryOutcome.Status.FAILED -> stringResource(R.string.connect_failed)
                                CategoryOutcome.Status.RUNNING -> stringResource(R.string.connect_running)
                                CategoryOutcome.Status.SKIPPED -> stringResource(R.string.connect_skipped)
                                CategoryOutcome.Status.PENDING -> stringResource(R.string.connect_pending)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (outcome.status == CategoryOutcome.Status.FAILED) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (outcome.status == CategoryOutcome.Status.FAILED) {
                            TextButton(onClick = { current.retry(outcome.categoryId) }) {
                                Text(stringResource(R.string.connect_retry), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.size(16.dp))
            OutlinedButton(onClick = {
                transport.send(TransferWire.Message.Bye(code))
                current.end()
                transport.close()
                session = null
                status = context.getString(R.string.connect_ended)
            }) { Text(stringResource(R.string.connect_disconnect)) }
            Spacer(Modifier.size(24.dp))
        }
    }

    if (showDevicePicker) {
        val devices = paired
        AlertDialog(
            onDismissRequest = { showDevicePicker = false },
            title = { Text(stringResource(R.string.connect_pick_device)) },
            text = {
                LazyColumn {
                    if (devices.isEmpty()) {
                        item { Text(stringResource(R.string.connect_no_paired)) }
                    }
                    items(devices) { device ->
                        val name = transport.nameOf(device)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showDevicePicker = false
                                    transport.connectTo(
                                        device = device,
                                        onFrame = { frame -> handleFrame(frame) },
                                        onClosed = { reason -> if (reason != null) status = reason }
                                    )
                                    status = context.getString(R.string.connect_connecting, name)
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(name, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDevicePicker = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

/**
 * One nested section list: a section opens to show its children, closes to hide them, and its own
 * checkbox means all of them, none of them, or some (spec 9.5).
 */
@Composable
private fun ToggleList(
    selection: Set<String>,
    onChange: (Set<String>) -> Unit,
    onChanged: () -> Unit
) {
    var open by remember { mutableStateOf<Set<String>>(emptySet()) }
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { onChange(TransferCatalog.selectAll(selection)); onChanged() }) {
                Text(stringResource(R.string.connect_select_all), style = MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick = { onChange(TransferCatalog.deselectAll()); onChanged() }) {
                Text(stringResource(R.string.connect_deselect_all), style = MaterialTheme.typography.labelSmall)
            }
        }
        TransferCatalog.categories.forEach { category ->
            val state = TransferCatalog.state(selection, category)
            val enabled = TransferCatalog.supported.contains(category.id)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = state == TransferCatalog.Tri.ALL,
                    enabled = enabled,
                    onCheckedChange = { onChange(TransferCatalog.toggleCategory(selection, category)); onChanged() }
                )
                Text(
                    text = category.label + if (!enabled) " —" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                    color = if (enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (state == TransferCatalog.Tri.SOME) {
                    Text(stringResource(R.string.connect_partial), style = MaterialTheme.typography.labelSmall)
                }
                TextButton(
                    enabled = enabled,
                    onClick = {
                        open = if (category.id in open) open - category.id else open + category.id
                    }
                ) {
                    Text(if (category.id in open) "−" else "+", style = MaterialTheme.typography.labelLarge)
                }
            }
            if (category.id in open) {
                category.children.forEach { child ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = child.id in selection,
                            enabled = enabled && child.available,
                            onCheckedChange = {
                                onChange(TransferCatalog.toggleChild(selection, child.id)); onChanged()
                            }
                        )
                        Text(
                            text = child.label + if (child.sensitive) " •" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            HorizontalDivider()
        }
    }
}
