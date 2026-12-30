package com.example.passwordvault.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.passwordvault.domain.model.PasswordEntry
import com.example.passwordvault.ui.components.CardShape
import com.example.passwordvault.ui.components.FavoriteStar
import com.example.passwordvault.ui.components.HighlightedText
import com.example.passwordvault.ui.components.LetterAvatar
import com.example.passwordvault.ui.theme.Cyan400
import com.example.passwordvault.ui.theme.Danger500
import com.example.passwordvault.ui.theme.Space500
import com.example.passwordvault.ui.theme.Space700
import com.example.passwordvault.ui.theme.TextPrimary
import com.example.passwordvault.ui.theme.TextSecondary

/** 首页/搜索结果共用的密码卡片 */
@Composable
fun PasswordEntryCard(
    entry: PasswordEntry,
    modifier: Modifier = Modifier,
    query: String = "",
    showPlainPassword: Boolean = false,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCopyUsername: () -> Unit,
    onCopyPassword: () -> Unit,
    onOpenUrl: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    canOpenUrl: Boolean = false
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Space700)
            .border(1.dp, Space500, CardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LetterAvatar(entry.title, size = 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            HighlightedText(
                text = entry.title,
                query = query,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(2.dp))
            HighlightedText(
                text = entry.username,
                query = query,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (showPlainPassword) entry.password else "••••••••",
                color = Cyan400,
                fontSize = 12.sp,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FavoriteStar(entry.isFavorite, onToggleFavorite)
        Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.MoreVert, contentDescription = "更多操作", tint = TextSecondary)
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = Space700
            ) {
                DropdownMenuItem(
                    text = { Text("编辑", color = TextPrimary) },
                    leadingIcon = { Icon(Icons.Filled.Edit, null, tint = Cyan400) },
                    onClick = { menuExpanded = false; onEdit() }
                )
                DropdownMenuItem(
                    text = { Text("复制账号", color = TextPrimary) },
                    onClick = { menuExpanded = false; onCopyUsername() }
                )
                DropdownMenuItem(
                    text = { Text("复制密码", color = TextPrimary) },
                    onClick = { menuExpanded = false; onCopyPassword() }
                )
                if (canOpenUrl) {
                    DropdownMenuItem(
                        text = { Text("打开网站", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.Filled.Link, null, tint = Cyan400) },
                        onClick = { menuExpanded = false; onOpenUrl() }
                    )
                }
                DropdownMenuItem(
                    text = { Text("删除", color = Danger500) },
                    onClick = { menuExpanded = false; onDelete() }
                )
            }
        }
    }
}
