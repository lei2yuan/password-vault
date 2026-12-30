package com.example.passwordvault.domain.usecase

import com.example.passwordvault.domain.model.GeneratorOptions
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 安全随机密码生成器。
 * 使用 SecureRandom，保证每种选中字符类型至少出现一次，再随机填充并洗牌。
 * 生成结果绝不写入日志。
 */
@Singleton
class GeneratePasswordUseCase @Inject constructor() {
    private val secureRandom = SecureRandom()

    companion object {
        private const val UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        private const val LOWER = "abcdefghijklmnopqrstuvwxyz"
        private const val DIGITS = "0123456789"
        // 排除引号、反斜杠、空白等可能破坏输入框或备份解析的字符
        private const val SYMBOLS = "!@#$%^&*()-_=+[]{};:,.?/"
        const val MIN_LENGTH = 8
        const val MAX_LENGTH = 64
    }

    operator fun invoke(options: GeneratorOptions): String {
        val length = options.length.coerceIn(MIN_LENGTH, MAX_LENGTH)
        val pools = buildList {
            if (options.uppercase) add(UPPER)
            if (options.lowercase) add(LOWER)
            if (options.digits) add(DIGITS)
            if (options.symbols) add(SYMBOLS)
        }
        require(pools.isNotEmpty()) { "至少需要选择一种字符类型" }

        val result = mutableListOf<Char>()
        // 每种选中的字符类型至少出现一次
        pools.forEach { pool -> result.add(pool[secureRandom.nextInt(pool.length)]) }
        val allChars = pools.joinToString("")
        while (result.size < length) {
            result.add(allChars[secureRandom.nextInt(allChars.length)])
        }
        // Fisher-Yates 洗牌，避免必需字符总出现在开头
        for (i in result.indices.reversed()) {
            val j = secureRandom.nextInt(i + 1)
            val tmp = result[i]
            result[i] = result[j]
            result[j] = tmp
        }
        return result.joinToString("")
    }
}
