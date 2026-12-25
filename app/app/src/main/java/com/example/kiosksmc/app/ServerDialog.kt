@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.kiosksmc.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.kiosksmc.BuildConfig
import com.example.kiosksmc.app.contract.LockerUiState
import com.example.kiosksmc.core.network.ServerAddress

@Composable
internal fun ServerDialog(state: LockerUiState, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var address by remember { mutableStateOf(state.serverUrl) }
    var validation by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kết nối máy chủ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    if (state.authenticated) "Đổi máy chủ sẽ đăng xuất tài khoản hiện tại."
                    else "Nhập địa chỉ dịch vụ Smart Locker của bạn."
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = {
                        address = it
                        validation = null
                    },
                    label = { Text("Địa chỉ máy chủ") },
                    placeholder = { Text("https://locker.example.com/") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    singleLine = true,
                    isError = validation != null,
                    supportingText = { validation?.let { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (BuildConfig.DEBUG)
                    Text(
                        "Android Emulator: http://10.0.2.2:7816/\nThiết bị thật: dùng địa chỉ máy chủ trong mạng nội bộ hoặc kết nối USB theo README.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                else
                    Text("Bản phát hành yêu cầu HTTPS.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    try {
                        onSave(ServerAddress.normalize(address, BuildConfig.DEBUG))
                    } catch (e: IllegalArgumentException) {
                        validation = e.message
                    }
                },
                enabled = !state.submitting,
            ) {
                Text("Lưu kết nối")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } },
    )
}
