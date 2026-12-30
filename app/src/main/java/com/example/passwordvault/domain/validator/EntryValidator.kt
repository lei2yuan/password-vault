package com.example.passwordvault.domain.validator

/** 表单校验：UI 层展示错误，业务层不把它当安全边界；纯 Kotlin 实现便于 JVM 单元测试 */
object EntryValidator {

    data class FieldErrors(
        val title: String? = null,
        val url: String? = null,
        val username: String? = null,
        val password: String? = null,
        val notes: String? = null
    ) {
        val isValid: Boolean get() = title == null && url == null && username == null && password == null && notes == null
    }

    fun validate(
        title: String,
        url: String,
        username: String,
        password: String,
        notes: String
    ): FieldErrors {
        val trimmedTitle = title.trim()
        val trimmedUrl = url.trim()
        val trimmedUsername = username.trim()
        return FieldErrors(
            title = when {
                trimmedTitle.isEmpty() -> "请输入网站名称"
                trimmedTitle.length > 50 -> "网站名称不能超过 50 个字符"
                else -> null
            },
            url = when {
                trimmedUrl.length > 500 -> "网址不能超过 500 个字符"
                trimmedUrl.isNotEmpty() && !isProbablyValidUrl(trimmedUrl) -> "网址格式可能有误，但仍可保存"
                else -> null
            },
            username = when {
                trimmedUsername.isEmpty() -> "请输入账号"
                trimmedUsername.length > 200 -> "账号不能超过 200 个字符"
                else -> null
            },
            password = when {
                password.isEmpty() -> "请输入密码"
                password.length > 500 -> "密码不能超过 500 个字符"
                else -> null
            },
            notes = if (notes.length > 2000) "备注不能超过 2000 个字符" else null
        )
    }

    /** 允许域名或完整 URL；明显非法时给出提示，但提示不阻止保存 */
    fun isProbablyValidUrl(raw: String): Boolean {
        val candidate = if (raw.contains("://")) raw else "https://$raw"
        val schemeAndRest = candidate.split("://", limit = 2)
        if (schemeAndRest.size != 2) return false
        val scheme = schemeAndRest[0].lowercase()
        if (scheme != "http" && scheme != "https") return false
        val host = schemeAndRest[1].substringBefore("/").substringBefore("?").substringBefore("#")
        if (host.isBlank() || host.contains(" ") || !host.contains(".")) return false
        val labels = host.split(".")
        return labels.size >= 2 && labels.all { it.isNotEmpty() && !it.startsWith("-") && !it.endsWith("-") }
    }

    /** 保存时自动补全 https://，非标准内容原样保留 */
    fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return if (trimmed.contains("://")) trimmed else "https://$trimmed"
    }

    fun canOpenUrl(raw: String?): Boolean = !raw.isNullOrBlank() && isProbablyValidUrl(raw)

    fun validateMasterPassword(password: String): String? = when {
        password.length < 8 -> "主密码至少 8 位"
        password.length > 200 -> "主密码过长"
        else -> null
    }

    fun validateBackupPassword(password: String): String? = when {
        password.length < 8 -> "备份密码至少 8 位"
        password.length > 200 -> "备份密码过长"
        else -> null
    }

    fun validateCategoryName(name: String): String? = when {
        name.trim().isEmpty() -> "请输入分类名称"
        name.trim().length > 20 -> "分类名称不能超过 20 个字符"
        else -> null
    }
}
