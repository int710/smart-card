package com.example.kiosksmc.features.auth.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.kiosksmc.app.contract.LockerActions
import com.example.kiosksmc.app.contract.LockerUiState
import com.example.kiosksmc.core.designsystem.Brand

@Composable
internal fun ChangePasswordScreen(state: LockerUiState, actions: LockerActions) {
    // Không lưu mật khẩu trong saved state hoặc bộ nhớ phiên trên thiết bị.
    var current by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Brand()
            Text("Đổi mật khẩu lần đầu", style = MaterialTheme.typography.headlineMedium)
            Text("Tài khoản: ${state.profile?.username.orEmpty()}")
            Text("Bạn cần thay mật khẩu tạm trước khi xem thẻ hoặc nạp tiền. Mật khẩu này khác PIN thẻ.")
            if (state.error != null)
                Text(state.error, color = MaterialTheme.colorScheme.error)
            OutlinedTextField(
                value = current, onValueChange = { current = it.take(128) },
                label = { Text("Mật khẩu tạm") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true, enabled = !state.submitting, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = password, onValueChange = { password = it.take(128) },
                label = { Text("Mật khẩu mới (10-128 ký tự)") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true, enabled = !state.submitting, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = confirmation, onValueChange = { confirmation = it.take(128) },
                label = { Text("Nhập lại mật khẩu mới") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true, enabled = !state.submitting, modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { actions.changePassword(current, password, confirmation) },
                enabled = !state.submitting, modifier = Modifier.fillMaxWidth(),
            ) { Text(if (state.submitting) "Đang đổi mật khẩu…" else "Đổi mật khẩu và tiếp tục") }
            TextButton(onClick = actions::logout, enabled = !state.submitting) { Text("Đăng xuất") }
        }
    }
}
