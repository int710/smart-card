@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.kiosksmc.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.kiosksmc.R
import com.example.kiosksmc.app.contract.Destination
import com.example.kiosksmc.app.contract.LockerActions
import com.example.kiosksmc.app.contract.LockerUiState
import com.example.kiosksmc.app.navigation.FloatingTabBar
import com.example.kiosksmc.core.designsystem.Brand
import com.example.kiosksmc.core.designsystem.EmptyPanel
import com.example.kiosksmc.core.designsystem.Glyph
import com.example.kiosksmc.core.designsystem.Notice
import com.example.kiosksmc.core.designsystem.iosBackdrop
import com.example.kiosksmc.core.ui.initials
import com.example.kiosksmc.features.auth.ui.LoginScreen
import com.example.kiosksmc.features.auth.ui.ChangePasswordScreen
import com.example.kiosksmc.features.card.domain.CardOperation
import com.example.kiosksmc.features.card.ui.CardDetails
import com.example.kiosksmc.features.card.ui.CardPhoto
import com.example.kiosksmc.features.card.ui.CardsScreen
import com.example.kiosksmc.features.card.ui.HistoryScreen
import com.example.kiosksmc.features.home.ui.HomeScreen
import com.example.kiosksmc.features.payment.ui.ReceiptDetails
import com.example.kiosksmc.features.user.ui.ProfileScreen

@Composable
fun LockerApp(state: LockerUiState, actions: LockerActions) {
    var settings by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    var detailId by remember { mutableStateOf<String?>(null) }
    val cardDetails = state.cards.find { it.id == detailId }
    var receipt by remember { mutableStateOf<CardOperation?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }
    LaunchedEffect(state.authenticated) {
        if (!state.authenticated) {
            detailId = null
            receipt = null
            confirmLogout = false
        }
    }
    BackHandler(
        state.authenticated &&
            state.destination != Destination.HOME &&
            !settings &&
            !help &&
            cardDetails == null &&
            receipt == null
    ) {
        actions.navigate(Destination.HOME)
    }

    if (state.booting) {
        Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Brand()
                CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
            }
        }
    } else if (!state.authenticated) {
        LoginScreen(state, actions, { settings = true }, { help = true })
    } else if (state.profile?.passwordChangeRequired == true) {
        ChangePasswordScreen(state, actions)
    } else {
        Scaffold(
            modifier = Modifier.iosBackdrop(),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            bottomBar = { FloatingTabBar(state.destination, actions::navigate) },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).widthIn(max = 720.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Brand(compact = true)
                    Spacer(Modifier.weight(1f))
                    FilledTonalIconButton(
                        onClick = actions::refresh,
                        enabled = !state.refreshing,
                        modifier = Modifier.size(42.dp),
                        colors =
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor =
                                    MaterialTheme.colorScheme.surface.copy(alpha = .85f),
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                    ) {
                        if (state.refreshing)
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Glyph(R.drawable.ic_refresh, "Làm mới dữ liệu")
                    }
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        onClick = { actions.navigate(Destination.PROFILE) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                            CardPhoto(state.selectedCard?.photoBase64, Modifier.fillMaxSize()) {
                                Text(
                                    initials(state.profile?.fullName.orEmpty()),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
                if (state.error != null)
                    Notice(
                        state.error,
                        error = true,
                        action = "Thử lại",
                        onAction = actions::refresh,
                    )
                if (state.profile == null) {
                    EmptyPanel(
                        R.drawable.ic_wifi,
                        "Chưa tải được hồ sơ",
                        "Kiểm tra kết nối với máy chủ rồi thử lại.",
                        "Làm mới",
                        actions::refresh,
                    )
                    TextButton(
                        onClick = { settings = true },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text("Cài đặt kết nối")
                    }
                    TextButton(
                        onClick = actions::logout,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text("Đăng xuất")
                    }
                } else
                    Box(Modifier.weight(1f)) {
                        when (state.destination) {
                            Destination.HOME ->
                                HomeScreen(
                                    state,
                                    actions,
                                    { help = true },
                                    { detailId = it.id },
                                    { receipt = it },
                                )
                            Destination.CARDS -> CardsScreen(state, actions, { detailId = it.id })
                            Destination.HISTORY -> HistoryScreen(state, actions, { receipt = it })
                            Destination.PROFILE ->
                                ProfileScreen(
                                    state,
                                    { settings = true },
                                    { help = true },
                                    { confirmLogout = true },
                                )
                        }
                    }
            }
        }
    }
    if (settings)
        ServerDialog(
            state,
            onDismiss = { settings = false },
            onSave = { address ->
                actions.changeServer(address)
                settings = false
            },
        )
    if (help)
        AlertDialog(
            onDismissRequest = { help = false },
            icon = { Glyph(R.drawable.ic_shield) },
            title = { Text("Thẻ là trung tâm") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        "Ứng dụng giúp bạn theo dõi thẻ, số dư đã đồng bộ và lịch sử giao dịch bằng tài khoản được quản trị viên cấp."
                    )
                    Text(
                        "Bạn có thể thanh toán nạp tiền qua SePay trên app. Sau đó mang đúng thẻ đến trạm và xác minh PIN để nhận tiền vào chip. Đổi PIN, ảnh hoặc thông tin thẻ thực hiện tại trạm."
                    )
                    Text(
                        "Mật khẩu đăng nhập ứng dụng khác với PIN thẻ. App không yêu cầu nhập PIN và không lưu khóa mật mã của thẻ."
                    )
                    Text("Nếu mất thẻ hoặc thẻ bị khóa, liên hệ quản trị viên tại trạm.")
                }
            },
            confirmButton = { TextButton(onClick = { help = false }) { Text("Đã hiểu") } },
        )
    cardDetails
        ?.takeIf { state.authenticated }
        ?.let { card ->
            ModalBottomSheet(onDismissRequest = { detailId = null }) {
                CardDetails(card, state.balanceVisible)
            }
        }
    receipt
        ?.takeIf { state.authenticated }
        ?.let { operation ->
            ModalBottomSheet(onDismissRequest = { receipt = null }) {
                ReceiptDetails(operation, state.selectedCardId.orEmpty(), state.balanceVisible)
            }
        }
    if (confirmLogout)
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Đăng xuất tài khoản?") },
            text = { Text("Phiên đăng nhập trên thiết bị này sẽ được xóa.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLogout = false
                        actions.logout()
                    }
                ) {
                    Text("Đăng xuất")
                }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Ở lại") } },
        )
}
