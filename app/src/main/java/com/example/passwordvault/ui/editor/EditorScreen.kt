package com.example.passwordvault.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passwordvault.ui.category.CategoryViewModel
import com.example.passwordvault.ui.components.DangerButton
import com.example.passwordvault.ui.components.GradientButton
import com.example.passwordvault.ui.components.NeonCard
import com.example.passwordvault.ui.components.SecondaryButton
import com.example.passwordvault.ui.components.VaultConfirmDialog
import com.example.passwordvault.ui.components.VaultTextField
import com.example.passwordvault.ui.components.VaultTopBar
import com.example.passwordvault.ui.theme.Cyan400
import com.example.passwordvault.ui.theme.NeonGradient
import com.example.passwordvault.ui.theme.Space600
import com.example.passwordvault.ui.theme.Space700
import com.example.passwordvault.ui.theme.Space900
import com.example.passwordvault.ui.theme.TextPrimary
import com.example.passwordvault.ui.theme.TextSecondary

@Composable
fun EditorScreen(
    entryId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onOpenGenerator: () -> Unit,
    viewModel: EditorViewModel = hiltViewModel(),
    categoryViewModel: CategoryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val catState by categoryViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }

    LaunchedEffect(state.saved) { if (state.saved) onSaved() }
    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeError()
        }
    }
    LaunchedEffect(catState.error) {
        // 分类快速新建错误由分类页展示，此处不打断用户输入
    }

    Scaffold(
        containerColor = Space900,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            VaultTopBar(
                title = if (entryId == null) "添加密码" else "编辑密码",
                onBack = {
                    if (state.hasUnsavedChanges) {
                        // 触发放弃修改弹窗：直接设置内部状态
                        viewModel.requestDiscardConfirm()
                    } else onBack()
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.height(12.dp))
            NeonCard {
                VaultTextField(state.title, viewModel::onTitleChange, "网站名称 *", error = state.titleError)
                Spacer(Modifier.height(12.dp))
                VaultTextField(
                    state.url, viewModel::onUrlChange, "网址",
                    placeholder = "example.com 或 https://example.com",
                    keyboardType = KeyboardType.Uri, error = state.urlError
                )
                Spacer(Modifier.height(12.dp))
                VaultTextField(state.username, viewModel::onUsernameChange, "账号 *", error = state.usernameError)
                Spacer(Modifier.height(12.dp))
                VaultTextField(
                    value = state.password,
                    onValueChange = viewModel::onPasswordChange,
                    label = "密码 *",
                    isPassword = true,
                    passwordVisible = state.passwordVisible,
                    onTogglePassword = viewModel::togglePasswordVisible,
                    error = state.passwordError,
                    trailing = {
                        TextButton(onClick = onOpenGenerator) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Cyan400,
                                modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("生成", color = Cyan400, fontSize = 13.sp)
                        }
                    }
                )
                Spacer(Modifier.height(16.dp))

                Text("分类", color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategorySelectChip("未分类", state.categoryId == null) { viewModel.onCategoryChange(null) }
                    catState.categories.forEach { category ->
                        CategorySelectChip(category.name, state.categoryId == category.id) {
                            viewModel.onCategoryChange(category.id)
                        }
                    }
                    CategorySelectChip("+ 新建", false) { showNewCategoryDialog = true }
                }
                Spacer(Modifier.height(14.dp))
                VaultTextField(
                    state.notes, viewModel::onNotesChange, "备注",
                    singleLine = false, maxLines = 5, error = state.notesError
                )
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("收藏置顶", color = TextPrimary, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Switch(checked = state.isFavorite, onCheckedChange = viewModel::onFavoriteChange)
                }
            }
            Spacer(Modifier.height(20.dp))
            GradientButton("保存", viewModel::requestSave, loading = state.isSaving, brush = NeonGradient)
            Spacer(Modifier.height(12.dp))
            SecondaryButton("取消", {
                if (state.hasUnsavedChanges) viewModel.requestDiscardConfirm() else onBack()
            })
            Spacer(Modifier.height(32.dp))
        }
    }

    if (state.showDuplicateDialog) {
        VaultConfirmDialog(
            title = "已存在相同条目",
            message = "已存在相同网站和账号，是否继续保存？",
            confirmText = "继续保存",
            danger = false,
            onConfirm = viewModel::confirmSaveAfterDuplicate,
            onDismiss = viewModel::dismissDuplicateDialog
        )
    }

    if (state.showDiscardDialog) {
        VaultConfirmDialog(
            title = "放弃修改？",
            message = "当前有未保存的内容，返回将丢失这些修改。",
            confirmText = "放弃修改",
            onConfirm = {
                viewModel.dismissDiscardDialog()
                onBack()
            },
            onDismiss = viewModel::dismissDiscardDialog
        )
    }

    if (showNewCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showNewCategoryDialog = false },
            containerColor = Space700,
            shape = RoundedCornerShape(22.dp),
            title = { Text("新建分类", color = TextPrimary, fontSize = 18.sp) },
            text = {
                VaultTextField(newCategoryName, { newCategoryName = it }, "分类名称（最多 20 字）")
            },
            confirmButton = {
                TextButton(onClick = {
                    categoryViewModel.quickCreateCategory(newCategoryName) { createdId ->
                        viewModel.onCategoryChange(createdId)
                        newCategoryName = ""
                        showNewCategoryDialog = false
                    }
                }) { Text("创建", color = Cyan400) }
            },
            dismissButton = {
                TextButton(onClick = { showNewCategoryDialog = false }) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun CategorySelectChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(999.dp))
            .then(if (selected) Modifier.background(NeonGradient, RoundedCornerShape(999.dp))
                  else Modifier.background(Space600.copy(alpha = 0.55f), RoundedCornerShape(999.dp)))
            .border(1.dp, if (selected) Cyan400 else Space600, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = if (selected) Color.White else TextSecondary,
            fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}
