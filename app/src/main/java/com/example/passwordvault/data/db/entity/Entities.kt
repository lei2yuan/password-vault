package com.example.passwordvault.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["sort_order"], name = "idx_categories_sort"),
        Index(value = ["deleted_at"], name = "idx_categories_deleted")
    ]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "icon") val icon: String? = null,
    @ColumnInfo(name = "color") val color: String? = null,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null
)

/**
 * 密码条目表。
 * 密码、账号、网址、备注全部采用独立 IV 的 AES-256-GCM 字段级加密，
 * 仅网站名称 title 保留明文用于列表展示与排序。
 */
@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["category_id"], name = "idx_entries_category"),
        Index(value = ["is_favorite"], name = "idx_entries_favorite"),
        Index(value = ["updated_at"], name = "idx_entries_updated"),
        Index(value = ["last_used_at"], name = "idx_entries_last_used"),
        Index(value = ["deleted_at"], name = "idx_entries_deleted"),
        Index(value = ["expire_at"], name = "idx_entries_expire")
    ]
)
data class EntryEntity(
    @PrimaryKey val id: String,
    val title: String,

    @ColumnInfo(name = "url_ciphertext") val urlCiphertext: ByteArray? = null,
    @ColumnInfo(name = "url_iv") val urlIv: ByteArray? = null,
    @ColumnInfo(name = "url_tag") val urlTag: ByteArray? = null,

    @ColumnInfo(name = "username_ciphertext") val usernameCiphertext: ByteArray,
    @ColumnInfo(name = "username_iv") val usernameIv: ByteArray,
    @ColumnInfo(name = "username_tag") val usernameTag: ByteArray,

    @ColumnInfo(name = "password_ciphertext") val passwordCiphertext: ByteArray,
    @ColumnInfo(name = "password_iv") val passwordIv: ByteArray,
    @ColumnInfo(name = "password_tag") val passwordTag: ByteArray,

    @ColumnInfo(name = "notes_ciphertext") val notesCiphertext: ByteArray? = null,
    @ColumnInfo(name = "notes_iv") val notesIv: ByteArray? = null,
    @ColumnInfo(name = "notes_tag") val notesTag: ByteArray? = null,

    @ColumnInfo(name = "category_id") val categoryId: String? = null,
    @ColumnInfo(name = "is_favorite") val isFavorite: Int = 0,
    @ColumnInfo(name = "icon_type") val iconType: String = "LETTER",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "last_used_at") val lastUsedAt: Long? = null,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "expire_at") val expireAt: Long? = null,
    val version: Int = 1
) {
    // ByteArray 字段需要按内容比较，否则 DiffUtil / 单元测试会误判
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EntryEntity) return false
        return id == other.id &&
            title == other.title &&
            urlCiphertext.contentEquals(other.urlCiphertext) &&
            urlIv.contentEquals(other.urlIv) &&
            urlTag.contentEquals(other.urlTag) &&
            usernameCiphertext.contentEquals(other.usernameCiphertext) &&
            usernameIv.contentEquals(other.usernameIv) &&
            usernameTag.contentEquals(other.usernameTag) &&
            passwordCiphertext.contentEquals(other.passwordCiphertext) &&
            passwordIv.contentEquals(other.passwordIv) &&
            passwordTag.contentEquals(other.passwordTag) &&
            notesCiphertext.contentEquals(other.notesCiphertext) &&
            notesIv.contentEquals(other.notesIv) &&
            notesTag.contentEquals(other.notesTag) &&
            categoryId == other.categoryId &&
            isFavorite == other.isFavorite &&
            iconType == other.iconType &&
            createdAt == other.createdAt &&
            updatedAt == other.updatedAt &&
            lastUsedAt == other.lastUsedAt &&
            deletedAt == other.deletedAt &&
            expireAt == other.expireAt &&
            version == other.version
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + (urlCiphertext?.contentHashCode() ?: 0)
        result = 31 * result + (usernameCiphertext.contentHashCode())
        result = 31 * result + passwordCiphertext.contentHashCode()
        result = 31 * result + (notesCiphertext?.contentHashCode() ?: 0)
        result = 31 * result + (categoryId?.hashCode() ?: 0)
        result = 31 * result + isFavorite
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + updatedAt.hashCode()
        return result
    }
}

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/** P1 密码历史预留表；当前版本不写入历史记录 */
@Entity(
    tableName = "password_history",
    indices = [Index(value = ["entry_id"], name = "idx_password_history_entry")]
)
data class PasswordHistoryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "entry_id") val entryId: String,
    @ColumnInfo(name = "password_ciphertext") val passwordCiphertext: ByteArray,
    @ColumnInfo(name = "password_iv") val passwordIv: ByteArray,
    @ColumnInfo(name = "password_tag") val passwordTag: ByteArray,
    @ColumnInfo(name = "changed_at") val changedAt: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long
)
