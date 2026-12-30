package com.example.passwordvault.ui.category

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passwordvault.ui.components.CardShape
import com.example.passwordvault.ui.components.VaultConfirmDialog
import com.example.passwordvault.ui.components.VaultTextField
import com.example.passwordvault.ui.components.VaultTopBar
import com.example.passwordvault.ui.theme.Cyan400
import com.example.passwordvault.ui.theme.Danger500
import com.example.passwordvault.ui.theme.NeonGradient
import com.example.passwordvault.ui.theme.Space500
import com.example.passwordvault.ui.theme.Space700
import com.example.passwordvault.ui.theme.Space900
import com.example.passwordvault.ui.theme.TextPrimary
import com.example.passwordvault.ui.theme.TextSecondary

@Composable
fun CategoryScreen(
    onBack: () -> Unit,
    viewModel: CategoryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }
    LaunchedEffect(state.error) {
        // 弹窗内的错误在下方内联显示，避免被 Snackbar 遮挡
    }

    Scaffold(
        containerColor = Space900,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { VaultTopBar("分类管理", onBack) },
        floatingActionButton = {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .shadow(
                        10.dp, CircleShape,
                        ambientColor = Cyan400.copy(alpha = 0.45f),
                        spotColor = Cyan400.copy(alpha = 0.45f)
                    )
                    .background(NeonGradient, CircleShape)
                    .clickable(onClick = viewModel::openCreate),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Add, contentDescription = "新建分类", tint = Color.White,
                    modifier = Modifier.size(30.dp))
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Space900)
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Text(
                "分类用于首页筛选和条目归类；删除分类不会删除账号，条目将移入“未分类”。",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
            )
            Spacer(Modifier.height(16.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(state.categories, key = { _, cat -> cat.id }) { index, cat ->
                    val count = state.entryCounts[cat.id] ?: 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CardShape)
                            .background(Space700)
                            .border(1.dp, Space500, CardShape)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Cyan400.copy(alpha = 0.16f))
                                .border(1.dp, Cyan400.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Folder, contentDescription = null, tint = Cyan400)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(cat.name, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text("$count 条账号", color = TextSecondary, fontSize = 12.sp)
                        }
                        IconButton(onClick = { viewModel.moveUp(index) }, enabled = index > 0,
                            modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "上移", tint = if (index > 0) Cyan400 else TextSecondary)
                        }
                        IconButton(onClick = { viewModel.moveDown(index) },
                            enabled = index < state.categories.lastIndex, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "下移",
                                tint = if (index < state.categories.lastIndex) Cyan400 else TextSecondary)
                        }
                        IconButton(onClick = { viewModel.openRename(cat) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.Edit, contentDescription = "重命名", tint = Cyan400)
                        }
                        IconButton(onClick = { viewModel.openDelete(cat) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = "删除分类", tint = Danger500)
                        }
                    }
                }
            }
        }
    }

    when (state.dialogMode) {
        DialogMode.CREATE, DialogMode.RENAME -> {
            AlertDialog(
                onDismissRequest = viewModel::dismissDialog,
                containerColor = Space700,
                shape = CardShape,
                title = {
                    Text(if (state.dialogMode == DialogMode.CREATE) "新建分类" else "重命名分类",
                        color = TextPrimary, fontSize = 18.sp)
                },
                text = {
                    Column {
                        VaultTextField(state.dialogInput, viewModel::onDialogInputChange, "分类名称")
                        if (state.error != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(state.error!!, color = Danger500, fontSize = 12.sp)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = viewModel::confirmDialog) { Text("保存", color = Cyan400) }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissDialog) { Text("取消", color = TextSecondary) }
                }
            )
        }
        DialogMode.DELETE -> {
            VaultConfirmDialog(
                title = "删除分类？",
                message = "删除分类不会删除其中的账号，这些账号将归入“未分类”。确定删除吗？",
                confirmText = "确认删除",
                onConfirm = viewModel::confirmDialog,
                onDismiss = viewModel::dismissDialog
            )
        }
        DialogMode.NONE -> Unit
    }
}
