package com.example.passwordvault.data.transfer

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

/**
 * 明文账号表格编解码器（CSV / XLSX）。
 *
 * 仅负责纯字节与字符串的转换，不接触数据库、密钥或 Android API，便于 JVM 单元测试。
 * 导出的表格是明文，调用方必须先向用户做风险提示并二次确认。
 */
object PlainTableCodec {

    const val MAX_BYTES = 10 * 1024 * 1024
    const val MAX_ROWS = 5000
    private const val MAX_UNZIPPED = 24 * 1024 * 1024

    /** 导出列顺序（中文表头），同时也是导入时的规范列名 */
    val HEADERS = listOf("网站名称", "网址", "账号", "密码", "备注", "分类", "收藏", "创建时间", "更新时间")

    /** 导入模板表头：只保留需要用户填写的列，创建时间/更新时间由导入时自动生成 */
    val TEMPLATE_HEADERS = listOf("网站名称", "网址", "账号", "密码", "备注", "分类", "收藏")

    /** 「填写说明」工作表内容（第二个 sheet，导入时只读取第一个 sheet，不会影响数据） */
    private val TEMPLATE_GUIDE: List<List<String>> = listOf(
        listOf("密码记录 · 导入模板填写说明", ""),
        listOf("1. 请在「密码清单」工作表中，从第 2 行开始逐行填写，不要改动第 1 行表头，也不要调整工作表顺序。", ""),
        listOf("2. 必填列：账号、密码；其余列可留空。", ""),
        listOf("3. 网址：写完整链接（https://...）或只写域名都可以，导入时会自动补全。", ""),
        listOf("4. 分类：填已有分类名；不存在的分类导入时会自动创建（最多 20 字）。", ""),
        listOf("5. 收藏：填「是」或「否」，留空视为否。", ""),
        listOf("6. 长度限制：网站名称 ≤ 50 字，备注 ≤ 2000 字；账号不能为空，密码不能为空且 ≤ 500 字符。", ""),
        listOf("7. 重复数据：网站名称 + 账号 + 密码完全相同会被自动跳过，不会覆盖已有记录。", ""),
        listOf("8. 支持 .xlsx / .csv，单次最多 5000 行、文件不超过 10 MB。", ""),
        listOf("", ""),
        listOf("示例（仅用于对照格式，请勿直接填入「密码清单」）：", ""),
        TEMPLATE_HEADERS,
        listOf("示例邮箱", "https://mail.example.com", "yourname@example.com", "请替换为你的密码", "工作邮箱", "工作", "否")
    )

    private enum class Field { TITLE, URL, USERNAME, PASSWORD, NOTES, CATEGORY, FAVORITE, CREATED_AT, UPDATED_AT }

    // 表头别名：兼容本 App 导出、Chrome / Edge 密码 CSV、Bitwarden CSV、1Password CSV 及常见中文表头
    private val ALIASES: Map<Field, Set<String>> = mapOf(
        Field.TITLE to setOf(
            "网站名称", "网站名", "网站", "名称", "标题", "平台", "应用", "站点", "项目名称",
            "title", "name", "site", "sitename", "service", "app", "itemname"
        ),
        Field.URL to setOf(
            "网址", "链接", "网站地址", "登录地址", "地址", "登录网址", "网站链接",
            "url", "uri", "website", "web", "loginurl", "loginurls", "websiteurl", "loginuri", "siteaddress"
        ),
        Field.USERNAME to setOf(
            "账号", "帐号", "用户名", "登录名", "登录账号", "登陆名", "邮箱", "电子邮箱", "邮箱地址",
            "手机号", "手机", "电话号码", "手机号码",
            "username", "user", "login", "loginusername", "email", "emailaddress",
            "account", "accountname", "userid", "loginname", "phone"
        ),
        Field.PASSWORD to setOf(
            "密码", "口令", "登录密码", "密碼",
            "password", "pwd", "pass", "passwd", "loginpassword"
        ),
        Field.NOTES to setOf(
            "备注", "备注信息", "说明", "注释", "其他", "额外信息",
            "notes", "note", "comment", "comments", "memo", "remarks"
        ),
        Field.CATEGORY to setOf(
            "分类", "分类名称", "类别", "分组", "文件夹", "标签",
            "category", "folder", "foldername", "group", "tag", "tags"
        ),
        Field.FAVORITE to setOf("收藏", "星标", "favorite", "favourite", "starred", "fav"),
        Field.CREATED_AT to setOf("创建时间", "创建日期", "createdat", "created", "createtime", "createdtime"),
        Field.UPDATED_AT to setOf("更新时间", "更新日期", "修改时间", "updatedat", "updated", "modified", "lastmodified", "updatedtime")
    )

