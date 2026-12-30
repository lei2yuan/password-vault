package com.example.passwordvault.ui.generator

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passwordvault.ui.components.GradientButton
import com.example.passwordvault.ui.components.NeonCard
import com.example.passwordvault.ui.components.VaultTopBar
import com.example.passwordvault.ui.theme.Cyan400
import com.example.passwordvault.ui.theme.Danger500
import com.example.passwordvault.ui.theme.Mint400
import com.example.passwordvault.ui.theme.NeonGradient
import com.example.passwordvault.ui.theme.Space600
import com.example.passwordvault.ui.theme.Space900
import com.example.passwordvault.ui.theme.TextPrimary
import com.example.passwordvault.ui.theme.TextSecondary

@Composable
fun GeneratorScreen(
    onBack: () -> Unit,
    returnToEditor: Boolean = false,
    viewModel: GeneratorViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        containerColor = Space900,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { VaultTopBar("密码生成器", onBack) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.height(12.dp))
            NeonCard(highlight = true) {
                Text(
                    text = state.password.ifEmpty { "至少选择一种字符类型" },
                    color = if (state.password.isEmpty()) Danger500 else Mint400,
                    fontSize = 22.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("长度 ${state.length} 位", color = TextSecondary, fontSize = 13.sp,
                        modifier = Modifier.weight(1f))
                    IconButton(onClick = viewModel::regenerate) {
                        Icon(Icons.Filled.Refresh, contentDescription = "重新生成", tint = Cyan400)
                    }
                    IconButton(onClick = { viewModel.copy(scope) }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "复制密码", tint = Cyan400)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))

            NeonCard {
                Text("密码长度", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Slider(
                    value = state.length.toFloat(),
                    onValueChange = { viewModel.onLengthChange(it.toInt()) },
                    valueRange = 8f..64f,
                    steps = 55,
                    colors = SliderDefaults.colors(
                        thumbColor = Cyan400,
                        activeTrackColor = Cyan400,
                        inactiveTrackColor = Space600
                    )
                )
                Row(Modifier.fillMaxWidth()) {
                    Text("8", color = TextSecondary, fontSize = 11.sp)
                    Spacer(Modifier.weight(1f))
                    Text("64", color = TextSecondary, fontSize = 11.sp)
                }
                Spacer(Modifier.height(10.dp))
                GeneratorToggle("大写字母  A-Z", state.uppercase, viewModel::toggleUppercase)
                GeneratorToggle("小写字母  a-z", state.lowercase, viewModel::toggleLowercase)
                GeneratorToggle("数字  0-9", state.digits, viewModel::toggleDigits)
                GeneratorToggle("特殊符号  !@#$%^&*", state.symbols, viewModel::toggleSymbols)
                if (state.error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(state.error!!, color = Danger500, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(22.dp))
            GradientButton(
                text = if (returnToEditor) "使用此密码" else "复制并生成新密码",
                onClick = {
                    if (returnToEditor) {
                        viewModel.usePassword()
                        onBack()
                    } else {
                        viewModel.copy(scope)
                        viewModel.regenerate()
                    }
                },
                enabled = state.password.isNotEmpty(),
                brush = NeonGradient
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun GeneratorToggle(label: String, checked: Boolean, onChange: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(52.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = TextPrimary, fontSize = 15.sp)
        Switch(checked = checked, onCheckedChange = { onChange() })
    }
}
