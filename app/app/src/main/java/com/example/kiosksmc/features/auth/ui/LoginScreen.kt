@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.kiosksmc.features.auth.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.kiosksmc.R
import com.example.kiosksmc.app.contract.LockerActions
import com.example.kiosksmc.app.contract.LockerUiState
import com.example.kiosksmc.core.designsystem.Brand
import com.example.kiosksmc.core.designsystem.Glyph
import com.example.kiosksmc.core.designsystem.Notice
import com.example.kiosksmc.core.designsystem.iosBackdrop
import com.example.kiosksmc.features.card.ui.MemberCard

@Composable
internal fun LoginScreen(
    state: LockerUiState,
    actions: LockerActions,
    settings: () -> Unit,
    help: () -> Unit,
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var remember by rememberSaveable { mutableStateOf(true) }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val submit = {
        if (!state.submitting) {
            focus.clearFocus()
            keyboard?.hide()
            actions.login(username.trim(), password, remember)
        }
    }
    Scaffold(
        modifier = Modifier.iosBackdrop(),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Brand()
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = settings, enabled = !state.submitting) {
                        Glyph(R.drawable.ic_settings, "Cài đặt máy chủ")
                    }
                }
            }
            item { LoginHero() }
            item {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Chiếc thẻ nhỏ.\nMọi thứ trong tầm tay.",
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Text(
                        "Đăng nhập để theo dõi ví và hoạt động của thẻ.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                TextField(
                    value = username,
                    onValueChange = { username = it.take(100) },
                    label = { Text("Tên đăng nhập") },
                    leadingIcon = { Glyph(R.drawable.ic_user) },
                    singleLine = true,
                    enabled = !state.submitting,
                    keyboardOptions =
                        KeyboardOptions(
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Next,
                        ),
                    shape = RoundedCornerShape(22.dp),
                    colors = loginFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                TextField(
                    value = password,
                    onValueChange = { password = it.take(256) },
                    label = { Text("Mật khẩu ứng dụng") },
                    leadingIcon = { Glyph(R.drawable.ic_lock) },
                    singleLine = true,
                    enabled = !state.submitting,
                    visualTransformation =
                        if (showPassword) VisualTransformation.None
                        else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Glyph(
                                if (showPassword) R.drawable.ic_eye_off else R.drawable.ic_eye,
                                if (showPassword) "Ẩn mật khẩu" else "Hiện mật khẩu",
                            )
                        }
                    },
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    shape = RoundedCornerShape(22.dp),
                    colors = loginFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = remember,
                        onCheckedChange = { remember = it },
                        enabled = !state.submitting,
                        modifier = Modifier.height(44.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Ghi nhớ đăng nhập", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = help) { Text("Trợ giúp") }
                }
            }
            state.loginError?.let { item { Notice(it, error = true) } }
            item {
                Button(
                    onClick = submit,
                    enabled = !state.submitting && username.isNotBlank() && password.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = CircleShape,
                ) {
                    if (state.submitting) {
                        CircularProgressIndicator(
                            Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(
                        if (state.submitting) "Đang kết nối…" else "Đăng nhập",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            item {
                Text(
                    "Tài khoản được quản trị viên cấp.\nMật khẩu ứng dụng khác PIN thẻ.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                TextButton(onClick = settings, enabled = !state.submitting) {
                    Glyph(R.drawable.ic_cloud, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Kết nối máy chủ", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
internal fun LoginHero() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        MemberCard(modifier = Modifier.widthIn(max = 310.dp))
    }
}

@Composable
internal fun loginFieldColors() =
    TextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = .96f),
        unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = .85f),
        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