    private val ALIAS_LOOKUP: Map<String, Field> = buildMap {
        ALIASES.forEach { (field, names) ->
            names.forEach { name -> putIfAbsent(normalizeHeader(name), field) }
        }
    }

    private val TIME_PATTERNS = listOf(
        "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy/MM/dd HH:mm:ss", "yyyy/MM/dd HH:mm",
        "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd", "yyyy/MM/dd"
    )

    // ---------------- 对外 API ----------------

    fun encode(rows: List<PlainEntryRow>, format: TableFormat): ByteArray {
        val table = ArrayList<List<String>>(rows.size + 1)
        table.add(HEADERS)
        rows.forEach { r ->
            table.add(
                listOf(
                    r.title,
                    r.url.orEmpty(),
                    r.username,
                    r.password,
                    r.notes.orEmpty(),
                    r.categoryName.orEmpty(),
                    if (r.favorite) "是" else "否",
                    r.createdAt?.let(::formatTime).orEmpty(),
                    r.updatedAt?.let(::formatTime).orEmpty()
                )
            )
        }
        return when (format) {
            TableFormat.CSV -> encodeCsv(table)
            TableFormat.XLSX -> encodeXlsx(table)
        }
    }

    /**
     * 生成空白导入模板（xlsx）：
     * - 工作表 1「密码清单」：仅第 1 行表头，用户从第 2 行开始填写；
     * - 工作表 2「填写说明」：填写规则与示例。
     * 模板不含任何用户数据；导入时只读取第一个工作表。
     */
    fun buildImportTemplate(): ByteArray {
        val sheet = listOf(TEMPLATE_HEADERS)
        return encodeXlsx(sheet, listOf("填写说明" to TEMPLATE_GUIDE))
    }

    fun decode(bytes: ByteArray): ParsedTable {
        if (bytes.isEmpty()) throw PlainTableException("文件为空")
        if (bytes.size > MAX_BYTES) throw PlainTableException("文件超过 10 MB 限制")
        val table = if (isZip(bytes)) decodeXlsx(bytes) else decodeCsv(bytes)
        val cleaned = table.filter { row -> row.any { it.isNotBlank() } }
        if (cleaned.isEmpty()) throw PlainTableException("文件中没有可读取的内容")

        val first = cleaned.first()
        val headerMap = mapHeader(first)
        val headerMode = headerMap.size >= 2 && headerMap.keys.any {
            it == Field.TITLE || it == Field.USERNAME || it == Field.PASSWORD
        }
        val dataRows: List<List<String>>
        val colIndex: Map<Field, Int>
        if (headerMode) {
            if (Field.PASSWORD !in headerMap || Field.USERNAME !in headerMap) {
                throw PlainTableException("表头缺少“账号”或“密码”列，请检查文件第一行")
            }
            colIndex = headerMap
            dataRows = cleaned.drop(1)
        } else {
            // 无表头兜底：按固定列顺序解析「网站名称, 账号, 密码, 备注」或「网址, 账号, 密码, 备注」
            if (first.size < 3) {
                throw PlainTableException("未识别到表头，且列数不足 3 列；请使用表头：网站名称、网址、账号、密码、备注、分类")
            }
            colIndex = mapOf(
                Field.TITLE to 0, Field.USERNAME to 1, Field.PASSWORD to 2, Field.NOTES to 3
            )
            dataRows = cleaned
        }
        if (dataRows.isEmpty()) throw PlainTableException("表格只有表头，没有数据行")
        if (dataRows.size > MAX_ROWS) throw PlainTableException("单次最多导入 $MAX_ROWS 条记录，请拆分文件后重试")

        val rows = ArrayList<PlainEntryRow>(dataRows.size)
        var ignored = 0
        dataRows.forEach { cells ->
            val parsed = parseRow(cells, colIndex)
            if (parsed == null) ignored++ else rows.add(parsed)
        }
        if (rows.isEmpty()) {
            throw PlainTableException("没有可导入的有效行：请确认每行都包含账号和密码（密码不超过 500 字符）")
        }
        return ParsedTable(rows = rows, totalRows = dataRows.size, ignoredRows = ignored)
    }

    // ---------------- 行解析 ----------------

