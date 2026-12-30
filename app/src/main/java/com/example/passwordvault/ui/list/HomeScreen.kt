package com.example.passwordvault.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passwordvault.domain.model.PasswordEntry
import com.example.passwordvault.ui.components.EmptyStateView
import com.example.passwordvault.ui.components.InfoChip
import com.example.passwordvault.ui.components.VaultBottomNav
import com.example.passwordvault.ui.components.VaultConfirmDialog
import com.example.passwordvault.ui.components.VaultTab
import com.example.passwordvault.ui.search.SearchQueryHolder
import com.example.passwordvault.ui.theme.Cyan400
import com.example.passwordvault.ui.theme.NeonGradient
import com.example.passwordvault.ui.theme.Space600
import com.example.passwordvault.ui.theme.Space800
import com.example.passwordvault.ui.theme.Space900
import com.example.passwordvault.ui.theme.TextPrimary
import com.example.passwordvault.ui.theme.TextSecondary
import com.example.passwordvault.util.CopyField
import com.example.passwordvault.util.FileOpener
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onAddEntry: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onEditEntry: (String) -> Unit,
    onSelectTab: (VaultTab) -> Unit,
    onManageCategories: () -> Unit,
    searchQueryHolder: SearchQueryHolder,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<PasswordEntry?>(null) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }
    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        containerColor = Space900,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = { VaultBottomNav(VaultTab.HOME, onSelectTab) },
        floatingActionButton = {
            // 纯自定义圆形渐变按钮：避免 Material FAB 默认容器/阴影与渐变圆叠加产生偏心轮廓
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .shadow(
                        10.dp, CircleShape,
                        ambientColor = Cyan400.copy(alpha = 0.45f),
                        spotColor = Cyan400.copy(alpha = 0.45f)
                    )
                    .background(NeonGradient, CircleShape)
                    .clickable(onClick = onAddEntry),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = "新增账号",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Space900, Space800)))
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("我的密码", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                InfoChip("${state.entries.size} 条")
            }
            Spacer(Modifier.height(14.dp))

            // 搜索入口：点击进入独立搜索页，避免把敏感关键词放入导航参数
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Space600.copy(alpha = 0.55f))
                    .border(1.dp, Cyan400.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .clickable {
                        searchQueryHolder.clear()
                        onOpenSearch()
                    }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Search, contentDescription = "搜索", tint = Cyan400)
                    Spacer(Modifier.width(12.dp))
                    Text("搜索网站、账号或备注", color = TextSecondary, fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryChip("全部", state.selectedCategoryId == null) { viewModel.selectCategory(null) }
                    state.categories.forEach { category ->
                        CategoryChip(category.name, state.selectedCategoryId == category.id) {
                            viewModel.selectCategory(category.id)
                        }
                    }
                    if (state.hasUncategorized) {
                        CategoryChip(
                            "未分类",
                            state.selectedCategoryId == HomeViewModel.UNCATEGORIZED_ID
                        ) {
                            viewModel.selectCategory(HomeViewModel.UNCATEGORIZED_ID)
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                // 固定显示的「管理」入口：不随分类标签横向滚动，点进分类管理二级页
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Space600.copy(alpha = 0.6f))
                        .border(1.dp, Cyan400.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                        .clickable(onClick = onManageCategories)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Folder,
                            contentDescription = "管理分类",
                            tint = Cyan400,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("管理", color = Cyan400, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            if (state.entries.isEmpty()) {
                if (state.selectedCategoryId == null) {
                    EmptyStateView(
                        title = "还没有密码条目",
                        description = "点击右下角按钮，保存你的第一个账号",
                        buttonText = "新增账号",
                        onButtonClick = onAddEntry,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    EmptyStateView(
                        title = "当前分类下暂无条目",
                        description = "可以切换其他分类，或新增一条账号",
                        buttonText = "清除筛选",
                        onButtonClick = { viewModel.selectCategory(null) },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.entries, key = { it.id }) { entry ->
                        PasswordEntryCard(
                            entry = entry,
                            showPlainPassword = state.settings.passwordVisibleDefault,
                            onClick = { onOpenEntry(entry.id) },
                            onToggleFavorite = { viewModel.toggleFavorite(entry) },
                            onCopyUsername = {
                                scope.launch {
                                    viewModel.copy(entry, CopyField.USERNAME, scope)
                                    snackbarHostState.showSnackbar("账号已复制")
                                }
                            },
                            onCopyPassword = {
                                scope.launch {
                                    viewModel.copy(entry, CopyField.PASSWORD, scope)
                                }
                            },
                            onOpenUrl = {
                                if (!FileOpener.openUrl(context, entry.url.orEmpty())) {
                                    scope.launch { snackbarHostState.showSnackbar("无法打开该网址，请检查格式") }
                                }
                            },
                            onEdit = { onEditEntry(entry.id) },
                            onDelete = { pendingDelete = entry },
                            canOpenUrl = com.example.passwordvault.domain.validator.EntryValidator.canOpenUrl(entry.url)
                        )
                    }
                }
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

@Composable
private fun CategoryChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(999.dp))
            .then(if (selected) Modifier.background(NeonGradient, RoundedCornerShape(999.dp))
                  else Modifier.background(Space600.copy(alpha = 0.6f), RoundedCornerShape(999.dp)))
            .border(1.dp, if (selected) Cyan400 else Space600, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (selected) androidx.compose.ui.graphics.Color.White else TextSecondary,
            fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}
