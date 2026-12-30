package com.example.passwordvault.data.transfer

/** 明文表格导出格式 */
enum class TableFormat(val extension: String, val mimeType: String, val label: String) {
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Excel 表格"),
    CSV("csv", "text/csv", "CSV 表格")
}

/** 一条可导入/导出的明文记录（仅用于明文表格编解码，不落盘） */
data class PlainEntryRow(
    val title: String,
    val url: String? = null,
    val username: String,
    val password: String,
    val notes: String? = null,
    val categoryName: String? = null,
    val favorite: Boolean = false,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

/** 表格解析结果：rows 仅包含通过校验的有效行，ignoredRows 为字段缺失/超长的行数 */
data class ParsedTable(
    val rows: List<PlainEntryRow>,
    val totalRows: Int,
    val ignoredRows: Int
)

class PlainTableException(message: String) : Exception(message)
