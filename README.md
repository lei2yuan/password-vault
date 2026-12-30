# 密码记录小工具 · Password Vault

一款面向 Android 的**纯本地、离线加密**密码管理器。所有账号密码均使用主密码派生的密钥做字段级 AES-256-GCM 加密后存入本机 Room 数据库，不联网、不上传、无服务器依赖。

---

## 📥 下载安装（APK 直接下载）

> **最新安装包就在本仓库的 [`apk/password-vault-debug.apk`](apk/password-vault-debug.apk)**，点下面的按钮即可下载到手机。

[![⬇️ 下载 Android 安装包（APK）](https://img.shields.io/badge/%E2%AC%87%EF%B8%8F%20%E4%B8%8B%E8%BD%BD%20APK%20%E5%AE%89%E8%A3%85%E5%8C%85-22.2%20MB-00C2FF?style=for-the-badge&logo=android&logoColor=white)](https://raw.githubusercontent.com/lei2yuan/password-vault/main/apk/password-vault-debug.apk)

| 项目 | 信息 |
|---|---|
| 文件名 | `password-vault-debug.apk` |
| 版本类型 | Debug 构建（可直接安装使用，无签名发布版限制） |
| 最低系统 | Android 8.0（API 26）及以上 |
| 大小 | 22,206,122 字节（约 21.2 MiB） |
| SHA-256 | `6dbbd3488221c473f7a751ea4c4a04db47e8187e0f0be62b52bd5b32d1c9fc51` |
| 下载直链 | https://raw.githubusercontent.com/lei2yuan/password-vault/main/apk/password-vault-debug.apk |
| 文件浏览页 | https://github.com/lei2yuan/password-vault/blob/main/apk/password-vault-debug.apk |

**手机安装提示**：用手机浏览器打开上方直链即可下载；安装时若提示"未知来源应用"，选择允许即可。覆盖安装**不会清除已有账号数据**。

---

## ✨ 功能一览

| 分类 | 功能 |
|---|---|
| 解锁与锁定 | 主密码解锁、指纹 / 生物识别解锁、后台与空闲自动锁定、自定义锁定时间 |
| 加密存储 | 主密码 PBKDF2 派生 KEK + Android Keystore 包裹 DEK + 字段级 AES-256-GCM（AAD 绑定条目与字段名） |
| 账号管理 | 新增 / 查看 / 编辑 / 收藏 / 移至回收站 / 彻底删除 / 回收站定时清理 |
| 查找 | 首页即时搜索、独立搜索页、分类胶囊筛选（含"未分类"）、按网站/账号/备注/分类匹配 |
| 密码工具 | 可配置长度与字符类型的随机密码生成器、一键复制账号/密码、剪贴板定时自动清除 |
| 分类 | 新建 / 重命名 / 上下排序 / 删除分类；分类管理为首页分类条右侧「管理」二级页 |
| 导入导出 | `.pvb` 加密备份导入导出；明文表格 CSV / XLSX 导入导出；**可下载标准导入模板** |
| 外观 | 暗色（深空蓝霓虹）/ 亮色（浅色清爽）手动切换并记住选择 |

## 🔐 安全设计

- **主密码不落盘**：主密码仅用于 PBKDF2WithHmacSHA256（310,000 次迭代）派生 KEK，验证后即丢弃。
- **密钥分层**：数据加密密钥（DEK）为 256 位安全随机数，分别由「主密码 KEK」「设备 Keystore」「生物识别 Keystore」三种方式包裹保存； unlock 时才在内存中解包。
- **字段级加密**：网站名称明文用于列表展示与内存搜索；账号、网址、密码、备注逐字段独立 AES-256-GCM 加密，AAD 绑定 `entryId:fieldName`，防止密文跨字段/跨条目挪移。
- **生物识别**：基于 Android BiometricPrompt，支持指纹与弱/强生物识别；可以只开启生物识别解锁，也可以与设备 Keystore 配合。
- **离线运行**：无需网络权限、无账号体系、无遥测。

详细设计见 [`04-安全与加密方案.md`](04-安全与加密方案.md)。

## 📷 界面预览

| 解锁页 | 首页列表 | 详情 |
|---|---|---|
| ![解锁页](design/01-unlock.png) | ![首页列表](design/02-home-list.png) | ![详情](design/03-detail.png) |

| 编辑页 | 设置页 | 密码生成器 |
|---|---|---|
| ![编辑页](design/04-editor.png) | ![设置页](design/05-settings.png) | ![密码生成器](design/08-password-generator.png) |

完整设计稿位于 [`design/`](design/)（共 13 张 PNG，含空状态、删除确认、分类管理、搜索结果、回收站、备份与流程图）。

## 🚀 快速上手

1. **首次打开**：设置主密码（请务必记牢，本应用不提供找回）。
2. **开启生物识别**（可选）：设置 → 安全 → 指纹 / 人脸解锁。
3. **添加账号**：首页右下角 `+`，填写网站名称、账号、密码、网址、备注，选择分类。
4. **整理分类**：首页分类胶囊条最右侧点「管理」，可新建、改名、排序、删除分类；删除分类不会删除账号，条目会移入「未分类」。
5. **批量导入**：
   - 进入「设置 → 备份与导入」；
   - 先点 **「下载导入模板（.xlsx）」**，按第 1 个工作表「密码清单」的 7 列填写（第 2 个工作表是填写说明，不必填）；
   - 选择填好的 `.xlsx` 或 `.csv` 导入，预览通过后再确认；空账号或空密码的行会被跳过。
   - 也支持从 Chrome / Bitwarden / 1Password 导出的 CSV 以及中文表头表格。
6. **备份**：同一页面可导出 `.pvb` 加密备份（需备份密码）或明文 `.xlsx` / `.csv`（明文导出有二次确认，请妥善保管）。
7. **切换外观**：设置 → 其他 → 外观模式 → 暗色 / 亮色。

## 🛠️ 从源码构建

需要 **JDK 17**、**Android SDK 36**（含 build-tools 36.1.0）、Gradle Wrapper（仓库已自带）。

```bash
# Windows 若项目路径含中文，可先映射盘符避免 KSP/测试类路径问题
subst X: "C:\path\to\password-vault"
cd X:

./gradlew test assembleDebug
```

产物位于 `app/build/outputs/apk/debug/app-debug.apk`。技术栈：Kotlin + Jetpack Compose (Material 3) + MVVM + Room + Hilt + Navigation Compose + DataStore/Flow + BiometricPrompt + kotlinx-serialization。

测试覆盖 8 个测试类、42 个用例（Debug + Release 共 84 项），包含加密、备份编解码、表格导入模板、锁定事件、头像索引与主题色板回归测试。

## 📚 项目文档

| 文档 | 内容 |
|---|---|
| [00-开发启动说明.md](00-开发启动说明.md) | 环境准备与启动流程 |
| [01-产品需求与功能清单.md](01-产品需求与功能清单.md) | 需求与功能范围 |
| [02-页面交互与状态说明.md](02-页面交互与状态说明.md) | 页面与交互状态 |
| [03-数据模型与数据库设计.md](03-数据模型与数据库设计.md) | Room 表结构与关系 |
| [04-安全与加密方案.md](04-安全与加密方案.md) | 密钥管理与加密细节 |
| [05-UI设计规范.md](05-UI设计规范.md) | 视觉规范与组件 |
| [06-技术架构与开发任务.md](06-技术架构与开发任务.md) | 架构与任务拆解 |
| [07-验收标准与测试用例.md](07-验收标准与测试用例.md) | 验收用例 |
| [08-交付说明与后续路线.md](08-交付说明与后续路线.md) | 交付与后续规划 |
| [09-交付说明与验收指引.md](09-交付说明与验收指引.md) | 真机验收记录与历次修复说明 |

## ⚠️ 已知限制

- 当前分发包为 **Debug 签名**；正式发布前建议改用自有 Release 签名密钥并混淆加固。
- 导入导出为**明文表格**时，文件本身不加密，请只在可信设备上操作并及时删除临时文件。
- 数据仅存本机，卸载应用或未备份即清除数据会导致账号无法恢复。
- 项目暂未附带开源许可证，仅供个人学习与本地使用。

---

需要反馈问题或功能建议，欢迎在 [Issues](https://github.com/lei2yuan/password-vault/issues) 中提出。
