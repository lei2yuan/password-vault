package com.example.passwordvault.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.passwordvault.ui.theme.Blue500
import com.example.passwordvault.ui.theme.Cyan400
import com.example.passwordvault.ui.theme.Danger500
import com.example.passwordvault.ui.theme.DangerGradient
import com.example.passwordvault.ui.theme.Mint400
import com.example.passwordvault.ui.theme.NeonGradient
import com.example.passwordvault.ui.theme.NeonGradientHorizontal
import com.example.passwordvault.ui.theme.Purple500
import com.example.passwordvault.ui.theme.Space500
import com.example.passwordvault.ui.theme.Space600
import com.example.passwordvault.ui.theme.Space700
import com.example.passwordvault.ui.theme.Space800
import com.example.passwordvault.ui.theme.TextPrimary
import com.example.passwordvault.ui.theme.TextSecondary
import com.example.passwordvault.ui.theme.Violet400
import com.example.passwordvault.ui.theme.Warning400

val CardShape = RoundedCornerShape(22.dp)
val InputShape = RoundedCornerShape(14.dp)
val ButtonShape = RoundedCornerShape(18.dp)

/**
 * 青蓝紫霓虹描边卡片。
 * 必须使用 Column 而非 Box：Box 会让卡片内的多个子项全部重叠在左上角，
 * Column 保证表单行、设置项、说明文字按纵向依次排列。
 */
@Composable
fun NeonCard(
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(CardShape)
            .background(Space700)
            .border(
                width = if (highlight) 2.dp else 1.2.dp,
                brush = if (highlight) NeonGradientHorizontal else NeonGradient,
                shape = CardShape
            )
            .padding(16.dp),
        verticalArrangement = verticalArrangement,
        horizontalAlignment = horizontalAlignment,
        content = content
    )
}

/** 主操作渐变按钮 */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    brush: Brush = NeonGradient,
    loading: Boolean = false,
    height: Dp = 52.dp,
    icon: @Composable (() -> Unit)? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = ButtonShape,
        contentPadding = PaddingValues(horizontal = 20.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(brush = brush, shape = ButtonShape, alpha = if (enabled && !loading) 1f else 0.4f),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, disabledContainerColor = Color.Transparent)
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
        } else {
            if (icon != null) {
                icon()
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1)
        }
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape,
        modifier = modifier.fillMaxWidth().height(50.dp)
            .border(1.2.dp, Cyan400, ButtonShape),
        colors = ButtonDefaults.buttonColors(containerColor = Space600.copy(alpha = 0.45f))
    ) {
        Text(text, color = Cyan400, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun DangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = ButtonShape,
        modifier = modifier
            .background(DangerGradient, ButtonShape)
            .height(50.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, disabledContainerColor = Color.Transparent)
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
            Text(text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** 统一输入框：标签、错误提示、密码显隐与键盘类型 */
@Composable
fun VaultTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 5,
    trailing: @Composable (() -> Unit)? = null,
    enabled: Boolean = true
) {
    Column(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label, color = TextSecondary, fontSize = 13.sp) },
            placeholder = placeholder?.let { { Text(it, color = TextSecondary.copy(alpha = 0.6f), fontSize = 14.sp) } },
            modifier = Modifier.fillMaxWidth(),
            singleLine = singleLine,
            maxLines = maxLines,
            enabled = enabled,
            shape = InputShape,
            visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (isPassword) KeyboardType.Password else keyboardType),
            trailingIcon = when {
                isPassword && onTogglePassword != null -> {
                    {
                        IconButton(onClick = onTogglePassword) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                                tint = Cyan400
                            )
                        }
                    }
                }
                trailing != null -> { { trailing() } }
                else -> null
            },
            isError = error != null,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Space600.copy(alpha = 0.5f),
                unfocusedContainerColor = Space600.copy(alpha = 0.35f),
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = Cyan400,
                focusedIndicatorColor = Cyan400,
                unfocusedIndicatorColor = Space500,
                errorIndicatorColor = Danger500,
                focusedLabelColor = Cyan400,
                unfocusedLabelColor = TextSecondary,
                errorLabelColor = Danger500
            )
        )
        if (error != null) {
            Text(
                text = error,
                color = if (error.contains("可能")) Warning400 else Danger500,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp)
            )
        }
    }
}

@Composable
fun VaultTopBar(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .background(Space800)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = TextPrimary)
        }
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center
        )
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

