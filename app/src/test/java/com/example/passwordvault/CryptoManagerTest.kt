package com.example.passwordvault

import com.example.passwordvault.data.crypto.CryptoException
import com.example.passwordvault.data.crypto.CryptoManager
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.nio.charset.StandardCharsets

class CryptoManagerTest {
    private val crypto = CryptoManager()

    @Test
    fun fieldEncryptDecrypt_roundTrip() {
        val key = crypto.generateDek()
        val plain = "P@ssw0rd中文!123"
        val encrypted = crypto.encryptField(plain, key, "entry-1:password")

        assertThat(encrypted.ciphertext).isNotEqualTo(plain.toByteArray(StandardCharsets.UTF_8))
        assertThat(encrypted.iv.size).isEqualTo(12)
        assertThat(encrypted.tag.size).isEqualTo(16)
        assertThat(crypto.decryptField(encrypted, key, "entry-1:password")).isEqualTo(plain)
    }

    @Test
    fun differentPlaintexts_produceDifferentIv() {
        val key = crypto.generateDek()
        val a = crypto.encryptField("same-value", key, "id:password")
        val b = crypto.encryptField("same-value", key, "id:password")
        assertThat(a.iv).isNotEqualTo(b.iv)
        assertThat(a.ciphertext).isNotEqualTo(b.ciphertext)
    }

    @Test
    fun wrongAad_failsAuthentication() {
        val key = crypto.generateDek()
        val encrypted = crypto.encryptField("secret", key, "entry-1:password")
        runCatching { crypto.decryptField(encrypted, key, "entry-2:password") }.fold(
            onSuccess = { error("篡改 AAD 应解密失败") },
            onFailure = { assertThat(it).isInstanceOf(CryptoException::class.java) }
        )
    }

    @Test
    fun tamperedTag_failsAuthentication() {
        val key = crypto.generateDek()
        val encrypted = crypto.encryptField("secret", key, "id:notes")
        val tampered = encrypted.copy(tag = encrypted.tag.copyOf().also { it[0] = (it[0].toInt() xor 1).toByte() })
        runCatching { crypto.decryptField(tampered, key, "id:notes") }.fold(
            onSuccess = { error("篡改 Tag 应解密失败") },
            onFailure = { assertThat(it).isInstanceOf(CryptoException::class.java) }
        )
    }

    @Test
    fun wrongKey_failsAuthentication() {
        val encrypted = crypto.encryptField("secret", crypto.generateDek(), "id:password")
        runCatching { crypto.decryptField(encrypted, crypto.generateDek(), "id:password") }.fold(
            onSuccess = { error("错误密钥应解密失败") },
            onFailure = { assertThat(it).isInstanceOf(CryptoException::class.java) }
        )
    }

    @Test
    fun pbkdf2_samePasswordAndSalt_producesSameKey() {
        val salt = crypto.generateSalt()
        val a = crypto.deriveKey("master-pass", salt)
        val b = crypto.deriveKey("master-pass", salt)
        val c = crypto.deriveKey("other-pass", salt)
        assertThat(a.encoded).isEqualTo(b.encoded)
        assertThat(a.encoded).isNotEqualTo(c.encoded)
    }
}
