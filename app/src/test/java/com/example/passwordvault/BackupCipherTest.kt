package com.example.passwordvault

import com.example.passwordvault.data.backup.BackupCipher
import com.example.passwordvault.data.backup.BackupEntry
import com.example.passwordvault.data.backup.BackupFormatException
import com.example.passwordvault.data.backup.BackupPasswordException
import com.example.passwordvault.data.backup.BackupPayload
import com.example.passwordvault.data.crypto.CryptoManager
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.nio.charset.StandardCharsets

class BackupCipherTest {
    private val cipher = BackupCipher(CryptoManager())

    private fun samplePayload() = BackupPayload(
        exportedAt = 1760000000000L,
        categories = emptyList(),
        entries = listOf(
            BackupEntry(
                id = "uuid-1", title = "示例网站",
                usernameCiphertext = "Y2lwaGVy", usernameIv = "aXY=", usernameTag = "dGFn",
                passwordCiphertext = "cGFzcw==", passwordIv = "aXY=", passwordTag = "dGFn",
                createdAt = 1L, updatedAt = 2L
            )
        )
    )

    @Test
    fun encryptDecrypt_roundTrip_andNoPlaintextInFile() {
        val file = cipher.encrypt(samplePayload(), "backup-pass-123")
        val text = String(file, StandardCharsets.UTF_8)
        assertThat(text).doesNotContain("示例网站")
        assertThat(text).contains("\"format\":\"password-vault-backup\"")
        val restored = cipher.decrypt(file, "backup-pass-123")
        assertThat(restored.entries).hasSize(1)
        assertThat(restored.entries[0].title).isEqualTo("示例网站")
    }

    @Test
    fun wrongPassword_throwsBackupPasswordException() {
        val file = cipher.encrypt(samplePayload(), "backup-pass-123")
        runCatching { cipher.decrypt(file, "wrong-pass-123") }.fold(
            onSuccess = { error("错误密码应失败") },
            onFailure = { assertThat(it).isInstanceOf(BackupPasswordException::class.java) }
        )
    }

    @Test
    fun corruptedOrNonBackupFile_throwsFormatException() {
        listOf("not a backup".toByteArray(), ByteArray(0)).forEach { bytes ->
            runCatching { cipher.decrypt(bytes, "backup-pass-123") }.fold(
                onSuccess = { error("非法文件应失败") },
                onFailure = { assertThat(it).isInstanceOf(BackupFormatException::class.java) }
            )
        }
    }

    @Test
    fun tooNewFormatVersion_isRejected() {
        val file = cipher.encrypt(samplePayload(), "backup-pass-123")
            .toString(Charsets.UTF_8)
            .replace("\"formatVersion\":1", "\"formatVersion\":99")
            .toByteArray(StandardCharsets.UTF_8)
        runCatching { cipher.decrypt(file, "backup-pass-123") }.fold(
            onSuccess = { error("高版本应拒绝") },
            onFailure = { assertThat(it).isInstanceOf(BackupFormatException::class.java) }
        )
    }
}
