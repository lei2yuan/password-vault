package com.example.passwordvault.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passwordvault.domain.validator.EntryValidator
import com.example.passwordvault.ui.components.DangerButton
import com.example.passwordvault.ui.components.FavoriteStar
import com.example.passwordvault.ui.components.GradientButton
import com.example.passwordvault.ui.components.LetterAvatar
import com.example.passwordvault.ui.components.NeonCard
import com.example.passwordvault.ui.components.SecondaryButton
import com.example.passwordvault.ui.components.VaultConfirmDialog
import com.example.passwordvault.ui.components.VaultTextField
import com.example.passwordvault.ui.components.VaultTopBar
import com.example.passwordvault.ui.theme.Cyan400
import com.example.passwordvault.ui.theme.Danger500
import com.example.passwordvault.ui.theme.Mint400
import com.example.passwordvault.ui.theme.NeonGradient
import com.example.passwordvault.ui.theme.Space600
import com.example.passwordvault.ui.theme.Space900
import com.example.passwordvault.ui.theme.TextPrimary
import com.example.passwordvault.ui.theme.TextSecondary
import com.example.passwordvault.util.CopyField
import com.example.passwordvault.util.DateTimeUtils
import com.example.passwordvault.util.FileOpener
import kotlinx.coroutines.launch

@Composable
fun DetailScreen(
    entryId: String,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onDeleted: () -> Unit,
    viewModel: DetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(entryId) { viewModel.reload() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }
    LaunchedEffect(state.deleted) {
        if (state.deleted) onDeleted()
    }

    Scaffold(
        containerColor = Space900,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            VaultTopBar(
                title = "账号详情",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { onEdit(entryId) }) {
                        Icon(Icons.Filled.Edit, contentDescription = "编辑", tint = Cyan400)
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "删除", tint = Danger500)
                    }
                }
            )
        }
    ) { padding ->
        val entry = state.entry
        if (state.isLoading) {
            Column(Modifier.fillMaxSize().padding(padding), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                androidx.compose.material3.CircularProgressIndicator(color = Cyan400)
            }
        } else if (entry == null) {
            Column(Modifier.fillMaxSize().padding(padding), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Text(state.error ?: "条目不存在", color = TextSecondary)
                Spacer(Modifier.height(16.dp))
                SecondaryButton("返回", onBack, modifier = Modifier.padding(horizontal = 40.dp))
            }
        } else {
            val canOpen = EntryValidator.canOpenUrl(entry.url)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(Modifier.height(14.dp))
                NeonCard(highlight = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LetterAvatar(entry.title, size = 58.dp)
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(entry.title, color = TextPrimary, fontSize = 20.sp,
                                fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            Text(entry.url ?: "未填写网址", color = Cyan400, fontSize = 12.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FavoriteStar(entry.isFavorite) { viewModel.toggleFavorite() }
                    }
                }
                Spacer(Modifier.height(14.dp))

                NeonCard {
                    DetailField(
                        label = "账号",
                        value = entry.username,
                        mono = false,
                        onCopy = { viewModel.copy(CopyField.USERNAME, scope) }
                    )
                    Spacer(Modifier.height(12.dp))
                    androidx.compose.material3.HorizontalDivider(color = Space600)
                    Spacer(Modifier.height(12.dp))
                    DetailField(
                        label = "密码",
                        value = if (state.passwordVisible) entry.password else "••••••••••••",
                        mono = true,
                        onCopy = { viewModel.copy(CopyField.PASSWORD, scope) },
                        trailingAction = {
                            IconButton(onClick = viewModel::togglePasswordVisible) {
                                Icon(
                                    if (state.passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (state.passwordVisible) "隐藏密码" else "显示密码",
                                    tint = Cyan400
                                )
                            }
                        }
                    )
                    Spacer(Modifier.height(12.dp))
                    androidx.compose.material3.HorizontalDivider(color = Space600)
                    Spacer(Modifier.height(12.dp))
                    DetailField(
                        label = "网址",
                        value = entry.url ?: "未填写",
                        mono = false,
                        onCopy = null
                    )
                }
                Spacer(Modifier.height(14.dp))

                NeonCard {
                    Row(Modifier.fillMaxWidth()) {
                        Text("分类", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(state.categoryName ?: "未分类", color = TextPrimary, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    androidx.compose.material3.HorizontalDivider(color = Space600)
                    Spacer(Modifier.height(12.dp))
                    Text("备注", color = TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(entry.notes ?: "无备注", color = TextPrimary, fontSize = 14.sp)
                    Spacer(Modifier.height(14.dp))
                    androidx.compose.material3.HorizontalDivider(color = Space600)
                    Spacer(Modifier.height(12.dp))
                    Text("创建时间：${DateTimeUtils.format(entry.createdAt)}", color = TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("更新时间：${DateTimeUtils.format(entry.updatedAt)}", color = TextSecondary, fontSize = 12.sp)
                }
                Spacer(Modifier.height(20.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.weight(1f)) {
                        SecondaryButton("打开网站", {
                            if (!FileOpener.openUrl(context, entry.url.orEmpty())) {
                                scope.launch { snackbarHostState.showSnackbar("网址无效，无法打开") }
                            }
                        }, enabled = canOpen)
                    }
                    Box(Modifier.weight(1f)) {
                        GradientButton("复制密码", { viewModel.copy(CopyField.PASSWORD, scope) }, brush = NeonGradient)
                    }
                }
                Spacer(Modifier.height(16.dp))
                DangerButton("删除此账号", { showDeleteDialog = true }, loading = state.isDeleting)
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    if (showDeleteDialog) {
        VaultConfirmDialog(
            title = "删除这条账号？",
            message = "删除后将移入回收站，保留 30 天，可在回收站恢复。确定删除“${state.entry?.title ?: ""}”的账号信息吗？",
            confirmText = "确认删除",
            loading = state.isDeleting,
            onConfirm = { viewModel.moveToTrash() },
            onDismiss = { showDeleteDialog = false }
        )
    }
}

@Composable
private fun DetailField(
    label: String,
    value: String,
    mono: Boolean,
    onCopy: (() -> Unit)?,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(label, color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                color = if (mono) Mint400 else TextPrimary,
                fontSize = 15.sp,
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.SansSerif,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailingAction?.invoke()
        if (onCopy != null) {
            IconButton(onClick = onCopy, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "复制$label", tint = Cyan400)
            }
        }
    }
}
