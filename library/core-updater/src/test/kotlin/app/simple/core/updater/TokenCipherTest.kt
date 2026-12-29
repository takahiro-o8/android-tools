package app.simple.core.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import javax.crypto.KeyGenerator

class TokenCipherTest {
    private fun generateKey() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun encryptAndDecryptRoundTripWithUniqueIv() {
        val key = generateKey()
        val sampleToken = "github_pat_example_token_value_123456"

        val encrypted1 = TokenCipher.encryptWithKey(key, sampleToken)
        val encrypted2 = TokenCipher.encryptWithKey(key, sampleToken)

        assertNotEquals(sampleToken, encrypted1)
        assertNotEquals(encrypted1, encrypted2)
        assertEquals(sampleToken, TokenCipher.decryptWithKey(key, encrypted1))
        assertEquals(sampleToken, TokenCipher.decryptWithKey(key, encrypted2))
    }

    @Test
    fun decryptReturnsNullForTamperedPayloadOrWrongKey() {
        val key1 = generateKey()
        val key2 = generateKey()
        val encrypted = TokenCipher.encryptWithKey(key1, "github_pat_secret")

        assertNull(TokenCipher.decryptWithKey(key2, encrypted))
        assertNull(TokenCipher.decryptWithKey(key1, "invalid-base64!!!"))
        assertNull(TokenCipher.decryptWithKey(key1, encrypted.dropLast(4) + "AAAA"))
    }
}
