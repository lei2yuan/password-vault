package com.example.passwordvault

import com.example.passwordvault.domain.validator.EntryValidator
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EntryValidatorTest {

    @Test
    fun emptyRequiredFields_produceErrors() {
        val errors = EntryValidator.validate("  ", "", " ", "", "")
        assertThat(errors.title).isNotEmpty()
        assertThat(errors.username).isNotEmpty()
        assertThat(errors.password).isNotEmpty()
        assertThat(errors.isValid).isFalse()
    }

    @Test
    fun validEntry_passes() {
        val errors = EntryValidator.validate("GitHub", "github.com", "user@mail.com", "Str0ng!Pass", "备注")
        assertThat(errors.isValid).isTrue()
    }

    @Test
    fun normalizeUrl_addsHttpsOnlyWhenMissing() {
        assertThat(EntryValidator.normalizeUrl("example.com")).isEqualTo("https://example.com")
        assertThat(EntryValidator.normalizeUrl("http://example.com")).isEqualTo("http://example.com")
        assertThat(EntryValidator.normalizeUrl("   ")).isNull()
    }

    @Test
    fun urlValidation_detectsInvalidHosts() {
        assertThat(EntryValidator.isProbablyValidUrl("example.com")).isTrue()
        assertThat(EntryValidator.isProbablyValidUrl("https://a.b.co.jp/login?x=1")).isTrue()
        assertThat(EntryValidator.isProbablyValidUrl("hello world")).isFalse()
        assertThat(EntryValidator.isProbablyValidUrl("ftp://example.com")).isFalse()
    }

    @Test
    fun masterPasswordMinimumLength() {
        assertThat(EntryValidator.validateMasterPassword("1234567")).isNotEmpty()
        assertThat(EntryValidator.validateMasterPassword("12345678")).isNull()
    }

    @Test
    fun fieldLengthLimits() {
        val errors = EntryValidator.validate(
            "a".repeat(51), "example.com", "u".repeat(201), "p".repeat(501), "n".repeat(2001)
        )
        assertThat(errors.title).isNotEmpty()
        assertThat(errors.username).isNotEmpty()
        assertThat(errors.password).isNotEmpty()
        assertThat(errors.notes).isNotEmpty()
    }
}
