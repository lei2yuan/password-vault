package com.example.passwordvault.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passwordvault.domain.model.PasswordEntry
import com.example.passwordvault.ui.components.EmptyStateView
import com.example.passwordvault.ui.components.VaultConfirmDialog
import com.example.passwordvault.ui.components.VaultTopBar
import com.example.passwordvault.ui.list.HomeViewModel
import com.example.passwordvault.ui.list.PasswordEntryCard
import com.example.passwordvault.ui.theme.Cyan400
import com.example.passwordvault.ui.theme.Space600
import com.example.passwordvault.ui.theme.Space900
import com.example.passwordvault.ui.theme.TextPrimary
import com.example.passwordvault.ui.theme.TextSecondary
import com.example.passwordvault.util.CopyField
import com.example.passwordvault.util.FileOpener
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onEditEntry: (String) -> Unit,
    queryHolder: SearchQueryHolder,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val query by queryHolder.query.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<PasswordEntry?>(null) }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val results = remember(state.entries, state.categories, tokens) {
        state.entries.filter { entry ->
            if (tokens.isEmpty()) return@filter false
            val categoryName = state.categories.firstOrNull { it.id == entry.categoryId }?.name
            val haystack = listOfNotNull(entry.title, entry.url, entry.username, entry.notes, categoryName)
                .joinToString(" ").lowercase()
            tokens.all { haystack.contains(it) }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Space900)
    ) {
        VaultTopBar(title = "搜索", onBack = {
            queryHolder.clear()
            onBack()
        })
        Column(Modifier.padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = queryHolder::set,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                placeholder = { Text("搜索网站、账号、备注或分类", color = TextSecondary, fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "搜索", tint = Cyan400) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = queryHolder::clear) {
                            Icon(Icons.Filled.Close, contentDescription = "清除搜索词", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Space600.copy(alpha = 0.5f),
                    unfocusedContainerColor = Space600.copy(alpha = 0.35f),
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = Cyan400,
                    focusedIndicatorColor = Cyan400,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )
            Spacer(Modifier.height(14.dp))
            if (tokens.isNotEmpty()) {
                Text("找到 ${results.size} 条结果", color = Cyan400, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
            }
        }

        if (tokens.isEmpty()) {
            EmptyStateView(
                title = "搜索你的密码",
                description = "支持搜索网站名称、账号、网址、备注和分类名称，多个关键词空格分隔",
                modifier = Modifier.weight(1f)
            )
        } else if (results.isEmpty()) {
            EmptyStateView(
                title = "未找到相关条目",
                description = "换个关键词试试，或清除当前搜索条件",
                buttonText = "清除搜索条件",
                onButtonClick = queryHolder::clear,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(results, key = { it.id }) { entry ->
                    PasswordEntryCard(
                        entry = entry,
                        query = query,
                        showPlainPassword = state.settings.passwordVisibleDefault,
                        onClick = { onOpenEntry(entry.id) },
                        onToggleFavorite = { viewModel.toggleFavorite(entry) },
                        onCopyUsername = { viewModel.copy(entry, CopyField.USERNAME, scope) },
                        onCopyPassword = { viewModel.copy(entry, CopyField.PASSWORD, scope) },
                        onOpenUrl = { FileOpener.openUrl(context, entry.url.orEmpty()) },
                        onEdit = { onEditEntry(entry.id) },
                        onDelete = { pendingDelete = entry },
                        canOpenUrl = com.example.passwordvault.domain.validator.EntryValidator.canOpenUrl(entry.url)
                    )
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    pendingDelete?.let { entry ->
        VaultConfirmDialog(
            title = "删除这条账号？",
            message = "删除后将移入回收站，保留 ${state.settings.trashRetentionDays} 天，可在回收站恢复。确定删除“${entry.title}”吗？",
            confirmText = "确认删除",
            onConfirm = {
                viewModel.moveToTrash(entry.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}
