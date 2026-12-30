package com.example.passwordvault.data.repository

import androidx.room.withTransaction
import com.example.passwordvault.data.backup.BackupCategory
import com.example.passwordvault.data.backup.BackupCipher
import com.example.passwordvault.data.backup.BackupEntry
import com.example.passwordvault.data.backup.BackupFormatException
import com.example.passwordvault.data.backup.BackupPayload
import com.example.passwordvault.data.crypto.CryptoManager
import com.example.passwordvault.data.crypto.KeyVault
import com.example.passwordvault.data.datastore.SettingsStore
import com.example.passwordvault.data.db.AppDatabase
import com.example.passwordvault.data.db.dao.CategoryDao
import com.example.passwordvault.data.db.dao.EntryDao
import com.example.passwordvault.data.db.dao.SettingDao
import com.example.passwordvault.data.db.entity.CategoryEntity
import com.example.passwordvault.data.db.entity.EntryEntity
import com.example.passwordvault.data.db.entity.SettingEntity
import com.example.passwordvault.data.transfer.PlainEntryRow
import com.example.passwordvault.data.transfer.PlainTableCodec
import com.example.passwordvault.data.transfer.TableFormat
import com.example.passwordvault.domain.model.BackupImportResult
import com.example.passwordvault.domain.model.BackupSummary
import com.example.passwordvault.domain.model.Category
import com.example.passwordvault.domain.model.EncryptedField
import com.example.passwordvault.domain.model.GeneratorOptions
import com.example.passwordvault.domain.model.ImportMode
import com.example.passwordvault.domain.model.PasswordEntry
import com.example.passwordvault.domain.model.PlainImportPreview
import com.example.passwordvault.domain.model.PlainImportResult
import com.example.passwordvault.domain.model.VaultSettings
import com.example.passwordvault.domain.repository.VaultRepository
import com.example.passwordvault.domain.validator.EntryValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Base64
import java.util.UUID
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