enum class VaultTab(val label: String) {
    HOME("密码"), SETTINGS("设置")
}

@Composable
fun VaultBottomNav(selected: VaultTab, onSelect: (VaultTab) -> Unit) {
    NavigationBar(
        containerColor = Space800,
        contentColor = TextSecondary,
        tonalElevation = 0.dp
    ) {
        VaultTab.entries.forEach { tab ->
            val icon = when (tab) {
                VaultTab.HOME -> Icons.Filled.Key
                VaultTab.SETTINGS -> Icons.Filled.Settings
            }
            NavigationBarItem(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                icon = { Icon(icon, contentDescription = tab.label) },
                label = { Text(tab.label, fontSize = 12.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Cyan400,
                    selectedTextColor = Cyan400,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                    indicatorColor = Space600
                )
            )
        }
    }
}

/**
 * 卡通科技风机器人吉祥物，纯 Compose 矢量绘制。
 * 所有坐标直接按画布实际像素等比换算，不使用 translate/scale 变换，
 * 避免不同屏幕密度下图形偏移到左上角。
 */
@Composable
fun RobotMascot(modifier: Modifier = Modifier, size: Dp = 180.dp, happy: Boolean = true) {
    // DrawScope 不是 Composable 上下文，先把随主题变化的颜色读到局部变量再绘制
    val neonCyan = Cyan400
    val neonViolet = Violet400
    val neonBlue = Blue500
    val neonMint = Mint400
    val mutedText = TextSecondary
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 200f
        fun px(v: Float) = v * s
        fun pt(x: Float, y: Float) = Offset(px(x), px(y))
        fun wh(w: Float, h: Float) = Size(px(w), px(h))
        fun cr(r: Float) = CornerRadius(px(r))
        val shell = Color(0xFFC9D9F5)
        val shellLight = Color(0xFFDDE8FF)
        val shellDark = Color(0xFF9FB6E0)

        // 霓虹光环
        drawCircle(color = neonCyan.copy(alpha = 0.12f), radius = px(88f), center = pt(100f, 100f))
        // 天线
        drawLine(shellDark, pt(68f, 52f), pt(56f, 28f), strokeWidth = px(4f), cap = StrokeCap.Round)
        drawLine(shellDark, pt(132f, 52f), pt(144f, 28f), strokeWidth = px(4f), cap = StrokeCap.Round)
        drawCircle(neonViolet, radius = px(7f), center = pt(55f, 25f))
        drawCircle(neonCyan, radius = px(7f), center = pt(145f, 25f))
        // 手臂
        drawRoundRect(shellDark, topLeft = pt(26f, 134f), size = wh(24f, 44f), cornerRadius = cr(12f))
        drawRoundRect(shellDark, topLeft = pt(150f, 134f), size = wh(24f, 44f), cornerRadius = cr(12f))
        // 身体
        drawRoundRect(shell, topLeft = pt(52f, 128f), size = wh(96f, 62f), cornerRadius = cr(22f))
        drawRoundRect(neonBlue, topLeft = pt(74f, 146f), size = wh(52f, 20f), cornerRadius = cr(8f))
        drawCircle(neonMint, radius = px(5f), center = pt(100f, 156f))
        // 头部
        drawRoundRect(shellLight, topLeft = pt(34f, 42f), size = wh(132f, 92f), cornerRadius = cr(34f))
        // 面部屏幕
        drawRoundRect(Color(0xFF0B1736), topLeft = pt(46f, 54f), size = wh(108f, 68f), cornerRadius = cr(26f))
        drawRoundRect(neonCyan, topLeft = pt(46f, 54f), size = wh(108f, 68f), cornerRadius = cr(26f),
            style = Stroke(width = px(2.5f)))
        // 耳朵
        drawRoundRect(neonCyan, topLeft = pt(24f, 72f), size = wh(12f, 32f), cornerRadius = cr(6f))
        drawRoundRect(neonViolet, topLeft = pt(164f, 72f), size = wh(12f, 32f), cornerRadius = cr(6f))
        // 发光眼睛
        drawCircle(neonCyan.copy(alpha = 0.25f), radius = px(15f), center = pt(76f, 84f))
        drawCircle(neonCyan.copy(alpha = 0.25f), radius = px(15f), center = pt(124f, 84f))
        drawCircle(neonCyan, radius = px(9f), center = pt(76f, 84f))
        drawCircle(neonCyan, radius = px(9f), center = pt(124f, 84f))
        // 微笑
        val smile = Path().apply {
            moveTo(px(88f), px(104f))
            quadraticTo(px(100f), px(116f), px(112f), px(104f))
        }
        drawPath(smile, if (happy) neonMint else mutedText,
            style = Stroke(width = px(3.5f), cap = StrokeCap.Round))
    }
}

