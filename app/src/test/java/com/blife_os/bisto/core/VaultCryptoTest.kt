package com.blife_os.bisto.core

import com.blife_os.bisto.core.vault.PasswordGenerator
import com.blife_os.bisto.core.vault.PasswordOptions
import com.blife_os.bisto.core.vault.SealedBytes
import com.blife_os.bisto.core.vault.VaultCipher
import com.blife_os.bisto.core.vault.VaultCodec
import com.blife_os.bisto.core.vault.VaultExport
import com.blife_os.bisto.core.vault.VaultPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.security.SecureRandom

class VaultCryptoTest {

    private fun key(seed: Int = 1) = VaultCipher.keyFrom(ByteArray(32) { seed.toByte() })

    @Test
    fun encrypt_then_decrypt_returns_the_same_bytes() {
        val plaintext = "hunter2 — with Arabic: كلمة السر".toByteArray()
        val sealed = VaultCipher.encrypt(key(), plaintext)
        assertTrue(VaultCipher.decrypt(key(), sealed).contentEquals(plaintext))
    }

    @Test
    fun every_encryption_uses_a_fresh_iv() {
        val a = VaultCipher.encrypt(key(), "same".toByteArray())
        val b = VaultCipher.encrypt(key(), "same".toByteArray())
        assertFalse(a.iv.contentEquals(b.iv))
        assertFalse(a.ciphertext.contentEquals(b.ciphertext))
    }

    @Test
    fun the_wrong_key_cannot_open_it() {
        val sealed = VaultCipher.encrypt(key(1), "secret".toByteArray())
        try {
            VaultCipher.decrypt(key(2), sealed)
            fail("decrypting with the wrong key must fail")
        } catch (expected: Exception) {
            assertTrue(true)
        }
    }

    @Test
    fun a_ciphertext_moved_to_another_entry_fails_to_open() {
        val sealed = VaultCipher.encrypt(key(), "secret".toByteArray(), aad = "entry-1".toByteArray())
        try {
            VaultCipher.decrypt(key(), sealed, aad = "entry-2".toByteArray())
            fail("the entry id is authenticated, so this must fail")
        } catch (expected: Exception) {
            assertTrue(true)
        }
    }

    @Test
    fun the_blob_carries_its_iv() {
        val sealed = VaultCipher.encrypt(key(), "x".toByteArray())
        val blob = sealed.toBlob()
        assertEquals(SealedBytes.IV_SIZE + sealed.ciphertext.size, blob.size)
        assertEquals(sealed, SealedBytes.fromBlob(blob))
    }

    @Test
    fun payload_round_trips_awkward_characters() {
        val payload = VaultPayload(
            title = "Bank \u001F account",
            username = "moslato",
            password = "a\\b\nc\u001Fd",
            url = "https://example.com",
            notes = "line one\nline two",
            category = "Finance"
        )
        assertEquals(payload, VaultCodec.decode(VaultCodec.encode(payload)))
    }

    @Test
    fun an_empty_payload_decodes_to_empty_fields() {
        val empty = VaultCodec.decode(VaultCodec.encode(VaultPayload(title = "")))
        assertEquals("", empty.title)
        assertEquals("", empty.password)
    }

    @Test
    fun the_export_opens_only_with_the_right_passphrase() {
        val plaintext = """{"entries":[]}""".toByteArray()
        val blob = VaultExport.seal("correct horse".toCharArray(), plaintext, iterations = 20_000)
        assertTrue(VaultExport.open("correct horse".toCharArray(), blob).contentEquals(plaintext))
        try {
            VaultExport.open("wrong horse".toCharArray(), blob)
            fail("a wrong passphrase must not open the export")
        } catch (expected: Exception) {
            assertTrue(true)
        }
    }

    @Test
    fun the_export_records_its_own_work_factor() {
        val blob = VaultExport.seal("pass".toCharArray(), "x".toByteArray(), iterations = 20_000)
        val copy = blob.copyOfRange(0, blob.size)
        // magic(11) + 4 bytes of iterations
        val iterations = ((copy[11].toInt() and 0xFF) shl 24) or ((copy[12].toInt() and 0xFF) shl 16) or
            ((copy[13].toInt() and 0xFF) shl 8) or (copy[14].toInt() and 0xFF)
        assertEquals(20_000, iterations)
    }

    @Test
    fun generated_passwords_honour_length_and_sets() {
        val options = PasswordOptions(length = 24)
        val password = PasswordGenerator.generate(options)
        assertEquals(24, password.length)
        assertTrue(password.any { it.isLowerCase() })
        assertTrue(password.any { it.isUpperCase() })
        assertTrue(password.any { it.isDigit() })
        assertTrue(password.any { !it.isLetterOrDigit() })
        assertNotEquals(password, PasswordGenerator.generate(options))
    }

    @Test
    fun ambiguous_characters_can_be_avoided() {
        val password = PasswordGenerator.generate(
            PasswordOptions(length = 64, avoidAmbiguous = true)
        )
        assertFalse(password.any { "il1Lo0O".contains(it) })
    }

    @Test
    fun a_short_password_from_a_small_alphabet_is_reported_as_weak() {
        val strong = PasswordGenerator.entropyBits(PasswordOptions(length = 20))
        val weak = PasswordGenerator.entropyBits(
            PasswordOptions(length = 6, uppercase = false, symbols = false, digits = false)
        )
        assertTrue(strong > 100)
        assertTrue(weak < 30)
    }

    @Test
    fun generating_with_no_sets_is_refused() {
        try {
            PasswordGenerator.generate(
                PasswordOptions(lowercase = false, uppercase = false, digits = false, symbols = false)
            )
            fail("no character sets must throw")
        } catch (expected: IllegalArgumentException) {
            assertTrue(true)
        }
    }

    @Test
    fun the_generator_is_usable_with_a_fixed_random_source() {
        val password = PasswordGenerator.generate(
            PasswordOptions(length = 12),
            SecureRandom.getInstance("SHA1PRNG").apply { setSeed(42L) }
        )
        assertEquals(12, password.length)
    }
}