/** Repository 实现：统一负责加解密、过滤、事务与异常转换；UI 不直接访问 DAO 或密钥 */
@Singleton
class VaultRepositoryImpl @Inject constructor(
    private val db: AppDatabase,
    private val entryDao: EntryDao,
    private val categoryDao: CategoryDao,
    private val settingDao: SettingDao,
    private val crypto: CryptoManager,
    private val keyVault: KeyVault,
    private val settingsStore: SettingsStore,
    private val backupCipher: BackupCipher
) : VaultRepository {

    companion object {
        private const val MAX_CATEGORIES = 50
        private val DEFAULT_CATEGORIES = listOf("社交", "购物", "工作", "金融", "其他")
        private val CATEGORY_ICONS = mapOf(
            "社交" to "social", "购物" to "shopping", "工作" to "work",
            "金融" to "finance", "其他" to "other"
        )
        private val CATEGORY_COLORS = mapOf(
            "社交" to "#4CC9F0", "购物" to "#FF9F1C", "工作" to "#52E8C4",
            "金融" to "#B5179E", "其他" to "#4361EE"
        )
    }

    override suspend fun initializeDefaults() {
        settingsStore.ensureDefaults()
        if (categoryDao.getAll().isEmpty()) {
            val now = System.currentTimeMillis()
            val defaults = DEFAULT_CATEGORIES.mapIndexed { index, name ->
                CategoryEntity(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    icon = CATEGORY_ICONS[name],
                    color = CATEGORY_COLORS[name],
                    sortOrder = index,
                    createdAt = now,
                    updatedAt = now
                )
            }
            categoryDao.insertAll(defaults)
        }
    }

    override fun observeEntries(categoryId: String?, query: String): Flow<List<PasswordEntry>> =
        combine(entryDao.observeAllActive(), categoryDao.observeActive()) { entities, categories ->
            val categoryNames = categories.associate { it.id to it.name }
            entities.map { decryptEntry(it) }
                .filter { categoryId == null || it.categoryId == categoryId }
                .filter { matchesQuery(it, query, categoryNames[it.categoryId]) }
                .sortedWith(compareByDescending<PasswordEntry> { it.isFavorite }
                    .thenByDescending { it.updatedAt })
        }

    override fun observeTrash(): Flow<List<PasswordEntry>> =
        entryDao.observeTrash().map { list -> list.map { decryptEntry(it) } }

    override suspend fun getEntry(id: String): PasswordEntry? =
        entryDao.getById(id)?.let { decryptEntry(it) }

    override suspend fun hasDuplicate(title: String, username: String, excludeId: String?): Boolean {
        val trimmedTitle = title.trim()
        val trimmedUsername = username.trim()
        return entryDao.findByTitle(trimmedTitle).any {
            it.id != excludeId &&
                decryptEntry(it).username.trim().equals(trimmedUsername, ignoreCase = true)
        }
    }

    override suspend fun saveEntry(entry: PasswordEntry): Result<String> = runCatching {
        val now = System.currentTimeMillis()
        val id = entry.id.ifBlank { UUID.randomUUID().toString() }
        val existing = entryDao.getById(id)
        val entity = encryptEntry(entry.copy(id = id), now, existing?.createdAt ?: now)
        if (existing == null) entryDao.insert(entity) else entryDao.update(entity)
        id
    }

    override suspend fun setFavorite(id: String, favorite: Boolean): Result<Unit> = runCatching {
        entryDao.setFavorite(id, if (favorite) 1 else 0, System.currentTimeMillis())
    }

    override suspend fun touchLastUsed(id: String) {
        runCatching { entryDao.touchLastUsed(id, System.currentTimeMillis()) }
    }

    override suspend fun moveToTrash(id: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val days = settingsStore.observeVaultSettings().first().trashRetentionDays
        entryDao.moveToTrash(id, now, now + days * 24L * 60 * 60 * 1000L)
    }

    override suspend fun restoreEntry(id: String): Result<Unit> = runCatching {
        val entity = entryDao.getById(id) ?: return@runCatching
        // 原分类已删除时归入未分类
        val validCategoryId = entity.categoryId?.takeIf { categoryDao.getById(it) != null }
        entryDao.restore(id, validCategoryId)
    }

    override suspend fun restoreAllTrash(): Result<Int> = runCatching {
        val trashed = entryDao.observeTrash().first()
        val categories = categoryDao.getAll().map { it.id }.toSet()
        var count = 0
        db.withTransaction {
            trashed.forEach { entity ->
                val validCategoryId = entity.categoryId?.takeIf { categories.contains(it) }
                entryDao.restore(entity.id, validCategoryId)
                count++
            }
        }
        count
    }

    override suspend fun permanentlyDelete(id: String): Result<Unit> = runCatching {
        entryDao.permanentlyDelete(id)
    }

    override suspend fun emptyTrash(): Result<Unit> = runCatching {
        db.withTransaction {
            entryDao.observeTrash().first().forEach { entryDao.permanentlyDelete(it.id) }
        }
    }

    override suspend fun purgeExpired(): Result<Unit> = runCatching {
        entryDao.purgeExpired(System.currentTimeMillis())
    }

    override fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeActive().map { list ->
            list.map {
                Category(
                    id = it.id, name = it.name, icon = it.icon, color = it.color,
                    sortOrder = it.sortOrder, createdAt = it.createdAt,
                    updatedAt = it.updatedAt, deletedAt = it.deletedAt
                )
            }
        }

    override suspend fun createCategory(name: String): Result<Category> = runCatching {
        val trimmed = name.trim()
        require(EntryValidator.validateCategoryName(trimmed) == null) { "分类名称不合法" }
        require(categoryDao.getAll().size < MAX_CATEGORIES) { "分类最多支持 $MAX_CATEGORIES 个" }
        require(categoryDao.findByName(trimmed) == null) { "分类名称已存在" }
        val now = System.currentTimeMillis()
        val entity = CategoryEntity(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            icon = "custom",
            color = "#4CC9F0",
            sortOrder = categoryDao.getAll().maxOfOrNull { it.sortOrder }?.plus(1) ?: 0,
            createdAt = now,
            updatedAt = now
        )
        categoryDao.insert(entity)
        Category(entity.id, entity.name, entity.icon, entity.color, entity.sortOrder, now, now)
    }

    override suspend fun renameCategory(id: String, name: String): Result<Unit> = runCatching {
        val trimmed = name.trim()
        require(EntryValidator.validateCategoryName(trimmed) == null) { "分类名称不合法" }
        val existing = categoryDao.getById(id) ?: error("分类不存在")
        val duplicate = categoryDao.findByName(trimmed)
        require(duplicate == null || duplicate.id == id) { "分类名称已存在" }
        categoryDao.update(existing.copy(name = trimmed, updatedAt = System.currentTimeMillis()))
    }

    override suspend fun deleteCategory(id: String): Result<Unit> = runCatching {
        db.withTransaction {
            // 删除分类不删除条目，条目归入未分类
            categoryDao.clearEntriesCategory(id)
            categoryDao.getById(id)?.let { categoryDao.delete(it) }
        }
    }

    override suspend fun reorderCategories(orderedIds: List<String>): Result<Unit> = runCatching {
        db.withTransaction {
            val now = System.currentTimeMillis()
            orderedIds.forEachIndexed { index, id ->
                categoryDao.getById(id)?.let { categoryDao.update(it.copy(sortOrder = index, updatedAt = now)) }
            }
        }
    }

    override fun observeSettings(): Flow<VaultSettings> = settingsStore.observeVaultSettings()

    override suspend fun updateSettings(transform: VaultSettings.() -> VaultSettings) {
        val current = settingsStore.observeVaultSettings().first()
        val next = current.transform()
        val opts = next.generatorOptions
        settingsStore.putAll(
            mapOf(
                SettingsStore.BIOMETRIC_ENABLED to next.biometricEnabled.toString(),
                SettingsStore.AUTO_LOCK_MINUTES to next.autoLockMinutes.toString(),
                SettingsStore.CLIPBOARD_CLEAR_SECONDS to next.clipboardClearSeconds.toString(),
                SettingsStore.PASSWORD_VISIBLE_DEFAULT to next.passwordVisibleDefault.toString(),
                SettingsStore.TRASH_RETENTION_DAYS to next.trashRetentionDays.toString(),
                SettingsStore.APP_THEME_MODE to next.themeMode.name,
                SettingsStore.GENERATOR_LENGTH to opts.length.toString(),
                SettingsStore.GENERATOR_UPPERCASE to opts.uppercase.toString(),
                SettingsStore.GENERATOR_LOWERCASE to opts.lowercase.toString(),
                SettingsStore.GENERATOR_DIGITS to opts.digits.toString(),
                SettingsStore.GENERATOR_SYMBOLS to opts.symbols.toString()
            )
        )
    }

    override suspend fun exportBackup(password: String): Result<ByteArray> = runCatching {
        val allEntries = entryDao.observeAllActive().first() + entryDao.observeTrash().first()
        val allCategories = categoryDao.getAll()
        val settings = settingDao.observeAll().first().associate { it.key to (it.value ?: "") }
        val now = System.currentTimeMillis()
        val payload = BackupPayload(
            exportedAt = now,
            categories = allCategories.map { it.toBackup() },
            entries = allEntries.map { it.toBackup() },
            settings = settings
        )
        backupCipher.encrypt(payload, password)
    }

    override suspend fun inspectBackup(bytes: ByteArray, password: String): Result<BackupSummary> =
        runCatching {
            val payload = backupCipher.decrypt(bytes, password)
            BackupSummary(
                exportedAt = payload.exportedAt,
                entryCount = payload.entries.size,
                categoryCount = payload.categories.size,
                backupVersion = payload.backupVersion
            )
        }

    override suspend fun importBackup(
        bytes: ByteArray,
        password: String,
        mode: ImportMode
    ): Result<BackupImportResult> = runCatching {
        val payload = backupCipher.decrypt(bytes, password)
        val categories = payload.categories.map { it.toEntity() }
        val entries = payload.entries.map { it.toEntity() }
        val settings = payload.settings.map { (k, v) -> SettingEntity(k, v, payload.exportedAt) }
        db.withTransaction {
            if (mode == ImportMode.REPLACE) {
                entryDao.deleteAll()
                categoryDao.deleteAll()
                settingDao.deleteAll()
                settingsStore.ensureDefaults()
            }
            categoryDao.insertAll(categories)
            settingsStore.putAll(payload.settings.filterKeys { it != SettingsStore.BIOMETRIC_ENABLED })
            entries.forEach { incoming ->
                val existing = entryDao.getById(incoming.id)
                if (existing == null || incoming.updatedAt >= existing.updatedAt) {
                    entryDao.upsert(incoming)
                }
            }
            if (settings.isNotEmpty() && mode == ImportMode.REPLACE) {
                settingDao.putAll(settings.filter { it.key != SettingsStore.BIOMETRIC_ENABLED })
            }
        }
        BackupImportResult(entries.size, categories.size, mode)
    }

    // ---------------- 明文表格（Excel / CSV）导入导出 ----------------

    override suspend fun exportPlainTable(format: TableFormat): Result<ByteArray> = runCatching {
        val categories = categoryDao.getAll().associate { it.id to it.name }
        val rows = entryDao.getAllActive().map { entity ->
            val entry = decryptEntry(entity)
            PlainEntryRow(
                title = entry.title,
                url = entry.url,
                username = entry.username,
                password = entry.password,
                notes = entry.notes,
                categoryName = entry.categoryId?.let { categories[it] },
                favorite = entry.isFavorite,
                createdAt = entry.createdAt,
                updatedAt = entry.updatedAt
            )
        }.sortedWith(
            compareBy<PlainEntryRow> { it.categoryName ?: "\uFFFF" }.thenBy { it.title.lowercase() }
        )
        PlainTableCodec.encode(rows, format)
    }

    override suspend fun previewPlainImport(bytes: ByteArray): Result<PlainImportPreview> = runCatching {
        val parsed = PlainTableCodec.decode(bytes)
        val existingKeys = entryDao.getAllActive()
            .map { decryptEntry(it) }
            .map { duplicateKey(it.title, it.username, it.password) }
            .toMutableSet()
        var duplicates = 0
        val importable = ArrayList<PlainEntryRow>(parsed.rows.size)
        parsed.rows.forEach { row ->
            if (existingKeys.add(duplicateKey(row.title, row.username, row.password))) {
                importable.add(row)
            } else {
                duplicates++
            }
        }
        val existingCategoryNames = categoryDao.getAll().map { it.name.trim().lowercase() }.toSet()
        val newCategories = importable.mapNotNull { it.categoryName?.trim() }
            .filter { it.isNotEmpty() && it.lowercase() !in existingCategoryNames }
            .distinctBy { it.lowercase() }
        PlainImportPreview(
            totalRows = parsed.totalRows,
            importableCount = importable.size,
            duplicateCount = duplicates,
            ignoredCount = parsed.ignoredRows,
            newCategoryNames = newCategories,
            sampleTitles = importable.take(3).map { it.title }
        )
    }

    override suspend fun importPlainTable(bytes: ByteArray): Result<PlainImportResult> = runCatching {
        val parsed = PlainTableCodec.decode(bytes)
        var imported = 0
        var skipped = parsed.ignoredRows
        var createdCategories = 0
        db.withTransaction {
            val existingKeys = entryDao.getAllActive()
                .map { decryptEntry(it) }
                .map { duplicateKey(it.title, it.username, it.password) }
                .toMutableSet()
            val categories = categoryDao.getAll().toMutableList()
            val categoryByName = categories.associateBy { it.name.trim().lowercase() }.toMutableMap()
            var maxOrder = categories.maxOfOrNull { it.sortOrder } ?: -1
            val now = System.currentTimeMillis()
            parsed.rows.forEach { row ->
                if (!existingKeys.add(duplicateKey(row.title, row.username, row.password))) {
                    skipped++
                    return@forEach
                }
                var categoryId: String? = null
                val categoryName = row.categoryName?.trim()?.takeIf { it.isNotEmpty() }
                if (categoryName != null) {
                    val key = categoryName.lowercase()
                    var category = categoryByName[key]
                    if (category == null &&
                        categories.size < MAX_CATEGORIES &&
                        EntryValidator.validateCategoryName(categoryName) == null
                    ) {
                        val created = CategoryEntity(
                            id = UUID.randomUUID().toString(),
                            name = categoryName,
                            icon = "custom",
                            color = "#4CC9F0",
                            sortOrder = ++maxOrder,
                            createdAt = now,
                            updatedAt = now
                        )
                        categoryDao.insert(created)
                        categories.add(created)
                        categoryByName[key] = created
                        category = created
                        createdCategories++
                    }
                    categoryId = category?.id
                }
                val createdAt = row.createdAt ?: now
                val updatedAt = row.updatedAt ?: now
                val entry = PasswordEntry(
                    id = UUID.randomUUID().toString(),
                    title = row.title,
                    url = row.url,
                    username = row.username,
                    password = row.password,
                    notes = row.notes,
                    categoryId = categoryId,
                    isFavorite = row.favorite,
                    createdAt = createdAt,
                    updatedAt = updatedAt
                )
                entryDao.insert(encryptEntry(entry, updatedAt, createdAt))
                imported++
            }
        }
        PlainImportResult(importedEntries = imported, skippedRows = skipped, createdCategories = createdCategories)
    }

    /** 判重键：网站名称 + 账号 + 密码完全一致才视为重复，避免同一账号改密码后被误跳过 */
    private fun duplicateKey(title: String, username: String, password: String): String =
        title.trim() + "\u0001" + username.trim() + "\u0001" + password

    override suspend fun changeMasterPassword(oldPassword: String, newPassword: String): Result<Unit> =
        keyVault.changeMasterPassword(oldPassword, newPassword)

    override suspend fun enableBiometric(): Result<Unit> = runCatching {
        keyVault.enableBiometric()
        updateSettings { copy(biometricEnabled = true) }
    }

    override suspend fun disableBiometric() {
        keyVault.disableBiometric()
        updateSettings { copy(biometricEnabled = false) }
    }

    override suspend fun clearAllData(): Result<Unit> = runCatching {
        db.withTransaction {
            entryDao.deleteAll()
            categoryDao.deleteAll()
            settingDao.deleteAll()
        }
        keyVault.clearAll()
    }

    // ---------------- 加解密与映射工具 ----------------

    private fun decryptEntry(entity: EntryEntity): PasswordEntry {
        val key = keyVault.requireDek()
        val id = entity.id
        return PasswordEntry(
            id = id,
            title = entity.title,
            url = decryptNullable(entity.urlCiphertext, entity.urlIv, entity.urlTag, key, "$id:url"),
            username = crypto.decryptField(
                EncryptedField(entity.usernameIv, entity.usernameCiphertext, entity.usernameTag),
                key, "$id:username"
            ),
            password = crypto.decryptField(
                EncryptedField(entity.passwordIv, entity.passwordCiphertext, entity.passwordTag),
                key, "$id:password"
            ),
            notes = decryptNullable(entity.notesCiphertext, entity.notesIv, entity.notesTag, key, "$id:notes"),
            categoryId = entity.categoryId,
            isFavorite = entity.isFavorite == 1,
            iconType = entity.iconType,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt,
            lastUsedAt = entity.lastUsedAt,
            deletedAt = entity.deletedAt,
            expireAt = entity.expireAt,
            version = entity.version
        )
    }

    private fun decryptNullable(
        ciphertext: ByteArray?, iv: ByteArray?, tag: ByteArray?,
        key: SecretKey, aad: String
    ): String? {
        if (ciphertext == null || iv == null || tag == null) return null
        return crypto.decryptField(EncryptedField(iv, ciphertext, tag), key, aad)
    }

    private fun encryptEntry(entry: PasswordEntry, now: Long, createdAt: Long): EntryEntity {
        val key = keyVault.requireDek()
        val id = entry.id
        fun enc(value: String?, field: String): Triple<ByteArray, ByteArray, ByteArray>? {
            if (value == null) return null
            val f = crypto.encryptField(value, key, "$id:$field")
            return Triple(f.iv, f.ciphertext, f.tag)
        }
        val url = enc(entry.url, "url")
        val username = enc(entry.username, "username")
            ?: error("账号不能为空")
        val password = enc(entry.password, "password")
            ?: error("密码不能为空")
        val notes = enc(entry.notes, "notes")
        return EntryEntity(
            id = id,
            title = entry.title.trim(),
            urlCiphertext = url?.second, urlIv = url?.first, urlTag = url?.third,
            usernameCiphertext = username.second, usernameIv = username.first, usernameTag = username.third,
            passwordCiphertext = password.second, passwordIv = password.first, passwordTag = password.third,
            notesCiphertext = notes?.second, notesIv = notes?.first, notesTag = notes?.third,
            categoryId = entry.categoryId,
            isFavorite = if (entry.isFavorite) 1 else 0,
            iconType = entry.iconType,
            createdAt = createdAt,
            updatedAt = now,
            lastUsedAt = entry.lastUsedAt,
            deletedAt = entry.deletedAt,
            expireAt = entry.expireAt,
            version = entry.version
        )
    }

    private fun matchesQuery(entry: PasswordEntry, query: String, categoryName: String?): Boolean {
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return true
        val haystack = listOfNotNull(entry.title, entry.url, entry.username, entry.notes, categoryName)
            .joinToString(" ").lowercase()
        return tokens.all { haystack.contains(it) }
    }

    private fun CategoryEntity.toBackup() = BackupCategory(
        id = id, name = name, icon = icon, color = color, sortOrder = sortOrder,
        createdAt = createdAt, updatedAt = updatedAt, deletedAt = deletedAt
    )

    private fun EntryEntity.toBackup() = BackupEntry(
        id = id, title = title,
        urlCiphertext = urlCiphertext?.let { Base64.getEncoder().encodeToString(it) },
        urlIv = urlIv?.let { Base64.getEncoder().encodeToString(it) },
        urlTag = urlTag?.let { Base64.getEncoder().encodeToString(it) },
        usernameCiphertext = Base64.getEncoder().encodeToString(usernameCiphertext),
        usernameIv = Base64.getEncoder().encodeToString(usernameIv),
        usernameTag = Base64.getEncoder().encodeToString(usernameTag),
        passwordCiphertext = Base64.getEncoder().encodeToString(passwordCiphertext),
        passwordIv = Base64.getEncoder().encodeToString(passwordIv),
        passwordTag = Base64.getEncoder().encodeToString(passwordTag),
        notesCiphertext = notesCiphertext?.let { Base64.getEncoder().encodeToString(it) },
        notesIv = notesIv?.let { Base64.getEncoder().encodeToString(it) },
        notesTag = notesTag?.let { Base64.getEncoder().encodeToString(it) },
        categoryId = categoryId, isFavorite = isFavorite == 1, iconType = iconType,
        createdAt = createdAt, updatedAt = updatedAt, lastUsedAt = lastUsedAt,
        deletedAt = deletedAt, expireAt = expireAt, version = version
    )

    private fun BackupCategory.toEntity() = CategoryEntity(
        id = id, name = name, icon = icon, color = color, sortOrder = sortOrder,
        createdAt = createdAt, updatedAt = updatedAt, deletedAt = deletedAt
    )

    private fun BackupEntry.toEntity(): EntryEntity {
        fun dec(value: String?, field: String): ByteArray? = try {
            value?.let { Base64.getDecoder().decode(it) }
        } catch (e: IllegalArgumentException) {
            throw BackupFormatException("备份数据 $field 编码不合法")
        }
        val uCipher = dec(usernameCiphertext, "usernameCiphertext")
        val uIv = dec(usernameIv, "usernameIv")
        val uTag = dec(usernameTag, "usernameTag")
        val pCipher = dec(passwordCiphertext, "passwordCiphertext")
        val pIv = dec(passwordIv, "passwordIv")
        val pTag = dec(passwordTag, "passwordTag")
        if (uCipher == null || uIv == null || uTag == null || pCipher == null || pIv == null || pTag == null) {
            throw BackupFormatException("备份条目缺少必要密文字段")
        }
        return EntryEntity(
            id = id, title = title,
            urlCiphertext = dec(urlCiphertext, "urlCiphertext"),
            urlIv = dec(urlIv, "urlIv"),
            urlTag = dec(urlTag, "urlTag"),
            usernameCiphertext = uCipher, usernameIv = uIv, usernameTag = uTag,
            passwordCiphertext = pCipher, passwordIv = pIv, passwordTag = pTag,
            notesCiphertext = dec(notesCiphertext, "notesCiphertext"),
            notesIv = dec(notesIv, "notesIv"),
            notesTag = dec(notesTag, "notesTag"),
            categoryId = categoryId,
            isFavorite = if (isFavorite) 1 else 0,
            iconType = iconType,
            createdAt = createdAt, updatedAt = updatedAt, lastUsedAt = lastUsedAt,
            deletedAt = deletedAt, expireAt = expireAt, version = version
        )
    }
}
