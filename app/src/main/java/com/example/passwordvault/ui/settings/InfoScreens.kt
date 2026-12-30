package com.example.passwordvault.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.passwordvault.ui.components.NeonCard
import com.example.passwordvault.ui.components.VaultTopBar
import com.example.passwordvault.ui.theme.Cyan400
import com.example.passwordvault.ui.theme.Space900
import com.example.passwordvault.ui.theme.TextPrimary
import com.example.passwordvault.ui.theme.TextSecondary
import com.example.passwordvault.ui.theme.Warning400

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(containerColor = Space900, topBar = { VaultTopBar("关于", onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState())
        ) {
            NeonCard(highlight = true) {
                Text("密码保险箱", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("v1.0.0 · 纯本地加密密码管理器", color = Cyan400, fontSize = 14.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    "深空蓝 + 青蓝紫霓虹的卡通科技风界面，帮你在离线环境下安全地记录、搜索和备份账号密码。",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 20.sp
                )
            }
            Spacer(Modifier.height(16.dp))
            NeonCard {
                Text("使用提示", color = Cyan400, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "• 主密码和备份密码均无法找回，请牢记并妥善保存。\n" +
                        "• 建议定期导出加密备份，并将文件与密码分开保存。\n" +
                        "• 复制密码后会在设定时间自动清除剪贴板。\n" +
                        "• 应用进入后台超时会自动锁定，防止他人查看。",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 22.sp
                )
            }
        }
    }
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    Scaffold(containerColor = Space900, topBar = { VaultTopBar("隐私与安全", onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState())
        ) {
            NeonCard(highlight = true) {
                Text("本地存储说明", color = Cyan400, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "账号、密码、网址、备注均使用 AES-256-GCM 字段级加密后保存在本机 Room 数据库中；" +
                        "数据密钥 DEK 由主密码派生的 KEK 与 Android Keystore 不可导出密钥双重封装。" +
                        "本应用不申请网络权限，默认不收集、不上传、不共享任何用户数据。",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 21.sp
                )
            }
            Spacer(Modifier.height(16.dp))
            NeonCard {
                Text("生物识别与备份", color = Cyan400, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "生物识别模板由 Android 系统保存，应用不读取指纹或人脸数据；生物识别仅用于快速解锁。" +
                        "备份文件由用户主动导出并自行选择存放位置，使用独立备份密码加密，不默认导出明文 CSV。",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 21.sp
                )
            }
            Spacer(Modifier.height(16.dp))
            NeonCard {
                Text("已知限制", color = Warning400, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "• 忘记主密码或备份密码后无法找回本地加密数据。\n" +
                        "• 卸载应用会删除本地数据与密钥，请提前导出备份。\n" +
                        "• 本地加密无法防御已 root 设备、恶意软件或物理提取。\n" +
                        "• 部分定制系统可能限制应用自动清除剪贴板。",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 22.sp
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
