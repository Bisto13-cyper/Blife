package com.blife_os.bisto.core.vault

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** One encrypted field: the IV travels with the ciphertext, never separately. */
data class SealedBytes(val iv: ByteArray, val ciphertext: ByteArray) {
    fun toBlob(): ByteArray {
        val out = ByteArray(iv.size + ciphertext.size)
        iv.copyInto(out, 0)
        ciphertext.copyInto(out, iv.size)
        return out
    }

    override fun equals(other: Any?): Boolean =
        other is SealedBytes && iv.contentEquals(other.iv) && ciphertext.contentEquals(other.ciphertext)

    override fun hashCode(): Int = 31 * iv.contentHashCode() + ciphertext.contentHashCode()

    companion object {
        const val IV_SIZE = 12

        fun fromBlob(blob: ByteArray): SealedBytes {
            require(blob.size > IV_SIZE) { "blob is too short to hold an IV and ciphertext" }
            return SealedBytes(
                iv = blob.copyOfRange(0, IV_SIZE),
                ciphertext = blob.copyOfRange(IV_SIZE, blob.size)
            )
        }
    }
}

/**
 * AES-256-GCM. Pure JVM code (javax.crypto) so the exact same implementation is unit tested here
 * and used on the device; only where the key comes from differs (Android Keystore).
 *
 * The additional authenticated data is the entry id, so a ciphertext copied onto another row fails
 * to open instead of silently decrypting into the wrong entry.
 */
object VaultCipher {

    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val TAG_BITS = 128

    fun encrypt(key: SecretKey, plaintext: ByteArray, aad: ByteArray = ByteArray(0)): SealedBytes {
        val iv = ByteArray(SealedBytes.IV_SIZE).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        if (aad.isNotEmpty()) cipher.updateAAD(aad)
        return SealedBytes(iv, cipher.doFinal(plaintext))
    }

    fun decrypt(key: SecretKey, sealed: SealedBytes, aad: ByteArray = ByteArray(0)): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, sealed.iv))
        if (aad.isNotEmpty()) cipher.updateAAD(aad)
        return cipher.doFinal(sealed.ciphertext)
    }

    fun keyFrom(raw: ByteArray): SecretKey = SecretKeySpec(raw, "AES")
}
