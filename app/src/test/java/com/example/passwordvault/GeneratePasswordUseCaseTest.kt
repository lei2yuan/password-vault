package com.example.passwordvault

import com.example.passwordvault.domain.model.GeneratorOptions
import com.example.passwordvault.domain.usecase.GeneratePasswordUseCase
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GeneratePasswordUseCaseTest {
    private val generator = GeneratePasswordUseCase()

    @Test
    fun defaultOptions_generate16CharsWithAllClasses() {
        val pwd = generator(GeneratorOptions())
        assertThat(pwd.length).isEqualTo(16)
        assertThat(pwd.any { it.isUpperCase() }).isTrue()
        assertThat(pwd.any { it.isLowerCase() }).isTrue()
        assertThat(pwd.any { it.isDigit() }).isTrue()
        assertThat(pwd.any { !it.isLetterOrDigit() }).isTrue()
    }

    @Test
    fun respectsLengthBounds() {
        assertThat(generator(GeneratorOptions(length = 1)).length).isEqualTo(8)
        assertThat(generator(GeneratorOptions(length = 999)).length).isEqualTo(64)
        assertThat(generator(GeneratorOptions(length = 32)).length).isEqualTo(32)
    }

    @Test
    fun disabledClassesAreAbsent() {
        val opts = GeneratorOptions(length = 20, uppercase = true, lowercase = false, digits = true, symbols = false)
        repeat(20) {
            val pwd = generator(opts)
            assertThat(pwd.length).isEqualTo(20)
            assertThat(pwd.none { it.isLowerCase() }).isTrue()
            assertThat(pwd.none { !it.isLetterOrDigit() }).isTrue()
            assertThat(pwd.any { it.isUpperCase() }).isTrue()
            assertThat(pwd.any { it.isDigit() }).isTrue()
        }
    }

    @Test
    fun allClassesDisabled_throws() {
        val opts = GeneratorOptions(uppercase = false, lowercase = false, digits = false, symbols = false)
        runCatching { generator(opts) }.fold(
            onSuccess = { error("应当抛出异常") },
            onFailure = { assertThat(it).isInstanceOf(IllegalArgumentException::class.java) }
        )
    }

    @Test
    fun consecutivePasswordsAreNotIdentical() {
        val results = (1..20).map { generator(GeneratorOptions(length = 24)) }.toSet()
        assertThat(results.size).isGreaterThan(15)
    }
}
