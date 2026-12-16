package com.blife_os.bisto.data.vault

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * The vault key lives in the Android Keystore: the raw bytes never enter the app process, and on a
 * device with a secure element or TEE they never leave it either. Everything the app can do is ask
 * the Keystore to encrypt or decrypt.
 *
 * This protects the ciphertext in the database file. It does not protect against someone with root
 * and the app running, because the Keystore will answer that process too.
 */
class VaultKeyStore {

    private val alias = "blife_vault_key"

    fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                // Not auth-bound: the biometric gate is a UI gate. Binding the key to biometrics as
                // well would lock people out of their own export if the sensor broke.
                .setUserAuthenticationRequired(false)
                .build()
        )
        return generator.generateKey()
    }

    fun deleteKey() {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (store.containsAlias(alias)) store.deleteEntry(alias)
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    }
}
