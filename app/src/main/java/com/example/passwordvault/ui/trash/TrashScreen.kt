package com.example.passwordvault.ui.trash

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passwordvault.domain.model.PasswordEntry
import com.example.passwordvault.ui.components.CardShape
import com.example.passwordvault.ui.components.EmptyStateView
import com.example.passwordvault.ui.components.LetterAvatar
import com.example.passwordvault.ui.components.SecondaryButton
import com.example.passwordvault.ui.components.VaultConfirmDialog
import com.example.passwordvault.ui.components.VaultTopBar
import com.example.passwordvault.ui.theme.Cyan400
import com.example.passwordvault.ui.theme.Danger500
import com.example.passwordvault.ui.theme.Mint400
import com.example.passwordvault.ui.theme.Space600
import com.example.passwordvault.ui.theme.Space700
import com.example.passwordvault.ui.theme.Space900
import com.example.passwordvault.ui.theme.TextPrimary
import com.example.passwordvault.ui.theme.TextSecondary
import com.example.passwordvault.util.DateTimeUtils

@Composable
fun TrashScreen(
    onBack: () -> Unit,
    viewModel: TrashViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = androidx.compose.runtime.remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        containerColor = Space900,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            VaultTopBar(
                title = "回收站",
                onBack = onBack,
                actions = {
                    TextButton(onClick = viewModel::requestEmptyTrash, enabled = state.entries.isNotEmpty()) {
                        Text("清空", color = Danger500)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            Text(
                "删除的条目将保留 ${state.retentionDays} 天，到期后自动永久删除",
                color = Cyan400, fontSize = 13.sp
            )
            Spacer(Modifier.height(14.dp))

            if (state.entries.isEmpty()) {
                EmptyStateView(
                    title = "回收站是空的",
                    description = "删除的账号会在这里保留一段时间，可随时恢复",
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.entries, key = { it.id }) { entry ->
                        TrashItem(
                            entry = entry,
                            onRestore = { viewModel.restore(entry.id) },
                            onDeleteForever = { viewModel.requestDeleteOne(entry.id) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SecondaryButton("全部恢复", viewModel::restoreAll)
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (state.showDeleteOneDialog) {
        VaultConfirmDialog(
            title = "彻底删除？",
            message = "彻底删除后无法恢复“${state.entries.firstOrNull { it.id == state.selectedId }?.title ?: ""}”的账号信息，确定继续吗？",
            confirmText = "彻底删除",
            onConfirm = viewModel::confirmDeleteOne,
            onDismiss = viewModel::dismissDialog
        )
    }
    if (state.showEmptyDialog) {
        VaultConfirmDialog(
            title = "清空回收站？",
            message = "将永久删除回收站中的全部条目，无法恢复，确定继续吗？",
            confirmText = "确认清空",
            onConfirm = viewModel::confirmEmptyTrash,
            onDismiss = viewModel::dismissDialog
        )
    }
}

@Composable
private fun TrashItem(
    entry: PasswordEntry,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Space700)
            .border(1.dp, Space600, CardShape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LetterAvatar(entry.title, size = 46.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1)
            Text(entry.username, color = TextSecondary, fontSize = 12.sp, maxLines = 1)
            val deleted = entry.deletedAt ?: entry.updatedAt
            Text("删除于 ${DateTimeUtils.format(deleted)}", color = TextSecondary, fontSize = 11.sp)
            val expire = entry.expireAt
            if (expire != null) {
                Text(DateTimeUtils.formatRelativeExpire(expire), color = Cyan400, fontSize = 11.sp)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Button(
                onClick = onRestore,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Mint400.copy(alpha = 0.25f))
            ) {
                Text("恢复", color = Mint400, fontSize = 12.sp)
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onDeleteForever,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Danger500.copy(alpha = 0.2f))
            ) {
                Text("彻底删除", color = Danger500, fontSize = 12.sp)
            }
        }
    }
}
