package com.blife_os.bisto.core.vault

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * The exported vault is one opaque file: a magic header, the iteration count, a random salt, then
 * AES-GCM ciphertext under a key derived from the passphrase with PBKDF2-HMAC-SHA256.
 *
 * Nothing inside it is readable without the passphrase, and the passphrase itself is never stored.
 */
object VaultExport {

    private const val MAGIC = "BLIFEVAULT1"
    private const val SALT_SIZE = 16
    const val DEFAULT_ITERATIONS = 210_000

    fun seal(passphrase: CharArray, plaintext: ByteArray, iterations: Int = DEFAULT_ITERATIONS): ByteArray {
        require(passphrase.isNotEmpty()) { "a passphrase is required" }
        val salt = ByteArray(SALT_SIZE).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(passphrase, salt, iterations)
        val sealed = VaultCipher.encrypt(key, plaintext, MAGIC.toByteArray())
        return ByteBuffer.allocate(MAGIC.length + 4 + SALT_SIZE + sealed.iv.size + sealed.ciphertext.size)
            .put(MAGIC.toByteArray())
            .putInt(iterations)
            .put(salt)
            .put(sealed.iv)
            .put(sealed.ciphertext)
            .array()
    }

    fun open(passphrase: CharArray, blob: ByteArray): ByteArray {
        require(blob.size > MAGIC.length + 4 + SALT_SIZE + SealedBytes.IV_SIZE) { "not a Blife vault file" }
        val buffer = ByteBuffer.wrap(blob)
        val magic = ByteArray(MAGIC.length).also { buffer.get(it) }
        require(String(magic) == MAGIC) { "not a Blife vault file" }
        val iterations = buffer.int
        require(iterations in 10_000..2_000_000) { "unreasonable key derivation cost" }
        val salt = ByteArray(SALT_SIZE).also { buffer.get(it) }
        val iv = ByteArray(SealedBytes.IV_SIZE).also { buffer.get(it) }
        val ciphertext = ByteArray(buffer.remaining()).also { buffer.get(it) }
        val key = deriveKey(passphrase, salt, iterations)
        return VaultCipher.decrypt(key, SealedBytes(iv, ciphertext), MAGIC.toByteArray())
    }

    fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int = DEFAULT_ITERATIONS): SecretKey {
        val spec = PBEKeySpec(passphrase, salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val raw = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return VaultCipher.keyFrom(raw)
    }
}
