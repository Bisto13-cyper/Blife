package com.blife_os.bisto.ui.vault

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.vault.VaultPayload
import com.blife_os.bisto.data.entity.VaultEntryEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VaultViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).vaultRepository

    val entries: StateFlow<List<VaultEntryEntity>> = repository.observeEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _category = MutableStateFlow<String?>(null)
    val category: StateFlow<String?> = _category.asStateFlow()

    private val _revealed = MutableStateFlow<Set<Long>>(emptySet())
    val revealed: StateFlow<Set<Long>> = _revealed.asStateFlow()

    private val _error = MutableStateFlow<Int?>(null)
    val error: StateFlow<Int?> = _error.asStateFlow()

    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message.asStateFlow()

    private var lastActive = System.currentTimeMillis()

    fun unlock() {
        _unlocked.value = true
        _error.value = null
        touch()
    }

    fun lock() {
        _unlocked.value = false
        _revealed.value = emptySet()
    }

    fun touch() {
        lastActive = System.currentTimeMillis()
    }

    /** Called on a timer and on every interaction: after three idle minutes the vault closes itself. */
    fun tick() {
        if (!_unlocked.value) return
        if (System.currentTimeMillis() - lastActive > AUTO_LOCK_MILLIS) lock()
    }

    fun setQuery(value: String) {
        _query.value = value
        touch()
    }

    fun setCategory(value: String?) {
        _category.value = value
        touch()
    }

    fun toggleReveal(entry: VaultEntryEntity) {
        touch()
        _revealed.value = if (_revealed.value.contains(entry.id)) {
            _revealed.value - entry.id
        } else {
            _revealed.value + entry.id
        }
    }

    fun payload(entry: VaultEntryEntity, onReady: (VaultPayload) -> Unit) {
        viewModelScope.launch {
            try {
                onReady(repository.open(entry))
            } catch (failure: Exception) {
                _error.value = R.string.vault_error_open
            }
        }
    }

    fun save(id: Long, payload: VaultPayload, onSaved: () -> Unit) {
        if (payload.title.isBlank()) {
            _error.value = R.string.vault_error_title
            return
        }
        viewModelScope.launch {
            try {
                repository.save(id, payload)
                _message.value = R.string.vault_saved
                onSaved()
            } catch (failure: Exception) {
                _error.value = R.string.vault_error_save
            }
        }
    }

    fun delete(entry: VaultEntryEntity) {
        viewModelScope.launch {
            repository.delete(entry)
            _message.value = R.string.vault_deleted
        }
    }

    fun copyPassword(entry: VaultEntryEntity) {
        touch()
        val context = getApplication<Application>()
        viewModelScope.launch {
            try {
                val payload = repository.open(entry)
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Blife", payload.password))
                _message.value = R.string.vault_copied
                // Android 13+ shows its own clipboard confirmation; the clear still applies.
                delay(CLIPBOARD_CLEAR_MILLIS)
                val current = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
                if (current == payload.password) {
                    clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
                }
            } catch (failure: Exception) {
                _error.value = R.string.vault_error_open
            }
        }
    }

    fun export(passphrase: CharArray, onReady: (ByteArray) -> Unit) {
        if (passphrase.size < 8) {
            _error.value = R.string.vault_error_passphrase
            return
        }
        viewModelScope.launch {
            try {
                onReady(repository.export(passphrase))
            } catch (failure: Exception) {
                _error.value = R.string.vault_error_export
            } finally {
                passphrase.fill('\u0000')
            }
        }
    }

    fun consumeError() {
        _error.value = null
    }

    fun consumeMessage() {
        _message.value = null
    }

    companion object {
        const val AUTO_LOCK_MILLIS = 3 * 60 * 1000L
        private const val CLIPBOARD_CLEAR_MILLIS = 30_000L
    }
}
