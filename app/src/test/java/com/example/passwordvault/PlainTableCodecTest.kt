package com.example.passwordvault

import com.example.passwordvault.data.transfer.PlainEntryRow
import com.example.passwordvault.data.transfer.PlainTableCodec
import com.example.passwordvault.data.transfer.PlainTableException
import com.example.passwordvault.data.transfer.TableFormat
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class PlainTableCodecTest {

    private val sampleRows = listOf(
        PlainEntryRow(
            title = "GitHub",
            url = "https://github.com/login",
            username = "alice@example.com",
            password = "P@ss,w0rd\"with\"quote",
            notes = "第一行\n第二行, 带逗号",
            categoryName = "工作",
            favorite = true,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_100_000_000L
        ),
        PlainEntryRow(
            title = "淘宝",
            url = "https://www.taobao.com",
            username = "13800000000",
            password = "  spaces kept  ",
            notes = null,
            categoryName = null,
            favorite = false,
            createdAt = 1_700_000_000_000L,
            updatedAt = null
        )
    )

    @Test
    fun csv_roundTrip_preservesAllFields() {
        val bytes = PlainTableCodec.encode(sampleRows, TableFormat.CSV)
        // UTF-8 BOM，便于 Excel 直接打开中文不乱码
        assertThat(bytes.take(3)).containsExactly(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        val parsed = PlainTableCodec.decode(bytes)
        assertThat(parsed.rows).hasSize(2)
        val first = parsed.rows[0]
        assertThat(first.title).isEqualTo("GitHub")
        assertThat(first.url).isEqualTo("https://github.com/login")
        assertThat(first.username).isEqualTo("alice@example.com")
        assertThat(first.password).isEqualTo("P@ss,w0rd\"with\"quote")
        assertThat(first.notes).isEqualTo("第一行\n第二行, 带逗号")
        assertThat(first.categoryName).isEqualTo("工作")
        assertThat(first.favorite).isTrue()
        assertThat(first.createdAt).isEqualTo(1_700_000_000_000L)
        assertThat(first.updatedAt).isEqualTo(1_700_100_000_000L)
        val second = parsed.rows[1]
        assertThat(second.password).isEqualTo("  spaces kept  ")
        assertThat(second.notes).isNull()
        assertThat(second.categoryName).isNull()
        assertThat(second.favorite).isFalse()
        assertThat(second.updatedAt).isNull()
    }

    @Test
    fun xlsx_roundTrip_preservesAllFields() {
        val bytes = PlainTableCodec.encode(sampleRows, TableFormat.XLSX)
        // zip 魔数 PK
        assertThat(bytes[0]).isEqualTo(0x50.toByte())
        assertThat(bytes[1]).isEqualTo(0x4B.toByte())
        val parsed = PlainTableCodec.decode(bytes)
        assertThat(parsed.rows).hasSize(2)
        assertThat(parsed.rows[0]).isEqualTo(sampleRows[0])
        assertThat(parsed.rows[1]).isEqualTo(sampleRows[1])
    }

    @Test
    fun chromePasswordCsv_isRecognized() {
        val csv = "name,url,username,password,note\n" +
            "Google,https://accounts.google.com,bob@example.com,secret123,日常邮箱\n" +
            "GitHub,github.com,bob,ghPass!,\"工作, 代码\"\n"
        val parsed = PlainTableCodec.decode(csv.toByteArray())
        assertThat(parsed.rows).hasSize(2)
        assertThat(parsed.rows[0].title).isEqualTo("Google")
        assertThat(parsed.rows[0].url).isEqualTo("https://accounts.google.com")
        assertThat(parsed.rows[0].username).isEqualTo("bob@example.com")
        assertThat(parsed.rows[0].password).isEqualTo("secret123")
        assertThat(parsed.rows[0].notes).isEqualTo("日常邮箱")
        assertThat(parsed.rows[1].url).isEqualTo("https://github.com")
        assertThat(parsed.rows[1].notes).isEqualTo("工作, 代码")
    }

    @Test
    fun chineseHeadersWithoutUrl_areRecognized() {
        val csv = "网站名称,账号,密码,分类\n网易邮箱,user@163.com,pass123,社交\nQQ,10001,qwerty,社交\n"
        val parsed = PlainTableCodec.decode(csv.toByteArray())
        assertThat(parsed.rows).hasSize(2)
        assertThat(parsed.rows[0].title).isEqualTo("网易邮箱")
        assertThat(parsed.rows[0].url).isNull()
        assertThat(parsed.rows[0].categoryName).isEqualTo("社交")
    }

    @Test
    fun bitwardenCsv_isRecognized() {
        val csv = "folder,favorite,type,name,notes,fields,reprompt,login_uri,login_username,login_password,login_totp\n" +
            "金融,1,login,招商银行,工资卡,,0,https://cmbchina.com,carduser,paypass,\n"
        val parsed = PlainTableCodec.decode(csv.toByteArray())
        assertThat(parsed.rows).hasSize(1)
        val row = parsed.rows[0]
        assertThat(row.title).isEqualTo("招商银行")
        assertThat(row.categoryName).isEqualTo("金融")
        assertThat(row.favorite).isTrue()
        assertThat(row.url).isEqualTo("https://cmbchina.com")
        assertThat(row.username).isEqualTo("carduser")
        assertThat(row.password).isEqualTo("paypass")
    }

    @Test
    fun gbkEncodedCsv_isDecoded() {
        val csv = "网站,账号,密码\r\n百度,zhangsan,abc123\r\n"
        val bytes = csv.toByteArray(Charset.forName("GBK"))
        val parsed = PlainTableCodec.decode(bytes)
        assertThat(parsed.rows).hasSize(1)
        assertThat(parsed.rows[0].title).isEqualTo("百度")
        assertThat(parsed.rows[0].username).isEqualTo("zhangsan")
    }

    @Test
    fun headerlessThreeColumns_fallBackToPositional() {
        val csv = "淘宝,user1,pass1,备注一\n京东,user2,pass2\n"
        val parsed = PlainTableCodec.decode(csv.toByteArray())
        assertThat(parsed.rows).hasSize(2)
        assertThat(parsed.rows[0].title).isEqualTo("淘宝")
        assertThat(parsed.rows[0].password).isEqualTo("pass1")
        assertThat(parsed.rows[0].notes).isEqualTo("备注一")
        assertThat(parsed.rows[1].notes).isNull()
    }

    @Test
    fun invalidRows_areCountedAndSkipped() {
        val csv = "网站名称,账号,密码\n" +
            "有效行,user,pass\n" +
            "缺密码,user,\n" +
            "缺账号,,pass\n" +
            ",user2,pass2\n" +
            "超长,user3," + "a".repeat(501) + "\n"
        val parsed = PlainTableCodec.decode(csv.toByteArray())
        assertThat(parsed.rows).hasSize(2)
        assertThat(parsed.ignoredRows).isEqualTo(3)
        assertThat(parsed.totalRows).isEqualTo(5)
        // 网站名称为空时用账号兜底，不会丢数据
        assertThat(parsed.rows[1].title).isEqualTo("导入账号")
    }

    @Test
    fun tabSeparatedTxt_isSupported() {
        val text = "网站名称\t账号\t密码\n微博\tweibo_user\twbpass\n"
        val parsed = PlainTableCodec.decode(text.toByteArray())
        assertThat(parsed.rows).hasSize(1)
        assertThat(parsed.rows[0].title).isEqualTo("微博")
        assertThat(parsed.rows[0].username).isEqualTo("weibo_user")
    }

    @Test
    fun missingPasswordColumn_throwsFriendlyError() {
        val csv = "网站名称,账号,备注\nA,user,note\n"
        val ex = assertThrows(PlainTableException::class.java) {
            PlainTableCodec.decode(csv.toByteArray())
        }
        assertThat(ex.message).contains("密码")
    }

    @Test
    fun headerOnlyTable_throws() {
        val csv = "网站名称,账号,密码\n"
        val ex = assertThrows(PlainTableException::class.java) {
            PlainTableCodec.decode(csv.toByteArray())
        }
        assertThat(ex.message).contains("没有数据行")
    }

    @Test
    fun corruptXlsx_throwsFriendlyError() {
        val fakeZip = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x00, 0x01, 0x02)
        val ex = assertThrows(PlainTableException::class.java) {
            PlainTableCodec.decode(fakeZip)
        }
        assertThat(ex.message).contains("xlsx")
    }

    @Test
    fun xlsxWithGuideSheet_readsDataRowsFromFirstSheet() {
        // 复现「数据表 + 说明表」双工作表、且第一表含数据行的真实导入场景
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(PlainTableCodec.buildImportTemplate())).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entries[entry.name] = zis.readBytes()
            }
        }
        ZipInputStream(ByteArrayInputStream(PlainTableCodec.encode(sampleRows, TableFormat.XLSX))).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.name == "xl/worksheets/sheet1.xml") {
                    entries[entry.name] = zis.readBytes()
                    break
                }
            }
        }
        val merged = ByteArrayOutputStream()
        ZipOutputStream(merged).use { zos ->
            entries.forEach { (name, bytes) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        val parsed = PlainTableCodec.decode(merged.toByteArray())
        assertThat(parsed.rows).hasSize(2)
        assertThat(parsed.rows[0].title).isEqualTo("GitHub")
        assertThat(parsed.rows[1].title).isEqualTo("淘宝")
    }

    @Test
    fun importTemplate_hasHeaderAndGuideSheet_andIsReadable() {
        val bytes = PlainTableCodec.buildImportTemplate()
        val entries = LinkedHashMap<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
            }
        }
        assertThat(entries.keys).contains("xl/worksheets/sheet1.xml")
        assertThat(entries.keys).contains("xl/worksheets/sheet2.xml")
        val sheet1 = entries.getValue("xl/worksheets/sheet1.xml")
        PlainTableCodec.TEMPLATE_HEADERS.forEach { header ->
            assertThat(sheet1).contains(header)
        }
        val workbook = entries.getValue("xl/workbook.xml")
        assertThat(workbook).contains("密码清单")
        assertThat(workbook).contains("填写说明")
        // 模板只有表头没有数据行：直接导入应给出明确提示，同时证明读取的是第 1 个工作表而非说明页
        val ex = assertThrows(PlainTableException::class.java) { PlainTableCodec.decode(bytes) }
        assertThat(ex.message).contains("没有数据行")
    }
}