@Composable
fun EmptyStateView(
    title: String,
    description: String,
    buttonText: String? = null,
    onButtonClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        RobotMascot(size = 190.dp)
        Spacer(Modifier.height(20.dp))
        Text(title, color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(description, color = TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center)
        if (buttonText != null && onButtonClick != null) {
            Spacer(Modifier.height(24.dp))
            GradientButton(buttonText, onButtonClick, modifier = Modifier.width(200.dp))
        }
    }
}

@Composable
fun VaultConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "确认",
    dismissText: String = "取消",
    danger: Boolean = true,
    loading: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        containerColor = Space700,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        shape = CardShape,
        title = { Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold) },
        text = { Text(message, fontSize = 14.sp) },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !loading,
                colors = ButtonDefaults.textButtonColors(contentColor = if (danger) Danger500 else Cyan400)) {
                if (loading) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = if (danger) Danger500 else Cyan400, strokeWidth = 2.dp)
                } else {
                    Text(confirmText, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !loading) {
                Text(dismissText, color = TextSecondary)
            }
        }
    )
}

/** 搜索关键词高亮：空格分词 AND 匹配，大小写不敏感 */
@Composable
fun HighlightedText(text: String, query: String, modifier: Modifier = Modifier) {
    val tokens = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val annotated = buildAnnotatedString {
        if (tokens.isEmpty()) {
            append(text)
            return@buildAnnotatedString
        }
        val lower = text.lowercase()
        val ranges = mutableListOf<IntRange>()
        tokens.forEach { token ->
            var start = lower.indexOf(token.lowercase())
            while (start >= 0) {
                ranges.add(start until (start + token.length))
                start = lower.indexOf(token.lowercase(), start + token.length)
            }
        }
        val merged = ranges.sortedBy { it.first }.fold(mutableListOf<IntRange>()) { acc, range ->
            val last = acc.lastOrNull()
            if (last != null && range.first <= last.last + 1) {
                acc[acc.lastIndex] = last.first..maxOf(last.last, range.last)
            } else {
                acc.add(range)
            }
            acc
        }
        var cursor = 0
        merged.forEach { range ->
            if (range.first > cursor) append(text.substring(cursor, range.first))
            withStyle(SpanStyle(background = Warning400.copy(alpha = 0.32f), color = TextPrimary)) {
                append(text.substring(range))
            }
            cursor = range.last + 1
        }
        if (cursor < text.length) append(text.substring(cursor))
    }
    Text(text = annotated, modifier = modifier)
}

/** 按标题稳定计算头像色块索引；floorMod 保证负 hashCode 也落在 [0, size) */
internal fun avatarColorIndex(title: String, size: Int): Int = Math.floorMod(title.hashCode(), size)

/** 网站首字母色块：按名称稳定分配颜色 */
@Composable
fun LetterAvatar(title: String, size: Dp = 50.dp) {
    val palette = listOf(Cyan400, Blue500, Violet400, Mint400, Warning400, Purple500)
    val color = palette[avatarColorIndex(title, palette.size)]
    val initial = title.trim().take(1).ifEmpty { "?" }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.2f))
            .border(1.dp, color, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(initial.uppercase(), color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun FavoriteStar(isFavorite: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle, modifier = Modifier.size(40.dp)) {
        Icon(
            imageVector = Icons.Filled.Favorite,
            contentDescription = if (isFavorite) "取消收藏" else "收藏",
            tint = if (isFavorite) Warning400 else TextSecondary.copy(alpha = 0.45f)
        )
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        color = Cyan400,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    )
}

@Composable
fun VaultSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    leadingIcon: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, color = TextSecondary, fontSize = 12.sp)
        }
        androidx.compose.material3.Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
fun InfoChip(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Space600)
            .border(1.dp, Cyan400.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(text, color = Cyan400, fontSize = 12.sp)
    }
}

@Composable
fun LockIconBadge() {
    Box(
        modifier = Modifier.size(36.dp).clip(CircleShape).background(Cyan400.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Filled.Lock, contentDescription = null, tint = Cyan400, modifier = Modifier.size(20.dp))
    }
}