    private fun parseRow(cells: List<String>, colIndex: Map<Field, Int>): PlainEntryRow? {
        fun raw(field: Field): String = colIndex[field]?.let { cells.getOrNull(it) }.orEmpty()

        val username = raw(Field.USERNAME).trim()
        val password = raw(Field.PASSWORD)
        if (username.isEmpty() || password.isEmpty()) return null
        if (username.length > 200 || password.length > 500) return null

        val urlRaw = raw(Field.URL).trim()
        if (urlRaw.length > 500) return null
        val url = urlRaw.takeIf { it.isNotEmpty() }?.let { if (it.contains("://")) it else "https://$it" }

        val notesRaw = raw(Field.NOTES).trim()
        if (notesRaw.length > 2000) return null

        var title = raw(Field.TITLE).trim()
        if (title.length > 50) return null
        if (title.isEmpty()) title = deriveTitle(url) ?: "导入账号"

        val category = raw(Field.CATEGORY).trim().takeIf { it.isNotEmpty() && it.length <= 20 }
        return PlainEntryRow(
            title = title,
            url = url,
            username = username,
            password = password,
            notes = notesRaw.takeIf { it.isNotEmpty() },
            categoryName = category,
            favorite = parseFavorite(raw(Field.FAVORITE)),
            createdAt = parseTime(raw(Field.CREATED_AT)),
            updatedAt = parseTime(raw(Field.UPDATED_AT))
        )
    }

    private fun deriveTitle(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val host = url.substringAfter("://").substringBefore("/").substringBefore("?").substringBefore("#")
        return host.removePrefix("www.").takeIf { it.isNotBlank() }?.take(50)
    }

    private fun parseFavorite(raw: String): Boolean =
        raw.trim().lowercase() in setOf("是", "true", "1", "yes", "y", "★", "✓", "favorite", "favourite")

    private fun mapHeader(cells: List<String>): Map<Field, Int> {
        val result = LinkedHashMap<Field, Int>()
        cells.forEachIndexed { index, cell ->
            val field = ALIAS_LOOKUP[normalizeHeader(cell)] ?: return@forEachIndexed
            if (field !in result) result[field] = index
        }
        return result
    }

    private fun normalizeHeader(raw: String): String {
        val sb = StringBuilder()
        raw.forEach { ch ->
            if (ch.isLetterOrDigit()) sb.append(ch.lowercaseChar())
        }
        return sb.toString()
    }

    // ---------------- 时间 ----------------

    private fun formatTime(ms: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date(ms))

