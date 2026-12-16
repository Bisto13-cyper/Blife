package com.blife_os.bisto.data.vault

import androidx.room.withTransaction
import com.blife_os.bisto.core.vault.SealedBytes
import com.blife_os.bisto.core.vault.VaultCipher
import com.blife_os.bisto.core.vault.VaultCodec
import com.blife_os.bisto.core.vault.VaultExport
import com.blife_os.bisto.core.vault.VaultPayload
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.VaultEntryEntity
import kotlinx.coroutines.flow.Flow
import javax.crypto.SecretKey

/**
 * Everything that touches a secret goes through here.
 *
 * Stored in clear: title, username, url, category (needed to list and search without unlocking a
 * field). Encrypted with AES-GCM under the Keystore key: the password and the notes, each with its
 * own IV, bound to the row id so a ciphertext cannot be moved onto another entry.
 */
class VaultRepository(private val db: BlifeDatabase) {

    private val dao = db.vaultEntryDao()
    private val keyStore = VaultKeyStore()

    fun observeEntries(): Flow<List<VaultEntryEntity>> = dao.observeAll()

    suspend fun entries(): List<VaultEntryEntity> = dao.observeAllOnce()

    private fun key(): SecretKey = keyStore.getOrCreateKey()

    private fun aad(entryId: Long): ByteArray = "blife-vault-entry-$entryId".toByteArray()

    suspend fun save(id: Long, payload: VaultPayload) = db.withTransaction {
        val key = key()
        val entryId = if (id == 0L) {
            dao.insert(
                VaultEntryEntity(
                    title = payload.title.trim(),
                    username = payload.username,
                    url = payload.url,
                    category = payload.category
                )
            )
        } else {
            id
        }
        val secret = VaultCipher.encrypt(key, payload.password.toByteArray(), aad(entryId)).toBlob()
        val notes = VaultCipher.encrypt(key, payload.notes.toByteArray(), aad(entryId)).toBlob()
        val existing = dao.byId(entryId)
        dao.update(
            VaultEntryEntity(
                id = entryId,
                title = payload.title.trim(),
                username = payload.username,
                url = payload.url,
                category = payload.category,
                notesCipher = notes,
                secretCipher = secret,
                iv = null,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        entryId
    }

    suspend fun open(entry: VaultEntryEntity): VaultPayload {
        val key = key()
        val aad = aad(entry.id)
        val password = entry.secretCipher
            ?.let { VaultCipher.decrypt(key, SealedBytes.fromBlob(it), aad).toString(Charsets.UTF_8) }
            .orEmpty()
        val notes = entry.notesCipher
            ?.let { VaultCipher.decrypt(key, SealedBytes.fromBlob(it), aad).toString(Charsets.UTF_8) }
            .orEmpty()
        return VaultPayload(
            title = entry.title,
            username = entry.username,
            password = password,
            url = entry.url,
            notes = notes,
            category = entry.category
        )
    }

    suspend fun delete(entry: VaultEntryEntity) = dao.delete(entry)

    /**
     * Export is a second, independent layer: the entries are decrypted, written as plain text in
     * memory, and immediately sealed under a key derived from the export passphrase. The file that
     * lands on disk never contains readable data.
     */
    suspend fun export(passphrase: CharArray): ByteArray {
        val all = dao.observeAllOnce()
        val builder = StringBuilder()
        builder.append("BLIFE VAULT EXPORT\n")
        all.forEach { entry ->
            val payload = open(entry)
            builder.append(VaultCodec.encode(payload)).append('\n')
        }
        val sealed = VaultExport.seal(passphrase, builder.toString().toByteArray())
        builder.clear()
        return sealed
    }
}