    private fun parseTime(raw: String): Long? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        // 纯数字按 UTC 毫秒时间戳处理（允许 1970 ~ 2100 年）
        s.toLongOrNull()?.let { return if (it in 1L..4_102_444_800_000L) it else null }
        for (pattern in TIME_PATTERNS) {
            val format = SimpleDateFormat(pattern, Locale.CHINA).apply { isLenient = false }
            val parsed = runCatching { format.parse(s) }.getOrNull()
            if (parsed != null) return parsed.time
        }
        return null
    }

    // ---------------- CSV ----------------

    private fun encodeCsv(table: List<List<String>>): ByteArray {
        val sb = StringBuilder()
        table.forEach { row ->
            row.joinTo(sb, ",") { escapeCsv(it) }
            sb.append("\r\n")
        }
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        return bom + sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    private fun escapeCsv(value: String): String {
        val needsQuote = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuote) "\"" + value.replace("\"", "\"\"") + "\"" else value
    }

    private fun decodeCsv(bytes: ByteArray): List<List<String>> {
        val text = decodeText(bytes)
        if (text.isBlank()) return emptyList()
        return parseCsv(text, detectDelimiter(text))
    }

    /** 通过首个非空行（引号外）出现的分隔符频次判断逗号 / 制表符 / 分号 */
    private fun detectDelimiter(text: String): Char {
        val counts = intArrayOf(0, 0, 0) // ',', '\t', ';'
        var inQuotes = false
        var started = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c == '"' -> inQuotes = !inQuotes
                !inQuotes && (c == '\n' || c == '\r') -> {
                    if (started) break
                }
                !inQuotes && c == ',' -> { counts[0]++; started = true }
                !inQuotes && c == '\t' -> { counts[1]++; started = true }
                !inQuotes && c == ';' -> { counts[2]++; started = true }
                else -> if (!c.isWhitespace()) started = true
            }
            i++
        }
        val maxIndex = counts.indices.maxByOrNull { counts[it] } ?: 0
        return when (maxIndex) {
            1 -> '\t'
            2 -> ';'
            else -> ','
        }
    }

    /** RFC 4180 风格解析：支持引号转义、字段内换行与 CRLF/LF */
    internal fun parseCsv(text: String, delimiter: Char): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    }
                    inQuotes = false
                } else {
                    field.append(c)
                }
                i++
                continue
            }
            when {
                c == '"' && field.isEmpty() -> { inQuotes = true; i++ }
                c == delimiter -> { row.add(field.toString()); field.setLength(0); i++ }
                c == '\r' || c == '\n' -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(field.toString()); field.setLength(0)
                    rows.add(row); row = ArrayList()
                    i++
                }
                else -> { field.append(c); i++ }
            }
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            rows.add(row)
        }
        return rows
    }

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
        }
        decodeStrict(bytes, StandardCharsets.UTF_8)?.let { return it }
        // 兼容 Windows 中文版 Excel 默认另存的 GBK/GB18030 CSV
        for (name in listOf("GB18030", "GBK")) {
            val charset = runCatching { Charset.forName(name) }.getOrNull() ?: continue
            decodeStrict(bytes, charset)?.let { return it }
        }
        return String(bytes, StandardCharsets.UTF_8)
    }

    private fun decodeStrict(bytes: ByteArray, charset: Charset): String? = try {
        charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    } catch (e: Exception) {
        null
    }

    // ---------------- XLSX 写入 ----------------

    private fun isZip(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte() &&
            (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte())

    private fun encodeXlsx(
        table: List<List<String>>,
        extraSheets: List<Pair<String, List<List<String>>>> = emptyList()
    ): ByteArray {
        val sheets: List<Pair<String, List<List<String>>>> = listOf("密码清单" to table) + extraSheets
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun put(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }
            put("[Content_Types].xml", buildContentTypesXml(sheets.size))
            put("_rels/.rels", ROOT_RELS_XML)
            put("xl/workbook.xml", buildWorkbookXml(sheets.map { it.first }))
            put("xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sheets.size))
            put("xl/styles.xml", STYLES_XML)
            sheets.forEachIndexed { index, (_, rows) ->
                val xml = if (index == 0) buildSheetXml(rows) else buildGuideSheetXml(rows)
                put("xl/worksheets/sheet${index + 1}.xml", xml)
            }
        }
        return out.toByteArray()
    }

    private fun buildContentTypesXml(sheetCount: Int): String {
        val sb = StringBuilder(1024)
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
        sb.append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
        sb.append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
        sb.append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>")
        for (i in 1..sheetCount) {
            sb.append("<Override PartName=\"/xl/worksheets/sheet").append(i)
                .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>")
        }
        sb.append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>")
        sb.append("</Types>")
        return sb.toString()
    }

    private fun buildWorkbookXml(sheetNames: List<String>): String {
        val sb = StringBuilder(512)
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" ")
        sb.append("xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">")
        sb.append("<sheets>")
        sheetNames.forEachIndexed { index, name ->
            // sheet1 用 rId1；sheet2 之后跳过 rId2（styles），依次用 rId3、rId4…
            val relId = if (index == 0) 1 else index + 2
            sb.append("<sheet name=\"").append(escapeXml(name)).append("\" sheetId=\"").append(index + 1)
                .append("\" r:id=\"rId").append(relId).append("\"/>")
        }
        sb.append("</sheets></workbook>")
        return sb.toString()
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String {
        val sb = StringBuilder(1024)
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">")
        sb.append("<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>")
        sb.append("<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>")
        for (i in 2..sheetCount) {
            sb.append("<Relationship Id=\"rId").append(i + 1)
                .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet")
                .append(i).append(".xml\"/>")
        }
        sb.append("</Relationships>")
        return sb.toString()
    }

    /** 「填写说明」工作表：不冻结、不筛选，放宽第一列显示说明文字 */
    private fun buildGuideSheetXml(table: List<List<String>>): String {
        val sb = StringBuilder(4096)
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sb.append("<cols>")
        sb.append("<col min=\"1\" max=\"1\" width=\"100\" customWidth=\"1\"/>")
        sb.append("<col min=\"2\" max=\"2\" width=\"30\" customWidth=\"1\"/>")
        sb.append("</cols>")
        sb.append("<sheetData>")
        table.forEachIndexed { rowIndex, row ->
            val rowNum = rowIndex + 1
            sb.append("<row r=\"").append(rowNum).append("\">")
            row.forEachIndexed { colIndex, value ->
                val ref = colLetter(colIndex) + rowNum
                sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"")
                if (rowIndex == 0) sb.append(" s=\"1\"")
                sb.append("><is><t xml:space=\"preserve\">")
                sb.append(escapeXml(value))
                sb.append("</t></is></c>")
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun buildSheetXml(table: List<List<String>>): String {
        val sb = StringBuilder(8192)
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sb.append("<sheetViews><sheetView workbookViewId=\"0\">")
        sb.append("<pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/>")
        sb.append("</sheetView></sheetViews>")
        sb.append("<cols>")
        sb.append("<col min=\"1\" max=\"1\" width=\"24\" customWidth=\"1\"/>")
        sb.append("<col min=\"2\" max=\"2\" width=\"32\" customWidth=\"1\"/>")
        sb.append("<col min=\"3\" max=\"4\" width=\"28\" customWidth=\"1\"/>")
        sb.append("<col min=\"5\" max=\"5\" width=\"36\" customWidth=\"1\"/>")
        sb.append("<col min=\"6\" max=\"6\" width=\"14\" customWidth=\"1\"/>")
        sb.append("<col min=\"7\" max=\"9\" width=\"20\" customWidth=\"1\"/>")
        sb.append("</cols>")
        sb.append("<sheetData>")
        table.forEachIndexed { rowIndex, row ->
            val rowNum = rowIndex + 1
            sb.append("<row r=\"").append(rowNum).append("\">")
            row.forEachIndexed { colIndex, value ->
                val ref = colLetter(colIndex) + rowNum
                sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"")
                if (rowIndex == 0) sb.append(" s=\"1\"")
                sb.append("><is><t xml:space=\"preserve\">")
                sb.append(escapeXml(value))
                sb.append("</t></is></c>")
            }
            sb.append("</row>")
        }
        sb.append("</sheetData>")
        val lastCol = colLetter((table.firstOrNull()?.size ?: 1) - 1)
        sb.append("<autoFilter ref=\"A1:").append(lastCol).append(table.size).append("\"/>")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + n % 26))
            n = n / 26 - 1
        }
        return sb.toString()
    }

    private fun columnIndexFromRef(ref: String): Int {
        var idx = 0
        for (ch in ref) {
            if (ch.isLetter()) idx = idx * 26 + (ch.uppercaseChar() - 'A' + 1) else break
        }
        return (idx - 1).coerceAtLeast(0)
    }

    private fun escapeXml(value: String): String {
        val sb = StringBuilder(value.length + 16)
        for (ch in value) {
            when {
                ch == '&' -> sb.append("&amp;")
                ch == '<' -> sb.append("&lt;")
                ch == '>' -> sb.append("&gt;")
                ch == '"' -> sb.append("&quot;")
                ch == '\'' -> sb.append("&apos;")
                // XML 1.0 不允许的控制字符直接剔除，避免 Excel 报文件损坏
                ch.code < 0x20 && ch != '\t' && ch != '\n' && ch != '\r' -> Unit
                ch.code == 0xFFFE || ch.code == 0xFFFF -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    // ---------------- XLSX 读取 ----------------

    private fun decodeXlsx(bytes: ByteArray): List<List<String>> {
        val files = HashMap<String, ByteArray>()
        var total = 0
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var count = 0
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (++count > 300) throw PlainTableException("Excel 文件结构异常")
                    if (entry.isDirectory) continue
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    while (true) {
                        val read = zis.read(chunk)
                        if (read < 0) break
                        total += read
                        if (total > MAX_UNZIPPED) throw PlainTableException("Excel 文件内容过大")
                        buffer.write(chunk, 0, read)
                    }
                    files[entry.name.replace('\\', '/').removePrefix("/")] = buffer.toByteArray()
                }
            }
        }.getOrElse { e ->
            if (e is PlainTableException) throw e
            throw PlainTableException("无法读取 xlsx 文件，请确认文件未损坏，或另存为 .xlsx / .csv 后重试")
        }
        if (files.keys.none { it.startsWith("xl/") }) {
            throw PlainTableException("不是有效的 xlsx 文件，请另存为 .xlsx 或 .csv 后重试")
        }
        val shared = files.entries
            .firstOrNull { it.key.equals("xl/sharedStrings.xml", ignoreCase = true) }
            ?.value?.let { parseSharedStrings(it) }
            ?: emptyList()

        val sheetName = files.keys
            .filter { Regex("xl/worksheets/sheet\\d+\\.xml", RegexOption.IGNORE_CASE).matches(it) }
            .minByOrNull { it.substringAfterLast("sheet").substringBefore(".").toIntOrNull() ?: Int.MAX_VALUE }
            ?: throw PlainTableException("xlsx 文件中未找到工作表")

        return parseSheetXml(files.getValue(sheetName), shared)
    }

    /**
     * 用 SAX 流式解析工作表，不依赖 DOM 的 getElementsByTagName("*")。
     * 不同 Android 版本/ROM 的 DOM 实现行为存在差异，SAX 在 Android 上由系统原生提供且表现稳定。
     * isNamespaceAware=false，因此标签名统一取 qName 去掉前缀后的部分。
     */
    private fun parseSheetXml(bytes: ByteArray, shared: List<String>): List<List<String>> {
        val rows = ArrayList<List<String>>()
        try {
            val parser = newSaxParser()
            parser.parse(ByteArrayInputStream(bytes), object : DefaultHandler() {
                private var cells: ArrayList<String>? = null
                private var column = 0
                private var cellType = ""
                private val text = StringBuilder()
                private var capturing = false

                override fun startElement(uri: String, localName: String, qName: String, attrs: Attributes) {
                    when (qName.substringAfter(':')) {
                        "row" -> { cells = ArrayList(); column = 0 }
                        "c" -> {
                            val ref = attrs.getValue("r")
                            if (!ref.isNullOrEmpty()) column = columnIndexFromRef(ref)
                            cellType = attrs.getValue("t") ?: ""
                            text.setLength(0)
                            capturing = false
                        }
                        // inlineStr 的文本在 <t> 中，其余类型在 <v> 中
                        "t", "v" -> capturing = true
                    }
                }

                override fun characters(ch: CharArray, start: Int, length: Int) {
                    if (capturing) text.append(ch, start, length)
                }

                override fun endElement(uri: String, localName: String, qName: String) {
                    when (qName.substringAfter(':')) {
                        "t", "v" -> capturing = false
                        "c" -> {
                            val raw = text.toString()
                            val value = when (cellType) {
                                "s" -> raw.trim().toIntOrNull()?.let { shared.getOrNull(it) } ?: ""
                                "b" -> if (raw.trim() == "1") "TRUE" else "FALSE"
                                "e" -> ""
                                else -> raw
                            }
                            val row = cells
                            if (row != null) {
                                while (row.size < column) row.add("")
                                if (column < row.size) row[column] = value else row.add(value)
                                column++
                            }
                            text.setLength(0)
                        }
                        "row" -> { cells?.let { rows.add(it) }; cells = null }
                    }
                }
            })
        } catch (e: Exception) {
            throw PlainTableException("xlsx 工作表内容无法解析")
        }
        return rows
    }

    /** 共享字符串表（Excel / WPS 另存的 xlsx 常用），同样用 SAX 解析 */
    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val result = ArrayList<String>()
        return try {
            val parser = newSaxParser()
            parser.parse(ByteArrayInputStream(bytes), object : DefaultHandler() {
                private val text = StringBuilder()
                private var inSi = false
                private var capturing = false

                override fun startElement(uri: String, localName: String, qName: String, attrs: Attributes) {
                    when (qName.substringAfter(':')) {
                        "si" -> { inSi = true; text.setLength(0) }
                        "t" -> if (inSi) capturing = true
                    }
                }

                override fun characters(ch: CharArray, start: Int, length: Int) {
                    if (capturing) text.append(ch, start, length)
                }

                override fun endElement(uri: String, localName: String, qName: String) {
                    when (qName.substringAfter(':')) {
                        "t" -> capturing = false
                        "si" -> { result.add(text.toString()); text.setLength(0); inSi = false }
                    }
                }
            })
            result
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun newSaxParser() = SAXParserFactory.newInstance().apply {
        isNamespaceAware = false
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    }.newSAXParser()

    // ---------------- OOXML 固定模板 ----------------

    private const val ROOT_RELS_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
            "</Relationships>"

    private const val STYLES_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
            "<fonts count=\"2\">" +
            "<font><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
            "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
            "</fonts>" +
            "<fills count=\"2\">" +
            "<fill><patternFill patternType=\"none\"/></fill>" +
            "<fill><patternFill patternType=\"gray125\"/></fill>" +
            "</fills>" +
            "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
            "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
            "<cellXfs count=\"2\">" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
            "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>" +
            "</cellXfs>" +
            "</styleSheet>"
}
